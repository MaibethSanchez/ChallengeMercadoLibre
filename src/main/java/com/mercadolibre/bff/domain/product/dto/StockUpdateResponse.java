package com.mercadolibre.bff.domain.product.dto;

public record StockUpdateResponse(String itemId, int stock, String status) {}
