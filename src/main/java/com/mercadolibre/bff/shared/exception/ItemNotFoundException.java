package com.mercadolibre.bff.shared.exception;

public class ItemNotFoundException extends DomainException {

    public ItemNotFoundException(final String itemId) {
        super("Item not found: " + itemId);
    }
}
