package com.mercadolibre.bff.domain.review.dto;

import java.util.List;

public record ReviewSummaryDto(
        double averageRating,
        long totalReviews,
        List<ReviewDto> topReviews
) {}
