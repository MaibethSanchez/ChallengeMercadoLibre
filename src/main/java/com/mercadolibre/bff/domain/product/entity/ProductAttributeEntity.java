package com.mercadolibre.bff.domain.product.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_attributes")
public class ProductAttributeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "item_id", nullable = false)
    private String itemId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String value;

    public Long getId() { return id; }
    public String getItemId() { return itemId; }
    public void setItemId(final String itemId) { this.itemId = itemId; }
    public String getName() { return name; }
    public void setName(final String name) { this.name = name; }
    public String getValue() { return value; }
    public void setValue(final String value) { this.value = value; }
}
