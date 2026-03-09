package com.mercadolibre.bff.domain.pricing.dto;

public record InstallmentDto(int quantity, double amount, boolean hasInterest) {}
