package com.mercadolibre.bff.domain.product.service;

import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Generates item IDs in the format MLI-{9-digit zero-padded number}
 * derived from the first 9 digits of a UUID's hash.
 */
@Component
public class ItemIdGenerator {

    private static final String PREFIX = "MLI-";
    private static final int DIGITS = 9;
    private static final long MODULUS = 1_000_000_000L;

    public String generate() {
        final long hash = Math.abs(UUID.randomUUID().getLeastSignificantBits()) % MODULUS;
        return PREFIX + String.format("%0" + DIGITS + "d", hash);
    }
}
