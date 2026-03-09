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
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProductMapperTest {

    private final ProductMapper mapper = Mappers.getMapper(ProductMapper.class);

    @Test
    void toDto_mapsAllScalarFields() {
        // Arrange
        final ProductEntity entity = new ProductEntity();
        entity.setItemId("MLI-001");
        entity.setSellerId("SELLER-01");
        entity.setTitle("Smart TV 55\"");
        entity.setCategory("Electronics");
        entity.setCondition("NEW");
        entity.setStatus("ACTIVE");
        entity.setStock(5);
        entity.setCreatedAt("2024-01-01T00:00:00Z");
        entity.setUpdatedAt("2024-06-01T00:00:00Z");

        // Act
        final ProductDto dto = mapper.toDto(entity);

        // Assert
        assertThat(dto.itemId()).isEqualTo("MLI-001");
        assertThat(dto.sellerId()).isEqualTo("SELLER-01");
        assertThat(dto.title()).isEqualTo("Smart TV 55\"");
        assertThat(dto.category()).isEqualTo("Electronics");
        assertThat(dto.condition()).isEqualTo("NEW");
        assertThat(dto.status()).isEqualTo("ACTIVE");
        assertThat(dto.stock()).isEqualTo(5);
        assertThat(dto.createdAt()).isEqualTo("2024-01-01T00:00:00Z");
        assertThat(dto.updatedAt()).isEqualTo("2024-06-01T00:00:00Z");
    }

    @Test
    void toDto_mapsAttributes() {
        // Arrange
        final ProductAttributeEntity attr = new ProductAttributeEntity();
        attr.setName("Color");
        attr.setValue("Black");

        final ProductEntity entity = buildMinimalProduct();
        entity.setAttributes(List.of(attr));

        // Act
        final ProductDto dto = mapper.toDto(entity);

        // Assert
        assertThat(dto.attributes()).hasSize(1);
        assertThat(dto.attributes().get(0).name()).isEqualTo("Color");
        assertThat(dto.attributes().get(0).value()).isEqualTo("Black");
    }

    @Test
    void toDto_mapsImages() {
        // Arrange
        final ProductImageEntity image = new ProductImageEntity();
        image.setImageId("IMG-001");
        image.setUrl("https://example.com/img.jpg");
        image.setPrimary(true);

        final ProductEntity entity = buildMinimalProduct();
        entity.setImages(List.of(image));

        // Act
        final ProductDto dto = mapper.toDto(entity);

        // Assert
        assertThat(dto.images()).hasSize(1);
        assertThat(dto.images().get(0).id()).isEqualTo("IMG-001");
        assertThat(dto.images().get(0).url()).isEqualTo("https://example.com/img.jpg");
        assertThat(dto.images().get(0).isPrimary()).isTrue();
    }

    @Test
    void toEntity_setsStatusActiveAndIgnoresAuditFields() {
        // Arrange
        final CreateItemRequest request = new CreateItemRequest(
                "Smart TV", "Electronics", "NEW", 10,
                List.of(), List.of(), null);

        // Act
        final ProductEntity entity = mapper.toEntity(request, "SELLER-42", "MLI-999");

        // Assert
        assertThat(entity.getItemId()).isEqualTo("MLI-999");
        assertThat(entity.getSellerId()).isEqualTo("SELLER-42");
        assertThat(entity.getTitle()).isEqualTo("Smart TV");
        assertThat(entity.getStatus()).isEqualTo("ACTIVE");
        assertThat(entity.getId()).isNull();       // ignored
        assertThat(entity.getCreatedAt()).isNull(); // ignored — set by service
        assertThat(entity.getUpdatedAt()).isNull(); // ignored — set by service
    }

    @Test
    void toAttributeEntity_mapsNameValueAndItemId() {
        final AttributeRequest request = new AttributeRequest("Color", "Blue");

        final ProductAttributeEntity entity = mapper.toAttributeEntity(request, "MLI-999");

        assertThat(entity.getName()).isEqualTo("Color");
        assertThat(entity.getValue()).isEqualTo("Blue");
        assertThat(entity.getId()).isNull();
    }

    @Test
    void toImageEntity_mapsUrlAndIsPrimary() {
        final ImageRequest request = new ImageRequest("https://example.com/img.jpg", true);

        final ProductImageEntity entity = mapper.toImageEntity(request, "MLI-999");

        assertThat(entity.getUrl()).isEqualTo("https://example.com/img.jpg");
        assertThat(entity.isPrimary()).isTrue();
        assertThat(entity.getSortOrder()).isZero();
        assertThat(entity.getImageId()).isNull();
    }

    @Test
    void toAttributeDto_mapsNameAndValue() {
        final ProductAttributeEntity entity = new ProductAttributeEntity();
        entity.setName("Size");
        entity.setValue("XL");

        final ProductAttributeDto dto = mapper.toAttributeDto(entity);

        assertThat(dto.name()).isEqualTo("Size");
        assertThat(dto.value()).isEqualTo("XL");
    }

    @Test
    void toImageDto_mapsIdFromImageIdAndUrl() {
        final ProductImageEntity entity = new ProductImageEntity();
        entity.setImageId("IMG-ABC");
        entity.setUrl("https://example.com/img.jpg");
        entity.setPrimary(false);

        final ProductImageDto dto = mapper.toImageDto(entity);

        assertThat(dto.id()).isEqualTo("IMG-ABC");
        assertThat(dto.url()).isEqualTo("https://example.com/img.jpg");
        assertThat(dto.isPrimary()).isFalse();
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private ProductEntity buildMinimalProduct() {
        final ProductEntity entity = new ProductEntity();
        entity.setItemId("MLI-001");
        entity.setSellerId("SELLER-01");
        entity.setTitle("Product");
        entity.setCategory("Cat");
        entity.setCondition("NEW");
        entity.setStatus("ACTIVE");
        entity.setStock(1);
        entity.setCreatedAt("2024-01-01T00:00:00Z");
        entity.setUpdatedAt("2024-01-01T00:00:00Z");
        return entity;
    }
}
