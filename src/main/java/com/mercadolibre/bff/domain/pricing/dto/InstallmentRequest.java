package com.mercadolibre.bff.domain.pricing.dto;

import jakarta.validation.constraints.Min;

public record InstallmentRequest(
        @Min(1) int quantity,
        boolean hasInterest
) {}
