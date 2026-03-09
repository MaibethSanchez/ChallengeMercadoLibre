package com.mercadolibre.bff.domain.review.mapper;

import com.mercadolibre.bff.domain.review.dto.CreateReviewRequest;
import com.mercadolibre.bff.domain.review.dto.ReviewDto;
import com.mercadolibre.bff.domain.review.dto.ReviewResponse;
import com.mercadolibre.bff.domain.review.entity.ReviewEntity;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class ReviewMapperTest {

    private final ReviewMapper mapper = Mappers.getMapper(ReviewMapper.class);

    @Test
    void toDto_mapsAllFields() {
        // Arrange
        final ReviewEntity entity = new ReviewEntity();
        entity.setReviewId("RVW-001");
        entity.setItemId("MLI-001");
        entity.setRating(4);
        entity.setComment("Good product");
        entity.setBuyerAlias("buyer1");
        entity.setCreatedAt("2024-01-01T00:00:00Z");

        // Act
        final ReviewDto dto = mapper.toDto(entity);

        // Assert
        assertThat(dto.reviewId()).isEqualTo("RVW-001");
        assertThat(dto.rating()).isEqualTo(4);
        assertThat(dto.comment()).isEqualTo("Good product");
        assertThat(dto.buyerAlias()).isEqualTo("buyer1");
        assertThat(dto.createdAt()).isEqualTo("2024-01-01T00:00:00Z");
    }

    @Test
    void toResponse_includesItemId() {
        // Arrange
        final ReviewEntity entity = new ReviewEntity();
        entity.setReviewId("RVW-002");
        entity.setItemId("MLI-005");
        entity.setRating(5);
        entity.setComment("Excellent!");
        entity.setBuyerAlias("buyer2");
        entity.setCreatedAt("2024-03-15T12:00:00Z");

        // Act
        final ReviewResponse response = mapper.toResponse(entity);

        // Assert
        assertThat(response.reviewId()).isEqualTo("RVW-002");
        assertThat(response.itemId()).isEqualTo("MLI-005");
        assertThat(response.rating()).isEqualTo(5);
        assertThat(response.comment()).isEqualTo("Excellent!");
        assertThat(response.buyerAlias()).isEqualTo("buyer2");
        assertThat(response.createdAt()).isEqualTo("2024-03-15T12:00:00Z");
    }

    @Test
    void toEntity_mapsFromRequestPlusSeparateParams() {
        // Arrange
        final CreateReviewRequest request = new CreateReviewRequest(3, "Average quality");

        // Act
        final ReviewEntity entity = mapper.toEntity(request, "MLI-001", "RVW-999", "buyer99");

        // Assert
        assertThat(entity.getItemId()).isEqualTo("MLI-001");
        assertThat(entity.getReviewId()).isEqualTo("RVW-999");
        assertThat(entity.getBuyerAlias()).isEqualTo("buyer99");
        assertThat(entity.getRating()).isEqualTo(3);
        assertThat(entity.getComment()).isEqualTo("Average quality");
        assertThat(entity.getId()).isNull();       // ignored
        assertThat(entity.getCreatedAt()).isNull(); // ignored — set by service
    }

    @Test
    void toEntity_nullComment_preservedAsNull() {
        // Arrange
        final CreateReviewRequest request = new CreateReviewRequest(5, null);

        // Act
        final ReviewEntity entity = mapper.toEntity(request, "MLI-001", "RVW-100", "buyer1");

        // Assert
        assertThat(entity.getComment()).isNull();
    }
}
