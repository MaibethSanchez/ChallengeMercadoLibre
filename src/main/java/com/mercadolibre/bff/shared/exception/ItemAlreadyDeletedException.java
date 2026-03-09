package com.mercadolibre.bff.shared.exception;

public class ItemAlreadyDeletedException extends DomainException {

    public ItemAlreadyDeletedException(final String itemId) {
        super("Item already deleted: " + itemId);
    }
}
