package com.mercadolibre.bff.shared.exception;

public class ReviewValidationException extends DomainException {

    public ReviewValidationException(final String message) {
        super(message);
    }
}
