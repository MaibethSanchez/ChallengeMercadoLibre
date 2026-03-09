package com.mercadolibre.bff.domain.pricing.repository;

import com.mercadolibre.bff.domain.pricing.entity.InstallmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InstallmentRepository extends JpaRepository<InstallmentEntity, Long> {

    Optional<InstallmentEntity> findByItemId(String itemId);

    void deleteByItemId(String itemId);
}
