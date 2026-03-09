package com.mercadolibre.bff.domain.product.dto;

import java.util.List;

public record ProductDto(
        String itemId,
        String sellerId,
        String title,
        String category,
        String condition,
        String status,
        int stock,
        String createdAt,
        String updatedAt,
        List<ProductAttributeDto> attributes,
        List<ProductImageDto> images
) {}
