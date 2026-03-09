package com.mercadolibre.bff.shared.validation;

import com.mercadolibre.bff.domain.pricing.dto.PricingRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Validates that salePrice <= originalPrice on any request type that exposes a PricingRequest.
 * Applied class-level via @PriceConsistency on CreateItemRequest and UpdateItemRequest.
 */
public class PriceConsistencyValidator implements ConstraintValidator<PriceConsistency, Object> {

    @Override
    public boolean isValid(final Object target, final ConstraintValidatorContext context) {
        if (target == null) {
            return true;
        }
        final PricingRequest pricing = extractPricing(target);
        if (pricing == null || pricing.originalPrice() == null || pricing.salePrice() == null) {
            return true; // field-level @NotNull handles missing values
        }
        return pricing.salePrice() <= pricing.originalPrice();
    }

    private PricingRequest extractPricing(final Object target) {
        // Use reflection-free approach: check known request types via instanceof
        if (target instanceof com.mercadolibre.bff.domain.product.dto.CreateItemRequest req) {
            return req.pricing();
        }
        if (target instanceof com.mercadolibre.bff.domain.product.dto.UpdateItemRequest req) {
            return req.pricing();
        }
        return null;
    }
}
