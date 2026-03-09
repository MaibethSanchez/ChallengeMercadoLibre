package com.mercadolibre.bff.domain.shipping.service;

import com.mercadolibre.bff.domain.shipping.dto.ShippingDto;
import com.mercadolibre.bff.domain.shipping.mapper.ShippingMapper;
import com.mercadolibre.bff.domain.shipping.repository.ShippingRepository;
import com.mercadolibre.bff.shared.exception.ItemNotFoundException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShippingService {

    private final ShippingRepository shippingRepository;
    private final ShippingMapper shippingMapper;

    public ShippingService(final ShippingRepository shippingRepository,
                           final ShippingMapper shippingMapper) {
        this.shippingRepository = shippingRepository;
        this.shippingMapper = shippingMapper;
    }

    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 200))
    @Transactional(value = "shippingTransactionManager", readOnly = true)
    public ShippingDto findByItemId(final String itemId) {
        return shippingRepository.findByItemId(itemId)
                .map(shippingMapper::toDto)
                .orElseThrow(() -> new ItemNotFoundException(itemId));
    }
}
