package com.mercadolibre.bff.domain.pricing.service;

import com.mercadolibre.bff.domain.pricing.dto.InstallmentDto;
import com.mercadolibre.bff.domain.pricing.dto.InstallmentRequest;
import com.mercadolibre.bff.domain.pricing.dto.PricingDto;
import com.mercadolibre.bff.domain.pricing.dto.PricingRequest;
import com.mercadolibre.bff.domain.pricing.entity.InstallmentEntity;
import com.mercadolibre.bff.domain.pricing.entity.PricingEntity;
import com.mercadolibre.bff.domain.pricing.mapper.PricingMapper;
import com.mercadolibre.bff.domain.pricing.repository.InstallmentRepository;
import com.mercadolibre.bff.domain.pricing.repository.PricingRepository;
import com.mercadolibre.bff.shared.exception.ItemNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PricingServiceTest {

    @Mock private PricingRepository pricingRepository;
    @Mock private InstallmentRepository installmentRepository;
    @Mock private PricingMapper pricingMapper;

    private PricingService pricingService;

    @BeforeEach
    void setUp() {
        pricingService = new PricingService(pricingRepository, installmentRepository, pricingMapper);
    }

    private PricingEntity buildEntity(final String itemId, final double original, final double sale) {
        final PricingEntity e = new PricingEntity();
        e.setItemId(itemId);
        e.setOriginalPrice(original);
        e.setSalePrice(sale);
        e.setCurrency("CLP");
        e.setDiscountPercentage(0);
        e.setUpdatedAt("2024-01-01T00:00:00Z");
        return e;
    }

    // --- findByItemId ---

    @Test
    void findByItemId_missing_throwsItemNotFoundException() {
        when(pricingRepository.findByItemId("MISSING")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pricingService.findByItemId("MISSING"))
                .isInstanceOf(ItemNotFoundException.class);
    }

    @Test
    void findByItemId_existing_returnsMappedDto() {
        final PricingEntity entity = buildEntity("MLI-001", 1000.0, 800.0);
        when(pricingRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));
        when(installmentRepository.findByItemId("MLI-001")).thenReturn(Optional.empty());
        final PricingDto expected = new PricingDto(1000.0, 800.0, "CLP", 20.0, null);
        when(pricingMapper.toDto(entity, null)).thenReturn(expected);

        final PricingDto result = pricingService.findByItemId("MLI-001");

        assertThat(result.originalPrice()).isEqualTo(1000.0);
        assertThat(result.salePrice()).isEqualTo(800.0);
    }

    // --- discount computation ---

    @Test
    void create_computesDiscountPercentageCorrectly() {
        final PricingRequest request = new PricingRequest(1000.0, 800.0, "CLP", null);
        final PricingEntity entity = buildEntity("MLI-001", 1000.0, 800.0);
        when(pricingMapper.toEntity(request, "MLI-001")).thenReturn(entity);
        when(pricingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        final PricingDto expected = new PricingDto(1000.0, 800.0, "CLP", 20.0, null);
        when(pricingMapper.toDto(any(), any())).thenReturn(expected);

        final PricingDto result = pricingService.create(request, "MLI-001");

        // Verify discount was set on entity before save: 20% = (1000-800)/1000*100
        assertThat(entity.getDiscountPercentage()).isCloseTo(20.0, within(0.001));
        assertThat(result).isNotNull();
    }

    @Test
    void create_zeroOriginalPrice_discountIsZero() {
        final PricingRequest request = new PricingRequest(0.01, 0.01, "CLP", null);
        final PricingEntity entity = buildEntity("MLI-001", 0.01, 0.01);
        when(pricingMapper.toEntity(request, "MLI-001")).thenReturn(entity);
        when(pricingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(pricingMapper.toDto(any(), any())).thenReturn(new PricingDto(0.01, 0.01, "CLP", 0, null));

        pricingService.create(request, "MLI-001");

        // originalPrice <= 0 returns 0
        assertThat(entity.getDiscountPercentage()).isZero();
    }

    @Test
    void create_withInstallments_savesInstallmentEntity() {
        final InstallmentRequest installmentRequest = new InstallmentRequest(3, false);
        final PricingRequest request = new PricingRequest(1200.0, 900.0, "CLP", installmentRequest);
        final PricingEntity entity = buildEntity("MLI-001", 1200.0, 900.0);
        when(pricingMapper.toEntity(request, "MLI-001")).thenReturn(entity);
        when(pricingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        final InstallmentEntity instEntity = new InstallmentEntity();
        instEntity.setItemId("MLI-001");
        instEntity.setQuantity(3);
        instEntity.setHasInterest(false);
        when(pricingMapper.toInstallmentEntity(installmentRequest, "MLI-001")).thenReturn(instEntity);
        when(installmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        final PricingDto expected = new PricingDto(1200.0, 900.0, "CLP", 25.0,
                new InstallmentDto(3, 300.0, false));
        when(pricingMapper.toDto(any(), any())).thenReturn(expected);

        final PricingDto result = pricingService.create(request, "MLI-001");

        verify(installmentRepository).save(any());
        // Amount = salePrice / quantity = 900 / 3 = 300
        assertThat(instEntity.getAmount()).isCloseTo(300.0, within(0.001));
        assertThat(result.installments()).isNotNull();
    }

    // --- update ---

    @Test
    void update_missingPricing_throwsItemNotFoundException() {
        when(pricingRepository.findByItemId("MISSING")).thenReturn(Optional.empty());
        final PricingRequest request = new PricingRequest(1000.0, 800.0, "CLP", null);

        assertThatThrownBy(() -> pricingService.update(request, "MISSING"))
                .isInstanceOf(ItemNotFoundException.class);
    }

    @Test
    void update_existingPricingNoInstallments_updatesAndDeletesOldInstallment() {
        final PricingEntity entity = buildEntity("MLI-001", 1000.0, 800.0);
        when(pricingRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));
        when(pricingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        final PricingDto expected = new PricingDto(1200.0, 900.0, "CLP", 25.0, null);
        when(pricingMapper.toDto(any(), any())).thenReturn(expected);

        final PricingRequest request = new PricingRequest(1200.0, 900.0, "CLP", null);
        final PricingDto result = pricingService.update(request, "MLI-001");

        verify(installmentRepository).deleteByItemId("MLI-001");
        assertThat(entity.getOriginalPrice()).isEqualTo(1200.0);
        assertThat(entity.getSalePrice()).isEqualTo(900.0);
        assertThat(result).isNotNull();
    }

    @Test
    void update_existingPricingWithInstallments_replacesInstallment() {
        final PricingEntity entity = buildEntity("MLI-001", 1000.0, 800.0);
        when(pricingRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));
        when(pricingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        final InstallmentEntity instEntity = new InstallmentEntity();
        instEntity.setItemId("MLI-001");
        instEntity.setQuantity(6);
        instEntity.setHasInterest(false);
        final InstallmentRequest installmentRequest = new InstallmentRequest(6, false);
        when(pricingMapper.toInstallmentEntity(installmentRequest, "MLI-001")).thenReturn(instEntity);
        when(installmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        final PricingDto expected = new PricingDto(1200.0, 900.0, "CLP", 25.0,
                new InstallmentDto(6, 150.0, false));
        when(pricingMapper.toDto(any(), any())).thenReturn(expected);

        final PricingRequest request = new PricingRequest(1200.0, 900.0, "CLP", installmentRequest);
        final PricingDto result = pricingService.update(request, "MLI-001");

        verify(installmentRepository).deleteByItemId("MLI-001");
        verify(installmentRepository).save(any());
        assertThat(instEntity.getAmount()).isCloseTo(150.0, within(0.001));
        assertThat(result.installments()).isNotNull();
    }

    @Test
    void findByItemId_withInstallment_returnsDtoWithInstallment() {
        final PricingEntity entity = buildEntity("MLI-002", 500.0, 450.0);
        final InstallmentEntity instEntity = new InstallmentEntity();
        instEntity.setItemId("MLI-002");
        instEntity.setQuantity(3);
        instEntity.setHasInterest(false);
        when(pricingRepository.findByItemId("MLI-002")).thenReturn(Optional.of(entity));
        when(installmentRepository.findByItemId("MLI-002")).thenReturn(Optional.of(instEntity));
        final PricingDto expected = new PricingDto(500.0, 450.0, "CLP", 10.0,
                new InstallmentDto(3, 150.0, false));
        when(pricingMapper.toDto(entity, instEntity)).thenReturn(expected);

        final PricingDto result = pricingService.findByItemId("MLI-002");

        assertThat(result.installments()).isNotNull();
        assertThat(result.installments().quantity()).isEqualTo(3);
    }
}
