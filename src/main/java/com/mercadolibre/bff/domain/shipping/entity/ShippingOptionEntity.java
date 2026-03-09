package com.mercadolibre.bff.domain.shipping.entity;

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

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "shipping_options")
public class ShippingOptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "item_id", nullable = false, unique = true)
    private String itemId;

    @Column(name = "is_free", nullable = false)
    private boolean isFree;

    @Column(name = "estimated_delivery_days", nullable = false)
    private int estimatedDeliveryDays;

    // Same fix as ProductEntity: @Fetch(SELECT) prevents Hibernate 6 from JOIN-fetching
    // this collection in the parent query (non-PK @JoinColumn), which would cause
    // NonUniqueResultException or LazyInitializationException when no session is open.
    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.LAZY, orphanRemoval = true)
    @JoinColumn(name = "item_id", referencedColumnName = "item_id")
    @Fetch(FetchMode.SELECT)
    @BatchSize(size = 20)
    private List<ShippingMethodEntity> methods = new ArrayList<>();

    public Long getId() { return id; }
    public String getItemId() { return itemId; }
    public void setItemId(final String itemId) { this.itemId = itemId; }
    public boolean isFree() { return isFree; }
    public void setFree(final boolean free) { isFree = free; }
    public int getEstimatedDeliveryDays() { return estimatedDeliveryDays; }
    public void setEstimatedDeliveryDays(final int estimatedDeliveryDays) { this.estimatedDeliveryDays = estimatedDeliveryDays; }
    public List<ShippingMethodEntity> getMethods() { return methods; }
    public void setMethods(final List<ShippingMethodEntity> methods) { this.methods = methods; }
}
