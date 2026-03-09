package com.mercadolibre.bff.domain.review.dto;

public record ReviewResponse(
        String reviewId,
        String itemId,
        int rating,
        String comment,
        String buyerAlias,
        String createdAt
) {}
