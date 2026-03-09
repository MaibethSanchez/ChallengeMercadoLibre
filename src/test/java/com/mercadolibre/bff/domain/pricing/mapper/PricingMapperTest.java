package com.mercadolibre.bff.domain.pricing.mapper;

import com.mercadolibre.bff.domain.pricing.dto.InstallmentRequest;
import com.mercadolibre.bff.domain.pricing.dto.PricingDto;
import com.mercadolibre.bff.domain.pricing.dto.PricingRequest;
import com.mercadolibre.bff.domain.pricing.entity.InstallmentEntity;
import com.mercadolibre.bff.domain.pricing.entity.PricingEntity;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PricingMapperTest {

    private final PricingMapper mapper = Mappers.getMapper(PricingMapper.class);

    @Test
    void toDto_mapsScalarFields() {
        // Arrange
        final PricingEntity pricing = new PricingEntity();
        pricing.setItemId("MLI-001");
        pricing.setOriginalPrice(1000.0);
        pricing.setSalePrice(800.0);
        pricing.setCurrency("CLP");
        pricing.setDiscountPercentage(20.0);
        pricing.setUpdatedAt("2024-01-01T00:00:00Z");

        final InstallmentEntity installment = new InstallmentEntity();
        installment.setItemId("MLI-001");
        installment.setQuantity(3);
        installment.setAmount(266.67);
        installment.setHasInterest(false);

        // Act
        final PricingDto dto = mapper.toDto(pricing, installment);

        // Assert
        assertThat(dto.originalPrice()).isCloseTo(1000.0, within(0.001));
        assertThat(dto.salePrice()).isCloseTo(800.0, within(0.001));
        assertThat(dto.currency()).isEqualTo("CLP");
        assertThat(dto.discountPercentage()).isCloseTo(20.0, within(0.001));
    }

    @Test
    void toDto_mapsInstallmentNestedObject() {
        // Arrange
        final PricingEntity pricing = buildMinimalPricing();

        final InstallmentEntity installment = new InstallmentEntity();
        installment.setQuantity(6);
        installment.setAmount(150.0);
        installment.setHasInterest(true);

        // Act
        final PricingDto dto = mapper.toDto(pricing, installment);

        // Assert
        assertThat(dto.installments()).isNotNull();
        assertThat(dto.installments().quantity()).isEqualTo(6);
        assertThat(dto.installments().amount()).isCloseTo(150.0, within(0.001));
        assertThat(dto.installments().hasInterest()).isTrue();
    }

    @Test
    void toDto_nullInstallment_installmentFieldIsNull() {
        // Arrange
        final PricingEntity pricing = buildMinimalPricing();

        // Act
        final PricingDto dto = mapper.toDto(pricing, null);

        // Assert
        assertThat(dto.installments()).isNull();
    }

    @Test
    void toEntity_mapsRequestFieldsAndIgnoresComputed() {
        // Arrange
        final PricingRequest request = new PricingRequest(1200.0, 900.0, "CLP", null);

        // Act
        final PricingEntity entity = mapper.toEntity(request, "MLI-999");

        // Assert
        assertThat(entity.getItemId()).isEqualTo("MLI-999");
        assertThat(entity.getOriginalPrice()).isCloseTo(1200.0, within(0.001));
        assertThat(entity.getSalePrice()).isCloseTo(900.0, within(0.001));
        assertThat(entity.getCurrency()).isEqualTo("CLP");
        assertThat(entity.getDiscountPercentage()).isCloseTo(0.0, within(0.001)); // ignored — set by service
        assertThat(entity.getId()).isNull();
    }

    @Test
    void toInstallmentEntity_mapsFieldsAndIgnoresAmount() {
        // Arrange
        final InstallmentRequest request = new InstallmentRequest(3, false);

        // Act
        final InstallmentEntity entity = mapper.toInstallmentEntity(request, "MLI-999");

        // Assert
        assertThat(entity.getItemId()).isEqualTo("MLI-999");
        assertThat(entity.getQuantity()).isEqualTo(3);
        assertThat(entity.isHasInterest()).isFalse();
        assertThat(entity.getAmount()).isCloseTo(0.0, within(0.001)); // ignored — computed by service
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private PricingEntity buildMinimalPricing() {
        final PricingEntity entity = new PricingEntity();
        entity.setItemId("MLI-001");
        entity.setOriginalPrice(900.0);
        entity.setSalePrice(900.0);
        entity.setCurrency("CLP");
        entity.setDiscountPercentage(0.0);
        entity.setUpdatedAt("2024-01-01T00:00:00Z");
        return entity;
    }
}
