package com.mercadolibre.bff.domain.shipping.dto;

import java.util.List;

public record ShippingDto(
        boolean isFree,
        int estimatedDeliveryDays,
        List<ShippingMethodDto> methods
) {}
