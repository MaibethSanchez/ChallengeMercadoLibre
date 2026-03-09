package com.mercadolibre.bff.domain.product.entity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProductEntityTest {

    @Test
    void productEntity_settersAndGetters_roundTrip() {
        final ProductEntity entity = new ProductEntity();

        entity.setItemId("MLI-001");
        entity.setSellerId("SELLER-01");
        entity.setTitle("Test Product");
        entity.setCategory("Electronics");
        entity.setCondition("NEW");
        entity.setStatus("ACTIVE");
        entity.setStock(10);
        entity.setCreatedAt("2024-01-01T00:00:00Z");
        entity.setUpdatedAt("2024-06-01T00:00:00Z");
        entity.setDeletedAt("2024-12-01T00:00:00Z");

        assertThat(entity.getId()).isNull();
        assertThat(entity.getItemId()).isEqualTo("MLI-001");
        assertThat(entity.getSellerId()).isEqualTo("SELLER-01");
        assertThat(entity.getTitle()).isEqualTo("Test Product");
        assertThat(entity.getCategory()).isEqualTo("Electronics");
        assertThat(entity.getCondition()).isEqualTo("NEW");
        assertThat(entity.getStatus()).isEqualTo("ACTIVE");
        assertThat(entity.getStock()).isEqualTo(10);
        assertThat(entity.getCreatedAt()).isEqualTo("2024-01-01T00:00:00Z");
        assertThat(entity.getUpdatedAt()).isEqualTo("2024-06-01T00:00:00Z");
        assertThat(entity.getDeletedAt()).isEqualTo("2024-12-01T00:00:00Z");
    }

    @Test
    void productAttributeEntity_settersAndGetters_roundTrip() {
        final ProductAttributeEntity entity = new ProductAttributeEntity();

        entity.setItemId("MLI-001");
        entity.setName("Color");
        entity.setValue("Black");

        assertThat(entity.getId()).isNull();
        assertThat(entity.getItemId()).isEqualTo("MLI-001");
        assertThat(entity.getName()).isEqualTo("Color");
        assertThat(entity.getValue()).isEqualTo("Black");
    }

    @Test
    void productImageEntity_settersAndGetters_roundTrip() {
        final ProductImageEntity entity = new ProductImageEntity();

        entity.setImageId("IMG-001");
        entity.setItemId("MLI-001");
        entity.setUrl("https://example.com/img.jpg");
        entity.setPrimary(true);
        entity.setSortOrder(1);

        assertThat(entity.getId()).isNull();
        assertThat(entity.getImageId()).isEqualTo("IMG-001");
        assertThat(entity.getItemId()).isEqualTo("MLI-001");
        assertThat(entity.getUrl()).isEqualTo("https://example.com/img.jpg");
        assertThat(entity.isPrimary()).isTrue();
        assertThat(entity.getSortOrder()).isEqualTo(1);
    }

    @Test
    void productEntity_defaultCollections_areNotNull() {
        final ProductEntity entity = new ProductEntity();

        assertThat(entity.getAttributes()).isNotNull().isEmpty();
        assertThat(entity.getImages()).isNotNull().isEmpty();
    }

    @Test
    void productEntity_setCollections_roundTrip() {
        final ProductEntity entity = new ProductEntity();
        final ProductAttributeEntity attr = new ProductAttributeEntity();
        attr.setName("Size");
        attr.setValue("M");
        final ProductImageEntity img = new ProductImageEntity();
        img.setUrl("https://example.com/img.jpg");

        entity.setAttributes(List.of(attr));
        entity.setImages(List.of(img));

        assertThat(entity.getAttributes()).hasSize(1);
        assertThat(entity.getImages()).hasSize(1);
    }
}
