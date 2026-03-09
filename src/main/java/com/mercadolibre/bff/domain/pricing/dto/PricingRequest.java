package com.mercadolibre.bff.domain.pricing.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PricingRequest(
        @NotNull @DecimalMin("0.01") Double originalPrice,
        @NotNull @DecimalMin("0.01") Double salePrice,
        @NotBlank String currency,
        @Valid InstallmentRequest installments
) {}
