package com.mercadolibre.bff.shared.exception;

public class ReviewForbiddenException extends DomainException {

    public ReviewForbiddenException(final String callerId) {
        super("Sellers cannot submit or delete reviews. Caller: " + callerId);
    }
}
