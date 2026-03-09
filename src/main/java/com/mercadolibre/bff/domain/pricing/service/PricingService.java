package com.mercadolibre.bff.domain.pricing.service;

import com.mercadolibre.bff.domain.pricing.dto.PricingDto;
import com.mercadolibre.bff.domain.pricing.dto.PricingRequest;
import com.mercadolibre.bff.domain.pricing.entity.InstallmentEntity;
import com.mercadolibre.bff.domain.pricing.entity.PricingEntity;
import com.mercadolibre.bff.domain.pricing.mapper.PricingMapper;
import com.mercadolibre.bff.domain.pricing.repository.InstallmentRepository;
import com.mercadolibre.bff.domain.pricing.repository.PricingRepository;
import com.mercadolibre.bff.shared.exception.ItemNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class PricingService {

    private final PricingRepository pricingRepository;
    private final InstallmentRepository installmentRepository;
    private final PricingMapper pricingMapper;

    public PricingService(final PricingRepository pricingRepository,
                          final InstallmentRepository installmentRepository,
                          final PricingMapper pricingMapper) {
        this.pricingRepository = pricingRepository;
        this.installmentRepository = installmentRepository;
        this.pricingMapper = pricingMapper;
    }

    public PricingDto findByItemId(final String itemId) {
        final PricingEntity entity = pricingRepository.findByItemId(itemId)
                .orElseThrow(() -> new ItemNotFoundException(itemId));
        final InstallmentEntity installment = installmentRepository.findByItemId(itemId).orElse(null);
        return pricingMapper.toDto(entity, installment);
    }

    @Transactional("pricingTransactionManager")
    public PricingDto create(final PricingRequest request, final String itemId) {
        final PricingEntity entity = pricingMapper.toEntity(request, itemId);
        entity.setDiscountPercentage(computeDiscount(request.originalPrice(), request.salePrice()));
        entity.setUpdatedAt(Instant.now().toString());
        final PricingEntity saved = pricingRepository.save(entity);

        final InstallmentEntity installment = buildAndSaveInstallment(request, itemId);
        return pricingMapper.toDto(saved, installment);
    }

    @Transactional("pricingTransactionManager")
    public PricingDto update(final PricingRequest request, final String itemId) {
        final PricingEntity entity = pricingRepository.findByItemId(itemId)
                .orElseThrow(() -> new ItemNotFoundException(itemId));

        entity.setOriginalPrice(request.originalPrice());
        entity.setSalePrice(request.salePrice());
        entity.setCurrency(request.currency());
        entity.setDiscountPercentage(computeDiscount(request.originalPrice(), request.salePrice()));
        entity.setUpdatedAt(Instant.now().toString());
        final PricingEntity saved = pricingRepository.save(entity);

        // Replace installment: delete old, save new
        installmentRepository.deleteByItemId(itemId);
        final InstallmentEntity installment = buildAndSaveInstallment(request, itemId);
        return pricingMapper.toDto(saved, installment);
    }

    private double computeDiscount(final double originalPrice, final double salePrice) {
        if (originalPrice <= 0) return 0;
        return ((originalPrice - salePrice) / originalPrice) * 100.0;
    }

    private InstallmentEntity buildAndSaveInstallment(final PricingRequest request, final String itemId) {
        if (request.installments() == null) return null;
        final InstallmentEntity inst = pricingMapper.toInstallmentEntity(request.installments(), itemId);
        inst.setAmount(request.salePrice() / request.installments().quantity());
        return installmentRepository.save(inst);
    }
}
