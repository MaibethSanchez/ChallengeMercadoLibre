package com.mercadolibre.bff.domain.pricing.mapper;

import com.mercadolibre.bff.domain.pricing.dto.InstallmentDto;
import com.mercadolibre.bff.domain.pricing.dto.InstallmentRequest;
import com.mercadolibre.bff.domain.pricing.dto.PricingDto;
import com.mercadolibre.bff.domain.pricing.dto.PricingRequest;
import com.mercadolibre.bff.domain.pricing.entity.InstallmentEntity;
import com.mercadolibre.bff.domain.pricing.entity.PricingEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PricingMapper {

    // InstallmentEntity is loaded separately via InstallmentRepository;
    // pass it as a second parameter so the mapper can assemble PricingDto in one call.
    @Mapping(target = "installments", source = "installment")
    PricingDto toDto(PricingEntity pricingEntity, InstallmentEntity installment);

    InstallmentDto installmentToDto(InstallmentEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "itemId", source = "itemId")
    @Mapping(target = "originalPrice", source = "request.originalPrice")
    @Mapping(target = "salePrice", source = "request.salePrice")
    @Mapping(target = "currency", source = "request.currency")
    // discountPercentage is computed in the service — never from client input
    @Mapping(target = "discountPercentage", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    PricingEntity toEntity(PricingRequest request, String itemId);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "itemId", source = "itemId")
    @Mapping(target = "quantity", source = "request.quantity")
    @Mapping(target = "hasInterest", source = "request.hasInterest")
    // amount = salePrice / quantity, computed in service
    @Mapping(target = "amount", ignore = true)
    InstallmentEntity toInstallmentEntity(InstallmentRequest request, String itemId);
}
