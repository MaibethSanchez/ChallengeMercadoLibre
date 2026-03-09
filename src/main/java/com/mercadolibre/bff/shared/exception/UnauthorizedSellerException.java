package com.mercadolibre.bff.shared.exception;

public class UnauthorizedSellerException extends DomainException {

    public UnauthorizedSellerException(final String itemId, final String sellerId) {
        super("Seller " + sellerId + " does not own item " + itemId);
    }
}
