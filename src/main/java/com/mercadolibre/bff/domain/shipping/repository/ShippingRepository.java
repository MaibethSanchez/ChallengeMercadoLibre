package com.mercadolibre.bff.domain.shipping.repository;

import com.mercadolibre.bff.domain.shipping.entity.ShippingOptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShippingRepository extends JpaRepository<ShippingOptionEntity, Long> {

    Optional<ShippingOptionEntity> findByItemId(String itemId);
}
