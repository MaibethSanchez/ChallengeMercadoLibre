package com.mercadolibre.bff.domain.review.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reviews")
public class ReviewEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false, unique = true)
    private String reviewId;

    @Column(name = "item_id", nullable = false)
    private String itemId;

    @Column(nullable = false)
    private int rating;

    @Column
    private String comment;

    @Column(name = "buyer_alias", nullable = false)
    private String buyerAlias;

    @Column(name = "created_at", nullable = false)
    private String createdAt;

    public Long getId() { return id; }
    public String getReviewId() { return reviewId; }
    public void setReviewId(final String reviewId) { this.reviewId = reviewId; }
    public String getItemId() { return itemId; }
    public void setItemId(final String itemId) { this.itemId = itemId; }
    public int getRating() { return rating; }
    public void setRating(final int rating) { this.rating = rating; }
    public String getComment() { return comment; }
    public void setComment(final String comment) { this.comment = comment; }
    public String getBuyerAlias() { return buyerAlias; }
    public void setBuyerAlias(final String buyerAlias) { this.buyerAlias = buyerAlias; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(final String createdAt) { this.createdAt = createdAt; }
}
