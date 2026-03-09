package com.mercadolibre.bff.shared.exception;

public class InvalidJwtException extends DomainException {

    public InvalidJwtException(final String message) {
        super(message);
    }
}
