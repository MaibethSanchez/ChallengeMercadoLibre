package com.mercadolibre.bff.shared.exception;

/**
 * Abstract base for all domain exceptions.
 * Keeps domain layer free of Spring types — all exceptions are plain RuntimeExceptions.
 */
public abstract class DomainException extends RuntimeException {

    protected DomainException(final String message) {
        super(message);
    }

    protected DomainException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
