package com.mercadolibre.bff.domain.product.repository;

import com.mercadolibre.bff.domain.product.entity.ProductEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Transactional
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    private ProductEntity saved;

    @BeforeEach
    void setUp() {
        final ProductEntity entity = new ProductEntity();
        entity.setItemId("MLI-001");
        entity.setSellerId("SELLER-01");
        entity.setTitle("Test Product");
        entity.setCategory("Electronics");
        entity.setCondition("NEW");
        entity.setStatus("ACTIVE");
        entity.setStock(10);
        entity.setCreatedAt(Instant.now().toString());
        entity.setUpdatedAt(Instant.now().toString());
        saved = productRepository.save(entity);
    }

    @Test
    void findByItemId_existingItem_returnsEntity() {
        final Optional<ProductEntity> result = productRepository.findByItemId("MLI-001");

        assertThat(result).isPresent();
        assertThat(result.get().getTitle()).isEqualTo("Test Product");
        assertThat(result.get().getSellerId()).isEqualTo("SELLER-01");
    }

    @Test
    void findByItemId_unknownItem_returnsEmpty() {
        final Optional<ProductEntity> result = productRepository.findByItemId("MLI-UNKNOWN");

        assertThat(result).isEmpty();
    }

    @Test
    void existsByItemIdAndSellerId_matchingPair_returnsTrue() {
        final boolean exists = productRepository.existsByItemIdAndSellerId("MLI-001", "SELLER-01");

        assertThat(exists).isTrue();
    }

    @Test
    void existsByItemIdAndSellerId_wrongSeller_returnsFalse() {
        final boolean exists = productRepository.existsByItemIdAndSellerId("MLI-001", "SELLER-99");

        assertThat(exists).isFalse();
    }

    @Test
    void findAllBySellerId_returnsProjectionPage() {
        final Page<SellerItemProjection> page =
                productRepository.findAllBySellerId("SELLER-01", PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getItemId()).isEqualTo("MLI-001");
        assertThat(page.getContent().get(0).getTitle()).isEqualTo("Test Product");
    }

    @Test
    void findAllBySellerId_unknownSeller_returnsEmptyPage() {
        final Page<SellerItemProjection> page =
                productRepository.findAllBySellerId("SELLER-99", PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isZero();
    }

    @Test
    void softDeleteByItemId_setsStatusToDeletedAndBypassesRestriction() {
        final String deletedAt = Instant.now().toString();
        final int updated = productRepository.softDeleteByItemId("MLI-001", deletedAt);

        assertThat(updated).isEqualTo(1);

        // @SQLRestriction filters DELETED, so findByItemId returns empty
        final Optional<ProductEntity> after = productRepository.findByItemId("MLI-001");
        assertThat(after).isEmpty();
    }

    @Test
    void sqlRestriction_deletedItem_notReturnedByFindByItemId() {
        // Soft-delete then verify the restriction filters it out
        productRepository.softDeleteByItemId("MLI-001", Instant.now().toString());

        assertThat(productRepository.findByItemId("MLI-001")).isEmpty();
        assertThat(productRepository.findAllBySellerId("SELLER-01", PageRequest.of(0, 10))
                .getTotalElements()).isZero();
    }
}
