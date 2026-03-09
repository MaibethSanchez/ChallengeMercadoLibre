package com.mercadolibre.bff.domain.pricing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// InstallmentEntity is loaded separately via InstallmentRepository to avoid JPA join
// complexity with SQLite TEXT foreign keys (item_id TEXT → item_id TEXT).
@Entity
@Table(name = "pricing")
public class PricingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "item_id", nullable = false, unique = true)
    private String itemId;

    @Column(name = "original_price", nullable = false)
    private double originalPrice;

    @Column(name = "sale_price", nullable = false)
    private double salePrice;

    @Column(nullable = false)
    private String currency;

    @Column(name = "discount_percentage", nullable = false)
    private double discountPercentage;

    @Column(name = "updated_at", nullable = false)
    private String updatedAt;

    public Long getId() { return id; }
    public String getItemId() { return itemId; }
    public void setItemId(final String itemId) { this.itemId = itemId; }
    public double getOriginalPrice() { return originalPrice; }
    public void setOriginalPrice(final double originalPrice) { this.originalPrice = originalPrice; }
    public double getSalePrice() { return salePrice; }
    public void setSalePrice(final double salePrice) { this.salePrice = salePrice; }
    public String getCurrency() { return currency; }
    public void setCurrency(final String currency) { this.currency = currency; }
    public double getDiscountPercentage() { return discountPercentage; }
    public void setDiscountPercentage(final double discountPercentage) { this.discountPercentage = discountPercentage; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(final String updatedAt) { this.updatedAt = updatedAt; }
}
