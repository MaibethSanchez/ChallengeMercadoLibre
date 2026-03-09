package com.mercadolibre.bff.domain.product.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.SQLRestriction;

import java.util.ArrayList;
import java.util.List;

// @SQLRestriction replaces deprecated @Where in Hibernate 6.4.x.
// Queries through this entity will automatically filter out DELETED products.
// @Modifying @Query methods bypass this restriction for soft-delete writes.
@Entity
@Table(name = "products")
@SQLRestriction("status != 'DELETED'")
public class ProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "item_id", nullable = false, unique = true)
    private String itemId;

    @Column(name = "seller_id", nullable = false)
    private String sellerId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private String condition;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    private int stock;

    @Column(name = "created_at", nullable = false)
    private String createdAt;

    @Column(name = "updated_at", nullable = false)
    private String updatedAt;

    @Column(name = "deleted_at")
    private String deletedAt;

    // @Fetch(SELECT) + @BatchSize: Hibernate 6 defaults to JOIN-fetch for @OneToMany
    // with @JoinColumn on a non-PK column (item_id), which produces N duplicate rows
    // in the parent query and triggers NonUniqueResultException. SELECT mode forces
    // Hibernate to load children in a separate batched SELECT within the same session.
    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.LAZY, orphanRemoval = true)
    @JoinColumn(name = "item_id", referencedColumnName = "item_id")
    @Fetch(FetchMode.SELECT)
    @BatchSize(size = 20)
    private List<ProductAttributeEntity> attributes = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.LAZY, orphanRemoval = true)
    @JoinColumn(name = "item_id", referencedColumnName = "item_id")
    @Fetch(FetchMode.SELECT)
    @BatchSize(size = 20)
    private List<ProductImageEntity> images = new ArrayList<>();

    public Long getId() { return id; }
    public String getItemId() { return itemId; }
    public void setItemId(final String itemId) { this.itemId = itemId; }
    public String getSellerId() { return sellerId; }
    public void setSellerId(final String sellerId) { this.sellerId = sellerId; }
    public String getTitle() { return title; }
    public void setTitle(final String title) { this.title = title; }
    public String getCategory() { return category; }
    public void setCategory(final String category) { this.category = category; }
    public String getCondition() { return condition; }
    public void setCondition(final String condition) { this.condition = condition; }
    public String getStatus() { return status; }
    public void setStatus(final String status) { this.status = status; }
    public int getStock() { return stock; }
    public void setStock(final int stock) { this.stock = stock; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(final String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(final String updatedAt) { this.updatedAt = updatedAt; }
    public String getDeletedAt() { return deletedAt; }
    public void setDeletedAt(final String deletedAt) { this.deletedAt = deletedAt; }
    public List<ProductAttributeEntity> getAttributes() { return attributes; }
    public void setAttributes(final List<ProductAttributeEntity> attributes) { this.attributes = attributes; }
    public List<ProductImageEntity> getImages() { return images; }
    public void setImages(final List<ProductImageEntity> images) { this.images = images; }
}
