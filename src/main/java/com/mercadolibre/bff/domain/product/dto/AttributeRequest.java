package com.mercadolibre.bff.domain.product.dto;

import jakarta.validation.constraints.NotBlank;

public record AttributeRequest(@NotBlank String name, @NotBlank String value) {}
