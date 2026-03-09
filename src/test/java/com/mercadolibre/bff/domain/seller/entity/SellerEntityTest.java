package com.mercadolibre.bff.domain.seller.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SellerEntityTest {

    @Test
    void settersAndGetters_roundTrip() {
        final SellerEntity entity = new SellerEntity();

        entity.setSellerId("SELLER-01");
        entity.setEmail("seller@example.com");
        entity.setPasswordHash("hashed_secret");
        entity.setDisplayName("Best Seller");
        entity.setReputationLevel("GOLD");
        entity.setPositiveRatingPercent(98.5);
        entity.setTotalSales(1200);
        entity.setCreatedAt("2024-01-01T00:00:00Z");
        entity.setUpdatedAt("2024-06-01T00:00:00Z");

        assertThat(entity.getId()).isNull();
        assertThat(entity.getSellerId()).isEqualTo("SELLER-01");
        assertThat(entity.getEmail()).isEqualTo("seller@example.com");
        assertThat(entity.getPasswordHash()).isEqualTo("hashed_secret");
        assertThat(entity.getDisplayName()).isEqualTo("Best Seller");
        assertThat(entity.getReputationLevel()).isEqualTo("GOLD");
        assertThat(entity.getPositiveRatingPercent()).isEqualTo(98.5);
        assertThat(entity.getTotalSales()).isEqualTo(1200);
        assertThat(entity.getCreatedAt()).isEqualTo("2024-01-01T00:00:00Z");
        assertThat(entity.getUpdatedAt()).isEqualTo("2024-06-01T00:00:00Z");
    }
}
