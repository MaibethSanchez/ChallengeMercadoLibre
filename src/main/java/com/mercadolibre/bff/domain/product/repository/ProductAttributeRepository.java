package com.mercadolibre.bff.domain.product.repository;

import com.mercadolibre.bff.domain.product.entity.ProductAttributeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductAttributeRepository extends JpaRepository<ProductAttributeEntity, Long> {

    @Modifying
    @Query("DELETE FROM ProductAttributeEntity a WHERE a.itemId = :itemId")
    void deleteAllByItemId(@Param("itemId") String itemId);
}
