package com.mercadolibre.bff.domain.seller.dto;

public record SellerDto(
        String sellerId,
        String displayName,
        String reputationLevel,
        double positiveRatingPercent,
        int totalSales
) {}
