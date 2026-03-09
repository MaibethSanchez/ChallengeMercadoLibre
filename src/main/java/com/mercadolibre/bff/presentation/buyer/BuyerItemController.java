package com.mercadolibre.bff.presentation.buyer;

import com.mercadolibre.bff.application.aggregator.ItemAggregatorService;
import com.mercadolibre.bff.application.aggregator.PartialResponse;
import com.mercadolibre.bff.application.aggregator.dto.ItemDetailResponse;
import com.mercadolibre.bff.domain.review.dto.CreateReviewRequest;
import com.mercadolibre.bff.domain.review.dto.ReviewDto;
import com.mercadolibre.bff.domain.review.dto.ReviewResponse;
import com.mercadolibre.bff.domain.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Buyer", description = "Public item detail and review endpoints")
@RestController
@RequestMapping("/api/v1/items")
@Validated
public class BuyerItemController {

    private final ItemAggregatorService aggregatorService;
    private final ReviewService reviewService;

    public BuyerItemController(final ItemAggregatorService aggregatorService,
                                final ReviewService reviewService) {
        this.aggregatorService = aggregatorService;
        this.reviewService = reviewService;
    }

    @Operation(summary = "Get full item detail (aggregated from all domains)")
    @ApiResponse(responseCode = "200", description = "Item detail with optional warnings for unavailable domains")
    @ApiResponse(responseCode = "404", description = "Item not found or deleted")
    @SecurityRequirements // no lock icon — public endpoint
    @GetMapping("/{itemId}")
    @Cacheable(value = "item-detail", key = "#itemId")
    public ResponseEntity<PartialResponse<ItemDetailResponse>> getItemDetail(
            @PathVariable final String itemId) {
        return ResponseEntity.ok(aggregatorService.aggregate(itemId));
    }

    @Operation(summary = "Get paginated reviews for an item")
    @ApiResponse(responseCode = "200", description = "Paginated reviews")
    @ApiResponse(responseCode = "400", description = "size > 100 or page < 0")
    @SecurityRequirements
    @GetMapping("/{itemId}/reviews")
    @Cacheable(value = "item-reviews", key = "#itemId + '-' + #pageable.pageNumber + '-' + #pageable.pageSize")
    public ResponseEntity<Page<ReviewDto>> getReviews(
            @PathVariable final String itemId,
            @PageableDefault(size = 20, sort = "createdAt")
            @Parameter(description = "Pagination params; max size=100")
            final Pageable pageable) {

        validatePageSize(pageable.getPageSize());
        return ResponseEntity.ok(reviewService.findByItemId(itemId, pageable));
    }

    @Operation(summary = "Submit a review for an item (any authenticated user except sellers)")
    @ApiResponse(responseCode = "201", description = "Review created")
    @ApiResponse(responseCode = "401", description = "JWT missing or invalid")
    @ApiResponse(responseCode = "403", description = "Sellers cannot submit reviews")
    @PostMapping("/{itemId}/reviews")
    @CacheEvict(value = "item-reviews", allEntries = true)
    public ResponseEntity<ReviewResponse> submitReview(
            @PathVariable final String itemId,
            @Valid @RequestBody final CreateReviewRequest request,
            final Authentication authentication) {

        final String callerId = (String) authentication.getPrincipal();
        // Strip "ROLE_" prefix to get the plain role string for domain layer
        final String role = authentication.getAuthorities().stream()
                .findFirst()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .orElse("USER");

        final ReviewResponse response = reviewService.create(request, itemId, callerId, role);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    private void validatePageSize(final int size) {
        if (size > 100) {
            throw new jakarta.validation.ConstraintViolationException(
                    "size must be less than or equal to 100",
                    java.util.Set.of()
            );
        }
    }
}
