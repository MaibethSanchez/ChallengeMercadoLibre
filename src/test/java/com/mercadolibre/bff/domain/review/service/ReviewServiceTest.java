package com.mercadolibre.bff.domain.review.service;

import com.mercadolibre.bff.domain.review.dto.CreateReviewRequest;
import com.mercadolibre.bff.domain.review.dto.ReviewDto;
import com.mercadolibre.bff.domain.review.dto.ReviewResponse;
import com.mercadolibre.bff.domain.review.entity.ReviewEntity;
import com.mercadolibre.bff.domain.review.mapper.ReviewMapper;
import com.mercadolibre.bff.domain.review.repository.ReviewRepository;
import com.mercadolibre.bff.shared.exception.ReviewForbiddenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock private ReviewRepository reviewRepository;
    @Mock private ReviewMapper reviewMapper;

    private ReviewService reviewService;

    @BeforeEach
    void setUp() {
        reviewService = new ReviewService(reviewRepository, reviewMapper);
    }

    private ReviewEntity buildEntity(final String reviewId, final String itemId, final int rating) {
        final ReviewEntity e = new ReviewEntity();
        e.setReviewId(reviewId);
        e.setItemId(itemId);
        e.setRating(rating);
        e.setComment("Good product");
        e.setBuyerAlias("buyer-alias");
        e.setCreatedAt("2024-01-01T00:00:00Z");
        return e;
    }

    // --- create: seller blocked ---

    @Test
    void create_sellerRole_throwsReviewForbiddenException() {
        final CreateReviewRequest request = new CreateReviewRequest(5, "Great!");

        assertThatThrownBy(() -> reviewService.create(request, "MLI-001", "seller-1", "SELLER"))
                .isInstanceOf(ReviewForbiddenException.class)
                .hasMessageContaining("seller-1");
    }

    @Test
    void create_sellerRoleCaseInsensitive_throwsReviewForbiddenException() {
        final CreateReviewRequest request = new CreateReviewRequest(4, "Nice");

        assertThatThrownBy(() -> reviewService.create(request, "MLI-001", "seller-1", "seller"))
                .isInstanceOf(ReviewForbiddenException.class);
    }

    @Test
    void create_buyerRole_savesAndReturnsResponse() {
        final CreateReviewRequest request = new CreateReviewRequest(5, "Excellent!");
        final ReviewEntity entity = buildEntity("RVW-00000001", "MLI-001", 5);
        when(reviewMapper.toEntity(any(), anyString(), anyString(), anyString())).thenReturn(entity);
        when(reviewRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        final ReviewResponse response = new ReviewResponse("RVW-00000001", "MLI-001", 5, "Excellent!", "buyer-alias", "2024-01-01T00:00:00Z");
        when(reviewMapper.toResponse(any())).thenReturn(response);

        final ReviewResponse result = reviewService.create(request, "MLI-001", "buyer-1", "BUYER");

        assertThat(result.reviewId()).startsWith("RVW-");
        verify(reviewRepository).save(any());
    }

    @Test
    void create_sellerDoesNotCallRepository() {
        final CreateReviewRequest request = new CreateReviewRequest(3, "comment");

        assertThatThrownBy(() -> reviewService.create(request, "MLI-001", "seller-1", "SELLER"))
                .isInstanceOf(ReviewForbiddenException.class);

        verify(reviewRepository, never()).save(any());
    }

    // --- findByItemId pagination ---

    @Test
    void findByItemId_returnsPaginatedResults() {
        final ReviewEntity entity = buildEntity("RVW-001", "MLI-001", 4);
        final Page<ReviewEntity> page = new PageImpl<>(List.of(entity));
        when(reviewRepository.findAllByItemId(anyString(), any())).thenReturn(page);
        final ReviewDto dto = new ReviewDto("RVW-001", 4, "Good", "alias", "2024-01-01T00:00:00Z");
        when(reviewMapper.toDto(entity)).thenReturn(dto);

        final Page<ReviewDto> result = reviewService.findByItemId("MLI-001", PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).reviewId()).isEqualTo("RVW-001");
    }

    // --- getSummary ---

    @Test
    void getSummary_noReviews_returnsZeroAverage() {
        when(reviewRepository.findAverageRatingByItemId("MLI-001")).thenReturn(null);
        when(reviewRepository.countByItemId("MLI-001")).thenReturn(0L);
        when(reviewRepository.findAllByItemId(anyString(), any())).thenReturn(Page.empty());

        final com.mercadolibre.bff.domain.review.dto.ReviewSummaryDto summary =
                reviewService.getSummary("MLI-001");

        assertThat(summary.averageRating()).isEqualTo(0.0);
        assertThat(summary.totalReviews()).isEqualTo(0L);
    }
}
