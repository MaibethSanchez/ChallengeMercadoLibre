package com.mercadolibre.bff.domain.shipping.mapper;

import com.mercadolibre.bff.domain.shipping.dto.ShippingDto;
import com.mercadolibre.bff.domain.shipping.entity.ShippingMethodEntity;
import com.mercadolibre.bff.domain.shipping.entity.ShippingOptionEntity;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ShippingMapperTest {

    private final ShippingMapper mapper = Mappers.getMapper(ShippingMapper.class);

    @Test
    void toDto_mapsScalarFields() {
        // Arrange
        final ShippingOptionEntity entity = new ShippingOptionEntity();
        entity.setItemId("MLI-001");
        entity.setFree(true);
        entity.setEstimatedDeliveryDays(2);

        // Act
        final ShippingDto dto = mapper.toDto(entity);

        // Assert
        assertThat(dto.isFree()).isTrue();
        assertThat(dto.estimatedDeliveryDays()).isEqualTo(2);
    }

    @Test
    void toDto_mapsMethods() {
        // Arrange
        final ShippingMethodEntity method = new ShippingMethodEntity();
        method.setMethodId("METHOD-01");
        method.setName("Express");
        method.setCost(150.0);

        final ShippingOptionEntity entity = new ShippingOptionEntity();
        entity.setItemId("MLI-001");
        entity.setFree(false);
        entity.setEstimatedDeliveryDays(3);
        entity.setMethods(List.of(method));

        // Act
        final ShippingDto dto = mapper.toDto(entity);

        // Assert
        assertThat(dto.methods()).hasSize(1);
        assertThat(dto.methods().get(0).id()).isEqualTo("METHOD-01");
        assertThat(dto.methods().get(0).name()).isEqualTo("Express");
        assertThat(dto.methods().get(0).cost()).isCloseTo(150.0, within(0.001));
    }

    @Test
    void toDto_emptyMethods_returnsEmptyList() {
        // Arrange
        final ShippingOptionEntity entity = new ShippingOptionEntity();
        entity.setItemId("MLI-001");
        entity.setFree(false);
        entity.setEstimatedDeliveryDays(5);
        entity.setMethods(List.of());

        // Act
        final ShippingDto dto = mapper.toDto(entity);

        // Assert
        assertThat(dto.methods()).isEmpty();
    }
}
