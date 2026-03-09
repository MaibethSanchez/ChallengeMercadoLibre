package com.mercadolibre.bff.application.aggregator;

import com.mercadolibre.bff.application.aggregator.dto.ItemDetailResponse;
import com.mercadolibre.bff.domain.pricing.dto.PricingDto;
import com.mercadolibre.bff.domain.pricing.service.PricingService;
import com.mercadolibre.bff.domain.product.dto.ProductDto;
import com.mercadolibre.bff.domain.product.service.ProductService;
import com.mercadolibre.bff.domain.review.dto.ReviewSummaryDto;
import com.mercadolibre.bff.domain.review.service.ReviewService;
import com.mercadolibre.bff.domain.seller.dto.SellerDto;
import com.mercadolibre.bff.domain.seller.service.SellerService;
import com.mercadolibre.bff.domain.shipping.dto.ShippingDto;
import com.mercadolibre.bff.domain.shipping.service.ShippingService;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Service
public class ItemAggregatorService {

    private static final Logger log = LoggerFactory.getLogger(ItemAggregatorService.class);

    private final ProductService productService;
    private final PricingService pricingService;
    private final SellerService sellerService;
    private final ShippingService shippingService;
    private final ReviewService reviewService;
    private final Executor aggregatorExecutor;

    public ItemAggregatorService(final ProductService productService,
                                  final PricingService pricingService,
                                  final SellerService sellerService,
                                  final ShippingService shippingService,
                                  final ReviewService reviewService,
                                  @Qualifier("aggregatorExecutor") final Executor aggregatorExecutor) {
        this.productService = productService;
        this.pricingService = pricingService;
        this.sellerService = sellerService;
        this.shippingService = shippingService;
        this.reviewService = reviewService;
        this.aggregatorExecutor = aggregatorExecutor;
    }

    /**
     * Two-phase fan-out:
     * Phase 1: resolve product (critical — sellerId is needed for phase 2 seller lookup).
     * Phase 2: fan-out pricing (critical), seller (non-critical), shipping (non-critical),
     *          reviews (non-critical) in parallel using the dedicated aggregatorExecutor.
     *
     * Critical futures propagate CompletionException to GlobalExceptionHandler.
     * Non-critical futures return null + append a warning.
     */
    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 200))
    public PartialResponse<ItemDetailResponse> aggregate(final String itemId) {
        final List<String> warnings = new ArrayList<>();

        // Phase 1 — critical: item must exist; CompletionException propagates on failure
        final ProductDto product =
                CompletableFuture.supplyAsync(() -> productService.findById(itemId), aggregatorExecutor)
                        .join(); // unwrap here; exception propagates as CompletionException

        // Phase 2 — parallel fan-out using product data
        final CompletableFuture<PricingDto> pricingFuture =
                CompletableFuture.supplyAsync(() -> pricingService.findByItemId(itemId), aggregatorExecutor);

        final CompletableFuture<SellerDto> sellerFuture =
                CompletableFuture.supplyAsync(() -> fetchSeller(product.sellerId()), aggregatorExecutor)
                        .exceptionally(ex -> {
                            log.warn("seller data unavailable for item {}: {}", itemId, ex.getMessage());
                            warnings.add("seller data temporarily unavailable");
                            return null;
                        });

        final CompletableFuture<ShippingDto> shippingFuture =
                CompletableFuture.supplyAsync(() -> fetchShipping(itemId), aggregatorExecutor)
                        .exceptionally(ex -> {
                            log.warn("shipping data unavailable for item {}: {}", itemId, ex.getMessage());
                            warnings.add("shipping data temporarily unavailable");
                            return null;
                        });

        final CompletableFuture<ReviewSummaryDto> reviewsFuture =
                CompletableFuture.supplyAsync(() -> fetchReviews(itemId), aggregatorExecutor)
                        .exceptionally(ex -> {
                            log.warn("reviews data unavailable for item {}: {}", itemId, ex.getMessage());
                            warnings.add("reviews data temporarily unavailable");
                            return null;
                        });

        // Wait for all phase-2 futures; critical pricingFuture propagates if it fails
        CompletableFuture.allOf(pricingFuture, sellerFuture, shippingFuture, reviewsFuture).join();

        final ItemDetailResponse response = buildResponse(
                product,
                pricingFuture.join(),
                sellerFuture.join(),
                shippingFuture.join(),
                reviewsFuture.join()
        );
        return new PartialResponse<>(response, List.copyOf(warnings));
    }

    @CircuitBreaker(name = "sellerService")
    private SellerDto fetchSeller(final String sellerId) {
        return sellerService.findBySellerId(sellerId);
    }

    @CircuitBreaker(name = "shippingService")
    private ShippingDto fetchShipping(final String itemId) {
        return shippingService.findByItemId(itemId);
    }

    @CircuitBreaker(name = "reviewService")
    private ReviewSummaryDto fetchReviews(final String itemId) {
        return reviewService.getSummary(itemId);
    }

    private ItemDetailResponse buildResponse(final ProductDto product,
                                              final PricingDto pricing,
                                              final SellerDto seller,
                                              final ShippingDto shipping,
                                              final ReviewSummaryDto reviews) {
        return new ItemDetailResponse(
                product.itemId(),
                product.title(),
                product.status(),
                product.category(),
                product.condition(),
                product.stock(),
                product.attributes(),
                product.images(),
                pricing,
                seller,
                shipping,
                reviews
        );
    }
}
