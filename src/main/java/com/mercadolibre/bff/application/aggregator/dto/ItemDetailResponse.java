package com.mercadolibre.bff.application.aggregator.dto;

import com.mercadolibre.bff.domain.pricing.dto.PricingDto;
import com.mercadolibre.bff.domain.product.dto.ProductAttributeDto;
import com.mercadolibre.bff.domain.product.dto.ProductImageDto;
import com.mercadolibre.bff.domain.review.dto.ReviewSummaryDto;
import com.mercadolibre.bff.domain.seller.dto.SellerDto;
import com.mercadolibre.bff.domain.shipping.dto.ShippingDto;

import java.util.List;

/**
 * Aggregated buyer-facing response combining all five domains.
 * Non-critical fields (seller, shipping, reviews) may be null when their domain is unavailable.
 */
public record ItemDetailResponse(
        String itemId,
        String title,
        String status,
        String category,
        String condition,
        int stock,
        List<ProductAttributeDto> attributes,
        List<ProductImageDto> images,
        PricingDto pricing,
        SellerDto seller,
        ShippingDto shipping,
        ReviewSummaryDto reviews
) {}
