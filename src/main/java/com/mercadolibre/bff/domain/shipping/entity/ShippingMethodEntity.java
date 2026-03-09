package com.mercadolibre.bff.domain.shipping.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "shipping_methods")
public class ShippingMethodEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "method_id", nullable = false, unique = true)
    private String methodId;

    // insertable/updatable=false: column is managed by ShippingOptionEntity's @JoinColumn
    @Column(name = "item_id", nullable = false, insertable = false, updatable = false)
    private String itemId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private double cost;

    public Long getId() { return id; }
    public String getMethodId() { return methodId; }
    public void setMethodId(final String methodId) { this.methodId = methodId; }
    public String getItemId() { return itemId; }
    public void setItemId(final String itemId) { this.itemId = itemId; }
    public String getName() { return name; }
    public void setName(final String name) { this.name = name; }
    public double getCost() { return cost; }
    public void setCost(final double cost) { this.cost = cost; }
}
