package com.mercadolibre.bff.domain.shipping.entity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ShippingEntityTest {

    @Test
    void shippingOptionEntity_settersAndGetters_roundTrip() {
        final ShippingOptionEntity entity = new ShippingOptionEntity();

        entity.setItemId("MLI-001");
        entity.setFree(true);
        entity.setEstimatedDeliveryDays(3);

        final ShippingMethodEntity method = new ShippingMethodEntity();
        method.setMethodId("METHOD-01");
        method.setItemId("MLI-001");
        method.setName("Express");
        method.setCost(150.0);
        entity.setMethods(List.of(method));

        assertThat(entity.getId()).isNull();
        assertThat(entity.getItemId()).isEqualTo("MLI-001");
        assertThat(entity.isFree()).isTrue();
        assertThat(entity.getEstimatedDeliveryDays()).isEqualTo(3);
        assertThat(entity.getMethods()).hasSize(1);
    }

    @Test
    void shippingMethodEntity_settersAndGetters_roundTrip() {
        final ShippingMethodEntity method = new ShippingMethodEntity();

        method.setMethodId("METHOD-02");
        method.setItemId("MLI-002");
        method.setName("Standard");
        method.setCost(50.0);

        assertThat(method.getId()).isNull();
        assertThat(method.getMethodId()).isEqualTo("METHOD-02");
        assertThat(method.getItemId()).isEqualTo("MLI-002");
        assertThat(method.getName()).isEqualTo("Standard");
        assertThat(method.getCost()).isEqualTo(50.0);
    }
}
