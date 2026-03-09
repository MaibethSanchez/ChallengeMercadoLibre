package com.mercadolibre.bff.domain.product.repository;

import com.mercadolibre.bff.domain.product.entity.ProductImageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductImageRepository extends JpaRepository<ProductImageEntity, Long> {

    @Modifying
    @Query("DELETE FROM ProductImageEntity i WHERE i.itemId = :itemId")
    void deleteAllByItemId(@Param("itemId") String itemId);
}
