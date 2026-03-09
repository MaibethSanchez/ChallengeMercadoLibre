package com.mercadolibre.bff.domain.pricing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "installments")
public class InstallmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Logical FK to pricing.item_id — used as join key in PricingEntity's @OneToOne
    @Column(name = "item_id", nullable = false)
    private String itemId;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private double amount;

    @Column(name = "has_interest", nullable = false)
    private boolean hasInterest;

    public Long getId() { return id; }
    public String getItemId() { return itemId; }
    public void setItemId(final String itemId) { this.itemId = itemId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(final int quantity) { this.quantity = quantity; }
    public double getAmount() { return amount; }
    public void setAmount(final double amount) { this.amount = amount; }
    public boolean isHasInterest() { return hasInterest; }
    public void setHasInterest(final boolean hasInterest) { this.hasInterest = hasInterest; }
}
