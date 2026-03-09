package com.mercadolibre.bff.domain.pricing.dto;

public record PricingDto(
        double originalPrice,
        double salePrice,
        String currency,
        double discountPercentage,
        InstallmentDto installments
) {}
