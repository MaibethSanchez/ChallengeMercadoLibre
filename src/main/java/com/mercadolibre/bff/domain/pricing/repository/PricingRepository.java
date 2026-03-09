package com.mercadolibre.bff.domain.pricing.repository;

import com.mercadolibre.bff.domain.pricing.entity.PricingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PricingRepository extends JpaRepository<PricingEntity, Long> {

    Optional<PricingEntity> findByItemId(String itemId);

    void deleteByItemId(String itemId);
}
