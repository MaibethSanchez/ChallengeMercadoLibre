package com.mercadolibre.bff.application.aggregator;

import com.mercadolibre.bff.application.aggregator.dto.ItemDetailResponse;
import com.mercadolibre.bff.domain.pricing.dto.PricingDto;
import com.mercadolibre.bff.domain.product.dto.ProductDto;
import com.mercadolibre.bff.domain.review.dto.ReviewSummaryDto;
import com.mercadolibre.bff.domain.seller.dto.SellerDto;
import com.mercadolibre.bff.domain.seller.service.SellerService;
import com.mercadolibre.bff.domain.shipping.dto.ShippingDto;
import com.mercadolibre.bff.domain.pricing.service.PricingService;
import com.mercadolibre.bff.domain.product.service.ProductService;
import com.mercadolibre.bff.domain.review.service.ReviewService;
import com.mercadolibre.bff.domain.shipping.service.ShippingService;
import com.mercadolibre.bff.shared.exception.ItemNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ItemAggregatorServiceTest {

    @Mock private ProductService productService;
    @Mock private PricingService pricingService;
    @Mock private SellerService sellerService;
    @Mock private ShippingService shippingService;
    @Mock private ReviewService reviewService;

    private ItemAggregatorService aggregatorService;

    // Use a direct executor so tests run synchronously and are deterministic
    private final Executor syncExecutor = Runnable::run;

    @BeforeEach
    void setUp() {
        aggregatorService = new ItemAggregatorService(
                productService, pricingService, sellerService,
                shippingService, reviewService, syncExecutor);
    }

    private ProductDto buildProduct(final String itemId, final String sellerId) {
        return new ProductDto(itemId, sellerId, "Test Title", "Electronics", "NEW",
                "ACTIVE", 10, "2024-01-01T00:00:00Z", "2024-01-01T00:00:00Z",
                List.of(), List.of());
    }

    private PricingDto buildPricing() {
        return new PricingDto(1000.0, 800.0, "CLP", 20.0, null);
    }

    private SellerDto buildSeller(final String sellerId) {
        return new SellerDto(sellerId, "Test Store", "GOLD", 4.8, 100);
    }

    // --- full aggregation ---

    @Test
    void aggregate_allServicesAvailable_returnsFullResponseNoWarnings() {
        final ProductDto product = buildProduct("MLI-001", "seller-1");
        final PricingDto pricing = buildPricing();
        final SellerDto seller = buildSeller("seller-1");
        final ReviewSummaryDto reviews = new ReviewSummaryDto(4.5, 20, List.of());

        when(productService.findById("MLI-001")).thenReturn(product);
        when(pricingService.findByItemId("MLI-001")).thenReturn(pricing);
        when(sellerService.findBySellerId("seller-1")).thenReturn(seller);
        when(shippingService.findByItemId("MLI-001")).thenReturn(null);
        when(reviewService.getSummary("MLI-001")).thenReturn(reviews);

        final PartialResponse<ItemDetailResponse> result = aggregatorService.aggregate("MLI-001");

        assertThat(result.warnings()).isEmpty();
        assertThat(result.data().itemId()).isEqualTo("MLI-001");
        assertThat(result.data().pricing()).isNotNull();
        assertThat(result.data().seller()).isNotNull();
        assertThat(result.data().reviews().averageRating()).isEqualTo(4.5);
    }

    // --- partial aggregation: non-critical down ---

    @Test
    void aggregate_sellerServiceDown_returnsPartialResponseWithWarning() {
        final ProductDto product = buildProduct("MLI-001", "seller-1");
        final PricingDto pricing = buildPricing();

        when(productService.findById("MLI-001")).thenReturn(product);
        when(pricingService.findByItemId("MLI-001")).thenReturn(pricing);
        when(sellerService.findBySellerId("seller-1")).thenThrow(new RuntimeException("Seller DB down"));
        when(shippingService.findByItemId("MLI-001")).thenReturn(null);
        when(reviewService.getSummary("MLI-001")).thenReturn(new ReviewSummaryDto(0.0, 0L, List.of()));

        final PartialResponse<ItemDetailResponse> result = aggregatorService.aggregate("MLI-001");

        assertThat(result.data().seller()).isNull();
        assertThat(result.warnings()).anyMatch(w -> w.contains("seller"));
        assertThat(result.data().pricing()).isNotNull();
    }

    @Test
    void aggregate_shippingServiceDown_warningAddedButResponseReturned() {
        final ProductDto product = buildProduct("MLI-001", "seller-1");
        final PricingDto pricing = buildPricing();
        final SellerDto seller = buildSeller("seller-1");

        when(productService.findById("MLI-001")).thenReturn(product);
        when(pricingService.findByItemId("MLI-001")).thenReturn(pricing);
        when(sellerService.findBySellerId("seller-1")).thenReturn(seller);
        when(shippingService.findByItemId("MLI-001")).thenThrow(new RuntimeException("Shipping timeout"));
        when(reviewService.getSummary("MLI-001")).thenReturn(new ReviewSummaryDto(0.0, 0L, List.of()));

        final PartialResponse<ItemDetailResponse> result = aggregatorService.aggregate("MLI-001");

        assertThat(result.data().shipping()).isNull();
        assertThat(result.warnings()).anyMatch(w -> w.contains("shipping"));
    }

    // --- critical failure: product down → CompletionException propagates ---

    @Test
    void aggregate_productNotFound_propagatesCompletionException() {
        when(productService.findById("MISSING"))
                .thenThrow(new ItemNotFoundException("MISSING"));

        assertThatThrownBy(() -> aggregatorService.aggregate("MISSING"))
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(ItemNotFoundException.class);
    }

    // --- multiple non-critical failures ---

    @Test
    void aggregate_allNonCriticalDown_returnsPartialWithThreeWarnings() {
        final ProductDto product = buildProduct("MLI-001", "seller-1");
        final PricingDto pricing = buildPricing();

        when(productService.findById("MLI-001")).thenReturn(product);
        when(pricingService.findByItemId("MLI-001")).thenReturn(pricing);
        when(sellerService.findBySellerId("seller-1")).thenThrow(new RuntimeException("down"));
        when(shippingService.findByItemId("MLI-001")).thenThrow(new RuntimeException("down"));
        when(reviewService.getSummary("MLI-001")).thenThrow(new RuntimeException("down"));

        final PartialResponse<ItemDetailResponse> result = aggregatorService.aggregate("MLI-001");

        assertThat(result.data().seller()).isNull();
        assertThat(result.data().shipping()).isNull();
        assertThat(result.data().reviews()).isNull();
        assertThat(result.warnings()).hasSize(3);
    }
}
