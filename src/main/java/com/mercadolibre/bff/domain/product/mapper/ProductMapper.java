package com.mercadolibre.bff.domain.product.mapper;

import com.mercadolibre.bff.domain.product.dto.AttributeRequest;
import com.mercadolibre.bff.domain.product.dto.CreateItemRequest;
import com.mercadolibre.bff.domain.product.dto.ImageRequest;
import com.mercadolibre.bff.domain.product.dto.ProductAttributeDto;
import com.mercadolibre.bff.domain.product.dto.ProductDto;
import com.mercadolibre.bff.domain.product.dto.ProductImageDto;
import com.mercadolibre.bff.domain.product.entity.ProductAttributeEntity;
import com.mercadolibre.bff.domain.product.entity.ProductEntity;
import com.mercadolibre.bff.domain.product.entity.ProductImageEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ProductMapper {

    @Mapping(source = "attributes", target = "attributes")
    @Mapping(source = "images", target = "images")
    ProductDto toDto(ProductEntity entity);

    ProductAttributeDto toAttributeDto(ProductAttributeEntity entity);

    @Mapping(source = "primary", target = "isPrimary")
    @Mapping(source = "imageId", target = "id")
    ProductImageDto toImageDto(ProductImageEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "itemId", source = "itemId")
    @Mapping(target = "sellerId", source = "sellerId")
    @Mapping(target = "status", constant = "ACTIVE")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "attributes", ignore = true)
    @Mapping(target = "images", ignore = true)
    ProductEntity toEntity(CreateItemRequest request, String sellerId, String itemId);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "itemId", source = "itemId")
    @Mapping(target = "name", source = "request.name")
    @Mapping(target = "value", source = "request.value")
    ProductAttributeEntity toAttributeEntity(AttributeRequest request, String itemId);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "imageId", ignore = true)
    @Mapping(target = "itemId", source = "itemId")
    @Mapping(target = "primary", source = "request.isPrimary")
    @Mapping(target = "sortOrder", constant = "0")
    ProductImageEntity toImageEntity(ImageRequest request, String itemId);
}
