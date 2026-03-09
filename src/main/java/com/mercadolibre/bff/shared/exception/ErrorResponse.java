package com.mercadolibre.bff.shared.exception;

public record ErrorResponse(
        String timestamp,
        int status,
        String error,
        String message,
        String path
) {}
