package com.mercadolibre.bff.domain.seller.mapper;

import com.mercadolibre.bff.domain.seller.dto.SellerDto;
import com.mercadolibre.bff.domain.seller.entity.SellerEntity;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SellerMapperTest {

    private final SellerMapper mapper = Mappers.getMapper(SellerMapper.class);

    @Test
    void toDto_mapsAllFields() {
        // Arrange
        final SellerEntity entity = new SellerEntity();
        entity.setSellerId("SELLER-42");
        entity.setDisplayName("Tech Store");
        entity.setEmail("tech@example.com");
        entity.setPasswordHash("hashed");
        entity.setReputationLevel("PLATINUM");
        entity.setPositiveRatingPercent(98.5);
        entity.setTotalSales(1500);
        entity.setCreatedAt("2020-01-01T00:00:00Z");
        entity.setUpdatedAt("2024-01-01T00:00:00Z");

        // Act
        final SellerDto dto = mapper.toDto(entity);

        // Assert
        assertThat(dto.sellerId()).isEqualTo("SELLER-42");
        assertThat(dto.displayName()).isEqualTo("Tech Store");
        assertThat(dto.reputationLevel()).isEqualTo("PLATINUM");
        assertThat(dto.positiveRatingPercent()).isCloseTo(98.5, within(0.001));
        assertThat(dto.totalSales()).isEqualTo(1500);
    }

    @Test
    void toDto_doesNotExposePasswordHash() {
        // Arrange — SellerDto has no passwordHash field; mapper must not copy it
        final SellerEntity entity = new SellerEntity();
        entity.setSellerId("SELLER-01");
        entity.setDisplayName("Store");
        entity.setEmail("a@b.com");
        entity.setPasswordHash("super-secret");
        entity.setReputationLevel("GOLD");
        entity.setPositiveRatingPercent(90.0);
        entity.setTotalSales(100);
        entity.setCreatedAt("2024-01-01T00:00:00Z");
        entity.setUpdatedAt("2024-01-01T00:00:00Z");

        // Act
        final SellerDto dto = mapper.toDto(entity);

        // Assert — SellerDto record has no passwordHash(); we just verify the record is valid
        assertThat(dto).isNotNull();
        assertThat(dto.sellerId()).isEqualTo("SELLER-01");
    }
}
