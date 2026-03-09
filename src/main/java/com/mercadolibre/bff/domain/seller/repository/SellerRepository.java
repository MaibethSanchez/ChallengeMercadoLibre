package com.mercadolibre.bff.domain.seller.repository;

import com.mercadolibre.bff.domain.seller.entity.SellerEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SellerRepository extends JpaRepository<SellerEntity, Long> {

    Optional<SellerEntity> findBySellerId(String sellerId);
}
