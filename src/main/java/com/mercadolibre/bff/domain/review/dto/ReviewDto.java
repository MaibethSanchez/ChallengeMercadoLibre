package com.mercadolibre.bff.domain.review.dto;

public record ReviewDto(
        String reviewId,
        int rating,
        String comment,
        String buyerAlias,
        String createdAt
) {}
