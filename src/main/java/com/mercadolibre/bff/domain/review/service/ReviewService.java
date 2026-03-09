package com.mercadolibre.bff.domain.review.service;

import com.mercadolibre.bff.domain.review.dto.CreateReviewRequest;
import com.mercadolibre.bff.domain.review.dto.ReviewDto;
import com.mercadolibre.bff.domain.review.dto.ReviewResponse;
import com.mercadolibre.bff.domain.review.dto.ReviewSummaryDto;
import com.mercadolibre.bff.domain.review.entity.ReviewEntity;
import com.mercadolibre.bff.domain.review.mapper.ReviewMapper;
import com.mercadolibre.bff.domain.review.repository.ReviewRepository;
import com.mercadolibre.bff.shared.exception.ReviewForbiddenException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ReviewService {

    private static final String ROLE_SELLER = "SELLER";
    private static final int TOP_REVIEWS_LIMIT = 5;

    private final ReviewRepository reviewRepository;
    private final ReviewMapper reviewMapper;

    public ReviewService(final ReviewRepository reviewRepository,
                         final ReviewMapper reviewMapper) {
        this.reviewRepository = reviewRepository;
        this.reviewMapper = reviewMapper;
    }

    public Page<ReviewDto> findByItemId(final String itemId, final Pageable pageable) {
        return reviewRepository.findAllByItemId(itemId, pageable)
                .map(reviewMapper::toDto);
    }

    public ReviewSummaryDto getSummary(final String itemId) {
        final double avg = defaultIfNull(reviewRepository.findAverageRatingByItemId(itemId));
        final long count = reviewRepository.countByItemId(itemId);
        final Pageable top = PageRequest.of(0, TOP_REVIEWS_LIMIT, Sort.by("createdAt").descending());
        final List<ReviewDto> topReviews = reviewRepository.findAllByItemId(itemId, top)
                .map(reviewMapper::toDto).toList();
        return new ReviewSummaryDto(avg, count, topReviews);
    }

    @Transactional("reviewTransactionManager")
    public ReviewResponse create(final CreateReviewRequest request,
                                  final String itemId,
                                  final String callerId,
                                  final String role) {
        // First statement: block sellers from reviewing their own products
        if (ROLE_SELLER.equalsIgnoreCase(role)) {
            throw new ReviewForbiddenException(callerId);
        }
        final String reviewId = "RVW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        final ReviewEntity entity = reviewMapper.toEntity(request, itemId, reviewId, callerId);
        entity.setCreatedAt(Instant.now().toString());
        return reviewMapper.toResponse(reviewRepository.save(entity));
    }

    private double defaultIfNull(final Double value) {
        return value != null ? value : 0.0;
    }
}
