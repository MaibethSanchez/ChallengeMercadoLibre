package com.mercadolibre.bff.shared.validation;

import com.mercadolibre.bff.domain.pricing.dto.PricingRequest;
import com.mercadolibre.bff.domain.product.dto.CreateItemRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PriceConsistencyValidatorTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        final ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    private CreateItemRequest buildRequest(final double originalPrice, final double salePrice) {
        final PricingRequest pricing = new PricingRequest(originalPrice, salePrice, "CLP", null);
        return new CreateItemRequest(
                "Title at least 10 chars", "Electronics", "NEW", 5, null, null, pricing);
    }

    @Test
    void validRequest_salePriceLessThanOriginal_noViolation() {
        final Set<ConstraintViolation<CreateItemRequest>> violations =
                validator.validate(buildRequest(1000.0, 800.0));

        final boolean hasPriceConsistencyViolation = violations.stream()
                .anyMatch(v -> v.getConstraintDescriptor().getAnnotation()
                        .annotationType().equals(PriceConsistency.class));
        assertThat(hasPriceConsistencyViolation).isFalse();
    }

    @Test
    void validRequest_salePriceEqualsOriginal_noViolation() {
        final Set<ConstraintViolation<CreateItemRequest>> violations =
                validator.validate(buildRequest(1000.0, 1000.0));

        final boolean hasPriceConsistencyViolation = violations.stream()
                .anyMatch(v -> v.getConstraintDescriptor().getAnnotation()
                        .annotationType().equals(PriceConsistency.class));
        assertThat(hasPriceConsistencyViolation).isFalse();
    }

    @Test
    void invalidRequest_salePriceGreaterThanOriginal_violationPresent() {
        final Set<ConstraintViolation<CreateItemRequest>> violations =
                validator.validate(buildRequest(1000.0, 1500.0));

        final boolean hasPriceConsistencyViolation = violations.stream()
                .anyMatch(v -> v.getConstraintDescriptor().getAnnotation()
                        .annotationType().equals(PriceConsistency.class));
        assertThat(hasPriceConsistencyViolation).isTrue();
    }

    @Test
    void invalidRequest_negativeSaleHigherThanOriginal_violationPresent() {
        // originalPrice=500, salePrice=600 → violation
        final Set<ConstraintViolation<CreateItemRequest>> violations =
                validator.validate(buildRequest(500.0, 600.0));

        assertThat(violations).anyMatch(v ->
                v.getConstraintDescriptor().getAnnotation()
                        .annotationType().equals(PriceConsistency.class));
    }
}
