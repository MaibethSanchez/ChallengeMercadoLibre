package com.mercadolibre.bff.domain.shipping.mapper;

import com.mercadolibre.bff.domain.shipping.dto.ShippingDto;
import com.mercadolibre.bff.domain.shipping.dto.ShippingMethodDto;
import com.mercadolibre.bff.domain.shipping.entity.ShippingMethodEntity;
import com.mercadolibre.bff.domain.shipping.entity.ShippingOptionEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ShippingMapper {

    @Mapping(target = "isFree", source = "free")
    @Mapping(target = "methods", source = "methods")
    ShippingDto toDto(ShippingOptionEntity entity);

    @Mapping(target = "id", source = "methodId")
    ShippingMethodDto toMethodDto(ShippingMethodEntity entity);
}
