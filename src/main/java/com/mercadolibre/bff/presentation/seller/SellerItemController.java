package com.mercadolibre.bff.presentation.seller;

import com.mercadolibre.bff.domain.pricing.dto.PricingDto;
import com.mercadolibre.bff.domain.pricing.service.PricingService;
import com.mercadolibre.bff.domain.product.dto.CreateItemRequest;
import com.mercadolibre.bff.domain.product.dto.ProductDto;
import com.mercadolibre.bff.domain.product.dto.SellerItemResponse;
import com.mercadolibre.bff.domain.product.dto.StockUpdateResponse;
import com.mercadolibre.bff.domain.product.dto.UpdateItemRequest;
import com.mercadolibre.bff.domain.product.dto.UpdateStockRequest;
import com.mercadolibre.bff.domain.product.repository.SellerItemProjection;
import com.mercadolibre.bff.domain.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Tag(name = "Seller", description = "Seller-only item management endpoints (ROLE_SELLER required)")
@RestController
@RequestMapping("/api/v1/seller/items")
public class SellerItemController {

    private final ProductService productService;
    private final PricingService pricingService;

    public SellerItemController(final ProductService productService,
                                 final PricingService pricingService) {
        this.productService = productService;
        this.pricingService = pricingService;
    }

    @Operation(summary = "Create a new item listing")
    @ApiResponse(responseCode = "201", description = "Item created; Location header contains item URL")
    @ApiResponse(responseCode = "400", description = "Validation error")
    @PostMapping
    public ResponseEntity<SellerItemResponse> createItem(
            @Valid @RequestBody final CreateItemRequest request,
            final Authentication auth) {

        final String sellerId = (String) auth.getPrincipal();
        final var productDto = productService.create(request, sellerId);
        final var pricingDto = pricingService.create(request.pricing(), productDto.itemId());

        final SellerItemResponse response = toSellerItemResponse(productDto, pricingDto);
        final URI location = URI.create("/api/v1/seller/items/" + productDto.itemId());
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "List all items belonging to the authenticated seller")
    @ApiResponse(responseCode = "200", description = "Paginated item list")
    @GetMapping
    public ResponseEntity<Page<SellerItemProjection>> listItems(
            final Authentication auth,
            @PageableDefault(size = 20) final Pageable pageable) {

        final String sellerId = (String) auth.getPrincipal();
        return ResponseEntity.ok(productService.listBySeller(sellerId, pageable));
    }

    @Operation(summary = "Get a single item (seller must own it)")
    @ApiResponse(responseCode = "200", description = "Item detail")
    @ApiResponse(responseCode = "403", description = "Item belongs to another seller")
    @ApiResponse(responseCode = "404", description = "Item not found")
    @GetMapping("/{itemId}")
    @PreAuthorize("@ownershipService.isSeller(#itemId, authentication)")
    public ResponseEntity<SellerItemResponse> getItem(
            @PathVariable final String itemId,
            final Authentication auth) {

        final var productDto = productService.findById(itemId);
        final var pricingDto = pricingService.findByItemId(itemId);
        return ResponseEntity.ok(toSellerItemResponse(productDto, pricingDto));
    }

    @Operation(summary = "Full replacement update of an item")
    @ApiResponse(responseCode = "200", description = "Updated item")
    @ApiResponse(responseCode = "403", description = "Ownership violation")
    @PutMapping("/{itemId}")
    @PreAuthorize("@ownershipService.isSeller(#itemId, authentication)")
    @CacheEvict(value = "item-detail", key = "#itemId")
    public ResponseEntity<SellerItemResponse> updateItem(
            @PathVariable final String itemId,
            @Valid @RequestBody final UpdateItemRequest request,
            final Authentication auth) {

        final String sellerId = (String) auth.getPrincipal();
        final var productDto = productService.update(itemId, request, sellerId);
        final var pricingDto = pricingService.update(request.pricing(), itemId);
        return ResponseEntity.ok(toSellerItemResponse(productDto, pricingDto));
    }

    @Operation(summary = "Update stock (triggers auto-pause at 0)")
    @ApiResponse(responseCode = "200", description = "Stock updated")
    @PatchMapping("/{itemId}/stock")
    @PreAuthorize("@ownershipService.isSeller(#itemId, authentication)")
    @CacheEvict(value = "item-detail", key = "#itemId")
    public ResponseEntity<StockUpdateResponse> updateStock(
            @PathVariable final String itemId,
            @Valid @RequestBody final UpdateStockRequest request,
            final Authentication auth) {

        final String sellerId = (String) auth.getPrincipal();
        return ResponseEntity.ok(productService.updateStock(itemId, request.stock(), sellerId));
    }

    @Operation(summary = "Soft-delete an item (sets status=DELETED, row is preserved)")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @DeleteMapping("/{itemId}")
    @PreAuthorize("@ownershipService.isSeller(#itemId, authentication)")
    @CacheEvict(value = "item-detail", key = "#itemId")
    public ResponseEntity<Void> deleteItem(
            @PathVariable final String itemId,
            final Authentication auth) {

        final String sellerId = (String) auth.getPrincipal();
        productService.softDelete(itemId, sellerId);
        return ResponseEntity.noContent().build();
    }

    private SellerItemResponse toSellerItemResponse(
            final ProductDto product,
            final PricingDto pricing) {
        return new SellerItemResponse(
                product.itemId(),
                product.sellerId(),
                product.title(),
                product.category(),
                product.condition(),
                product.status(),
                product.stock(),
                product.attributes(),
                product.images(),
                pricing,
                product.createdAt(),
                product.updatedAt()
        );
    }
}
