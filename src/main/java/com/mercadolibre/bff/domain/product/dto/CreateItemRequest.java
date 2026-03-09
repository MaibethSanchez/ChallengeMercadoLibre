package com.mercadolibre.bff.domain.product.dto;

import com.mercadolibre.bff.domain.pricing.dto.PricingRequest;
import com.mercadolibre.bff.shared.validation.PriceConsistency;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

@PriceConsistency
public record CreateItemRequest(
        @NotBlank @Size(min = 10, max = 255) String title,
        @NotBlank String category,
        @NotNull @Pattern(regexp = "NEW|USED|REFURBISHED") String condition,
        @Min(0) int stock,
        @Valid List<AttributeRequest> attributes,
        @Valid List<ImageRequest> images,
        @NotNull @Valid PricingRequest pricing
) {}
