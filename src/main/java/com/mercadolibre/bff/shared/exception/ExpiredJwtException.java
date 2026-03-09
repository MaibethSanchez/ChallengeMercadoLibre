package com.mercadolibre.bff.shared.exception;

public class ExpiredJwtException extends DomainException {

    public ExpiredJwtException() {
        super("JWT token has expired");
    }
}
