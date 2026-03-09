package com.mercadolibre.bff.domain.product.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_images")
public class ProductImageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "image_id", nullable = false, unique = true)
    private String imageId;

    @Column(name = "item_id", nullable = false)
    private String itemId;

    @Column(nullable = false)
    private String url;

    // SQLite stores boolean as INTEGER 0/1
    @Column(name = "is_primary", nullable = false)
    private boolean isPrimary;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public Long getId() { return id; }
    public String getImageId() { return imageId; }
    public void setImageId(final String imageId) { this.imageId = imageId; }
    public String getItemId() { return itemId; }
    public void setItemId(final String itemId) { this.itemId = itemId; }
    public String getUrl() { return url; }
    public void setUrl(final String url) { this.url = url; }
    public boolean isPrimary() { return isPrimary; }
    public void setPrimary(final boolean primary) { isPrimary = primary; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(final int sortOrder) { this.sortOrder = sortOrder; }
}
