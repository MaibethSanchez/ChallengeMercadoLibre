package com.mercadolibre.bff.domain.seller.mapper;

import com.mercadolibre.bff.domain.seller.dto.SellerDto;
import com.mercadolibre.bff.domain.seller.entity.SellerEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SellerMapper {

    SellerDto toDto(SellerEntity entity);
}
