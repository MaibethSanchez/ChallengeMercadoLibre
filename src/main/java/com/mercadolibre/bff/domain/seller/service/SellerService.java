package com.mercadolibre.bff.domain.seller.service;

import com.mercadolibre.bff.domain.seller.dto.SellerDto;
import com.mercadolibre.bff.domain.seller.mapper.SellerMapper;
import com.mercadolibre.bff.domain.seller.repository.SellerRepository;
import com.mercadolibre.bff.shared.exception.ItemNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class SellerService {

    private final SellerRepository sellerRepository;
    private final SellerMapper sellerMapper;

    public SellerService(final SellerRepository sellerRepository,
                         final SellerMapper sellerMapper) {
        this.sellerRepository = sellerRepository;
        this.sellerMapper = sellerMapper;
    }

    public SellerDto findBySellerId(final String sellerId) {
        return sellerRepository.findBySellerId(sellerId)
                .map(sellerMapper::toDto)
                .orElseThrow(() -> new ItemNotFoundException("Seller not found: " + sellerId));
    }
}
