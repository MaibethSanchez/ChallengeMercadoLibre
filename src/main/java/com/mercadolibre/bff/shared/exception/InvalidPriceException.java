package com.mercadolibre.bff.shared.exception;

public class InvalidPriceException extends DomainException {

    public InvalidPriceException(final String message) {
        super(message);
    }
}
