package com.mercadolibre.bff.domain.review.mapper;

import com.mercadolibre.bff.domain.review.dto.CreateReviewRequest;
import com.mercadolibre.bff.domain.review.dto.ReviewDto;
import com.mercadolibre.bff.domain.review.dto.ReviewResponse;
import com.mercadolibre.bff.domain.review.entity.ReviewEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ReviewMapper {

    ReviewDto toDto(ReviewEntity entity);

    @Mapping(target = "itemId", source = "itemId")
    ReviewResponse toResponse(ReviewEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "reviewId", source = "reviewId")
    @Mapping(target = "itemId", source = "itemId")
    @Mapping(target = "buyerAlias", source = "callerId")
    @Mapping(target = "rating", source = "request.rating")
    @Mapping(target = "comment", source = "request.comment")
    @Mapping(target = "createdAt", ignore = true)
    ReviewEntity toEntity(CreateReviewRequest request, String itemId, String reviewId, String callerId);
}
