package com.mercadolibre.bff.shared.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint: salePrice must be <= originalPrice.
 * Validator implementation is in PriceConsistencyValidator (depends on DTOs, defined after them).
 */
@Documented
@Constraint(validatedBy = PriceConsistencyValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface PriceConsistency {

    String message() default "salePrice must be less than or equal to originalPrice";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
