package com.mercadolibre.bff.domain.seller.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sellers")
public class SellerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "seller_id", nullable = false, unique = true)
    private String sellerId;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Column(name = "reputation_level", nullable = false)
    private String reputationLevel;

    @Column(name = "positive_rating_percent", nullable = false)
    private double positiveRatingPercent;

    @Column(name = "total_sales", nullable = false)
    private int totalSales;

    @Column(name = "created_at", nullable = false)
    private String createdAt;

    @Column(name = "updated_at", nullable = false)
    private String updatedAt;

    public Long getId() { return id; }
    public String getSellerId() { return sellerId; }
    public void setSellerId(final String sellerId) { this.sellerId = sellerId; }
    public String getEmail() { return email; }
    public void setEmail(final String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(final String passwordHash) { this.passwordHash = passwordHash; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(final String displayName) { this.displayName = displayName; }
    public String getReputationLevel() { return reputationLevel; }
    public void setReputationLevel(final String reputationLevel) { this.reputationLevel = reputationLevel; }
    public double getPositiveRatingPercent() { return positiveRatingPercent; }
    public void setPositiveRatingPercent(final double positiveRatingPercent) { this.positiveRatingPercent = positiveRatingPercent; }
    public int getTotalSales() { return totalSales; }
    public void setTotalSales(final int totalSales) { this.totalSales = totalSales; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(final String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(final String updatedAt) { this.updatedAt = updatedAt; }
}
