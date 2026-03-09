package com.mercadolibre.bff.domain.product.dto;

import jakarta.validation.constraints.NotBlank;

public record ImageRequest(@NotBlank String url, boolean isPrimary) {}
