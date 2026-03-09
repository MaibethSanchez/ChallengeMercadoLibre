package com.mercadolibre.bff.domain.review.repository;

import com.mercadolibre.bff.domain.review.entity.ReviewEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Transactional
class ReviewRepositoryTest {

    @Autowired
    private ReviewRepository reviewRepository;

    @BeforeEach
    void setUp() {
        reviewRepository.deleteAll();
        reviewRepository.save(buildReview("RVW-001", "MLI-001", 4, "Good product", "buyer1"));
        reviewRepository.save(buildReview("RVW-002", "MLI-001", 2, "Poor quality", "buyer2"));
        reviewRepository.save(buildReview("RVW-003", "MLI-001", 5, "Excellent!", "buyer3"));
        reviewRepository.save(buildReview("RVW-004", "MLI-002", 3, "Average", "buyer4"));
    }

    @Test
    void findAllByItemId_returnsOnlyMatchingReviews() {
        final Page<ReviewEntity> page =
                reviewRepository.findAllByItemId("MLI-001", PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).extracting(ReviewEntity::getItemId)
                .containsOnly("MLI-001");
    }

    @Test
    void findAllByItemId_paginationRespected() {
        final Page<ReviewEntity> page =
                reviewRepository.findAllByItemId("MLI-001",
                        PageRequest.of(0, 2, Sort.by("rating")));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    void findAllByItemId_unknownItem_returnsEmptyPage() {
        final Page<ReviewEntity> page =
                reviewRepository.findAllByItemId("MLI-UNKNOWN", PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isZero();
    }

    @Test
    void findAverageRatingByItemId_returnsCorrectAverage() {
        // (4 + 2 + 5) / 3 = 3.666...
        final Double avg = reviewRepository.findAverageRatingByItemId("MLI-001");

        assertThat(avg).isNotNull();
        assertThat(avg).isCloseTo(3.666, within(0.01));
    }

    @Test
    void findAverageRatingByItemId_noReviews_returnsNull() {
        final Double avg = reviewRepository.findAverageRatingByItemId("MLI-NONE");

        assertThat(avg).isNull();
    }

    @Test
    void countByItemId_returnsCorrectCount() {
        final long count = reviewRepository.countByItemId("MLI-001");

        assertThat(count).isEqualTo(3);
    }

    @Test
    void countByItemId_otherItem_doesNotMix() {
        assertThat(reviewRepository.countByItemId("MLI-002")).isEqualTo(1);
    }

    private ReviewEntity buildReview(final String reviewId, final String itemId,
                                     final int rating, final String comment,
                                     final String buyerAlias) {
        final ReviewEntity entity = new ReviewEntity();
        entity.setReviewId(reviewId);
        entity.setItemId(itemId);
        entity.setRating(rating);
        entity.setComment(comment);
        entity.setBuyerAlias(buyerAlias);
        entity.setCreatedAt(Instant.now().toString());
        return entity;
    }
}
