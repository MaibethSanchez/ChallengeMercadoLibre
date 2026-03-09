package com.mercadolibre.bff.domain.product.dto;

import com.mercadolibre.bff.domain.pricing.dto.PricingDto;

import java.util.List;

public record SellerItemResponse(
        String itemId,
        String sellerId,
        String title,
        String category,
        String condition,
        String status,
        int stock,
        List<ProductAttributeDto> attributes,
        List<ProductImageDto> images,
        PricingDto pricing,
        String createdAt,
        String updatedAt
) {}
