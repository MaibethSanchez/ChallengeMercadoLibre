package com.mercadolibre.bff.domain.product.repository;

/**
 * Spring Data interface projection used by ProductRepository.findAllBySellerId().
 * Returns a lightweight view of products for the seller's item list endpoint.
 */
public interface SellerItemProjection {
    String getItemId();
    String getTitle();
    String getStatus();
    String getCategory();
    String getCondition();
    int getStock();
    String getCreatedAt();
    String getUpdatedAt();
}
