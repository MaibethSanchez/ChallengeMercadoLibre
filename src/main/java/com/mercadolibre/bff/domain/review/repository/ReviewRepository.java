package com.mercadolibre.bff.domain.review.repository;

import com.mercadolibre.bff.domain.review.entity.ReviewEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<ReviewEntity, Long> {

    Page<ReviewEntity> findAllByItemId(String itemId, Pageable pageable);

    @Query("SELECT AVG(r.rating) FROM ReviewEntity r WHERE r.itemId = :itemId")
    Double findAverageRatingByItemId(@Param("itemId") String itemId);

    @Query("SELECT COUNT(r) FROM ReviewEntity r WHERE r.itemId = :itemId")
    long countByItemId(@Param("itemId") String itemId);
}
