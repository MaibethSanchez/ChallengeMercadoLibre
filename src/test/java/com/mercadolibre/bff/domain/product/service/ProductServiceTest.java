package com.mercadolibre.bff.domain.product.service;

import com.mercadolibre.bff.domain.product.dto.ProductDto;
import com.mercadolibre.bff.domain.product.dto.StockUpdateResponse;
import com.mercadolibre.bff.domain.product.entity.ProductEntity;
import com.mercadolibre.bff.domain.product.mapper.ProductMapper;
import com.mercadolibre.bff.domain.product.repository.ProductAttributeRepository;
import com.mercadolibre.bff.domain.product.repository.ProductImageRepository;
import com.mercadolibre.bff.domain.product.repository.ProductRepository;
import com.mercadolibre.bff.shared.exception.ItemAlreadyDeletedException;
import com.mercadolibre.bff.shared.exception.ItemNotFoundException;
import com.mercadolibre.bff.shared.exception.UnauthorizedSellerException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.mercadolibre.bff.domain.product.dto.AttributeRequest;
import com.mercadolibre.bff.domain.product.dto.ImageRequest;
import com.mercadolibre.bff.domain.product.dto.UpdateItemRequest;
import com.mercadolibre.bff.domain.product.repository.SellerItemProjection;
import com.mercadolibre.bff.domain.pricing.dto.PricingRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductAttributeRepository attributeRepository;
    @Mock
    private ProductImageRepository imageRepository;
    @Mock
    private ProductMapper productMapper;
    @Mock
    private ItemIdGenerator itemIdGenerator;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(
                productRepository, attributeRepository, imageRepository, productMapper, itemIdGenerator);
    }

    private ProductEntity buildEntity(final String itemId, final String sellerId, final String status, final int stock) {
        final ProductEntity e = new ProductEntity();
        e.setItemId(itemId);
        e.setSellerId(sellerId);
        e.setTitle("Test Title");
        e.setCategory("Electronics");
        e.setCondition("NEW");
        e.setStatus(status);
        e.setStock(stock);
        e.setCreatedAt("2024-01-01T00:00:00Z");
        e.setUpdatedAt("2024-01-01T00:00:00Z");
        e.setAttributes(List.of());
        e.setImages(List.of());
        return e;
    }

    private ProductDto buildDto(final String itemId, final String sellerId, final String status, final int stock) {
        return new ProductDto(itemId, sellerId, "Test Title", "Electronics", "NEW",
                status, stock, "2024-01-01T00:00:00Z", "2024-01-01T00:00:00Z", List.of(), List.of());
    }

    // --- findById ---

    @Test
    void findById_existingItem_returnsDto() {
        final ProductEntity entity = buildEntity("MLI-001", "seller-1", "ACTIVE", 10);
        when(productRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));
        when(productMapper.toDto(entity)).thenReturn(buildDto("MLI-001", "seller-1", "ACTIVE", 10));

        final ProductDto result = productService.findById("MLI-001");

        assertThat(result.itemId()).isEqualTo("MLI-001");
        assertThat(result.status()).isEqualTo("ACTIVE");
    }

    @Test
    void findById_missingItem_throwsItemNotFoundException() {
        when(productRepository.findByItemId("MISSING")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById("MISSING"))
                .isInstanceOf(ItemNotFoundException.class)
                .hasMessageContaining("MISSING");
    }

    // --- updateStock ---

    @Test
    void updateStock_toZero_setsStatusPaused() {
        final ProductEntity entity = buildEntity("MLI-001", "seller-1", "ACTIVE", 5);
        when(productRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        final StockUpdateResponse result = productService.updateStock("MLI-001", 0, "seller-1");

        assertThat(result.stock()).isEqualTo(0);
        assertThat(result.status()).isEqualTo("PAUSED");
    }

    @Test
    void updateStock_fromPausedToPositive_setsStatusActive() {
        final ProductEntity entity = buildEntity("MLI-001", "seller-1", "PAUSED", 0);
        when(productRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        final StockUpdateResponse result = productService.updateStock("MLI-001", 5, "seller-1");

        assertThat(result.stock()).isEqualTo(5);
        assertThat(result.status()).isEqualTo("ACTIVE");
    }

    @Test
    void updateStock_wrongOwner_throwsUnauthorizedSellerException() {
        final ProductEntity entity = buildEntity("MLI-001", "seller-1", "ACTIVE", 5);
        when(productRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> productService.updateStock("MLI-001", 3, "seller-999"))
                .isInstanceOf(UnauthorizedSellerException.class);
    }

    // --- softDelete ---

    @Test
    void softDelete_validOwner_callsRepository() {
        final ProductEntity entity = buildEntity("MLI-001", "seller-1", "ACTIVE", 5);
        when(productRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));
        when(productRepository.softDeleteByItemId(anyString(), anyString())).thenReturn(1);

        productService.softDelete("MLI-001", "seller-1");

        verify(productRepository).softDeleteByItemId(anyString(), anyString());
    }

    @Test
    void softDelete_alreadyDeleted_throwsItemAlreadyDeletedException() {
        final ProductEntity entity = buildEntity("MLI-001", "seller-1", "DELETED", 0);
        when(productRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> productService.softDelete("MLI-001", "seller-1"))
                .isInstanceOf(ItemAlreadyDeletedException.class);
    }

    @Test
    void softDelete_wrongOwner_throwsUnauthorizedSellerException() {
        final ProductEntity entity = buildEntity("MLI-001", "seller-1", "ACTIVE", 5);
        when(productRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> productService.softDelete("MLI-001", "intruder"))
                .isInstanceOf(UnauthorizedSellerException.class);
    }

    // --- listBySeller ---

    @Test
    void listBySeller_delegatesToRepository() {
        final SellerItemProjection projection = mock(SellerItemProjection.class);
        final Page<SellerItemProjection> page = new PageImpl<>(List.of(projection));
        final PageRequest pageable = PageRequest.of(0, 10);
        when(productRepository.findAllBySellerId("seller-1", pageable)).thenReturn(page);

        final Page<SellerItemProjection> result = productService.listBySeller("seller-1", pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(productRepository).findAllBySellerId("seller-1", pageable);
    }

    // --- update ---

    @Test
    void update_validOwner_updatesFieldsAndReturnsDto() {
        final ProductEntity entity = buildEntity("MLI-001", "seller-1", "ACTIVE", 5);
        entity.setAttributes(new java.util.ArrayList<>());
        entity.setImages(new java.util.ArrayList<>());
        when(productRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(productMapper.toDto(any())).thenAnswer(inv -> {
            final ProductEntity e = inv.getArgument(0);
            return buildDto(e.getItemId(), e.getSellerId(), e.getStatus(), e.getStock());
        });

        final PricingRequest pricing = new PricingRequest(1000.0, 800.0, "CLP", null);
        final UpdateItemRequest request = new UpdateItemRequest(
                "Updated Title Long", "Electronics", "USED", 3,
                List.of(new AttributeRequest("Color", "Red")),
                List.of(new ImageRequest("https://img.example.com/a.jpg", true)),
                pricing);

        final ProductDto result = productService.update("MLI-001", request, "seller-1");

        assertThat(result.itemId()).isEqualTo("MLI-001");
        assertThat(entity.getTitle()).isEqualTo("Updated Title Long");
        assertThat(entity.getStock()).isEqualTo(3);
        verify(attributeRepository).deleteAllByItemId(eq("MLI-001"));
        verify(imageRepository).deleteAllByItemId(eq("MLI-001"));
    }

    @Test
    void update_itemNotFound_throwsItemNotFoundException() {
        when(productRepository.findByItemId("MISSING")).thenReturn(Optional.empty());
        final PricingRequest pricing = new PricingRequest(1000.0, 800.0, "CLP", null);
        final UpdateItemRequest request = new UpdateItemRequest(
                "Updated Title Long", "Electronics", "NEW", 1, null, null, pricing);

        assertThatThrownBy(() -> productService.update("MISSING", request, "seller-1"))
                .isInstanceOf(ItemNotFoundException.class);
    }

    @Test
    void update_wrongOwner_throwsUnauthorizedSellerException() {
        final ProductEntity entity = buildEntity("MLI-001", "seller-1", "ACTIVE", 5);
        when(productRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));
        final PricingRequest pricing = new PricingRequest(1000.0, 800.0, "CLP", null);
        final UpdateItemRequest request = new UpdateItemRequest(
                "Updated Title Long", "Electronics", "NEW", 1, null, null, pricing);

        assertThatThrownBy(() -> productService.update("MLI-001", request, "intruder"))
                .isInstanceOf(UnauthorizedSellerException.class);
    }

    // --- updateStock active-stays-active ---

    @Test
    void updateStock_positiveStockOnActiveItem_statusUnchanged() {
        final ProductEntity entity = buildEntity("MLI-001", "seller-1", "ACTIVE", 5);
        when(productRepository.findByItemId("MLI-001")).thenReturn(Optional.of(entity));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        final StockUpdateResponse result = productService.updateStock("MLI-001", 10, "seller-1");

        assertThat(result.stock()).isEqualTo(10);
        assertThat(result.status()).isEqualTo("ACTIVE");
    }

    // --- ID generation format ---

    @Test
    void create_generatesItemIdWithMliPrefix() {
        when(itemIdGenerator.generate()).thenReturn("MLI-123456789");
        when(productMapper.toEntity(any(), anyString(), anyString()))
                .thenAnswer(inv -> buildEntity(inv.getArgument(2), inv.getArgument(1), "ACTIVE", 0));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(productMapper.toDto(any())).thenAnswer(inv -> {
            final ProductEntity e = inv.getArgument(0);
            return buildDto(e.getItemId(), e.getSellerId(), e.getStatus(), e.getStock());
        });

        final com.mercadolibre.bff.domain.pricing.dto.PricingRequest pricingRequest =
                new com.mercadolibre.bff.domain.pricing.dto.PricingRequest(1000.0, 800.0, "CLP", null);
        final com.mercadolibre.bff.domain.product.dto.CreateItemRequest request =
                new com.mercadolibre.bff.domain.product.dto.CreateItemRequest(
                        "Title at least 10 chars", "Electronics", "NEW", 5, null, null, pricingRequest);

        final ProductDto result = productService.create(request, "seller-1");

        assertThat(result.itemId()).startsWith("MLI-");
    }

    @Test
    void create_withAttributesAndImages_buildsCollections() {
        when(itemIdGenerator.generate()).thenReturn("MLI-999");
        when(productMapper.toEntity(any(), anyString(), anyString()))
                .thenAnswer(inv -> buildEntity(inv.getArgument(2), inv.getArgument(1), "ACTIVE", 5));
        final com.mercadolibre.bff.domain.product.entity.ProductAttributeEntity attrEntity =
                new com.mercadolibre.bff.domain.product.entity.ProductAttributeEntity();
        attrEntity.setName("Color");
        attrEntity.setValue("Blue");
        when(productMapper.toAttributeEntity(any(), anyString())).thenReturn(attrEntity);
        final com.mercadolibre.bff.domain.product.entity.ProductImageEntity imgEntity =
                new com.mercadolibre.bff.domain.product.entity.ProductImageEntity();
        imgEntity.setUrl("https://img.example.com/a.jpg");
        when(productMapper.toImageEntity(any(), anyString())).thenReturn(imgEntity);
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(productMapper.toDto(any())).thenAnswer(inv -> {
            final ProductEntity e = inv.getArgument(0);
            return buildDto(e.getItemId(), e.getSellerId(), e.getStatus(), e.getStock());
        });

        final PricingRequest pricing = new PricingRequest(1000.0, 800.0, "CLP", null);
        final com.mercadolibre.bff.domain.product.dto.CreateItemRequest request =
                new com.mercadolibre.bff.domain.product.dto.CreateItemRequest(
                        "Title at least 10 chars", "Electronics", "NEW", 5,
                        List.of(new AttributeRequest("Color", "Blue")),
                        List.of(new ImageRequest("https://img.example.com/a.jpg", true)),
                        pricing);

        final ProductDto result = productService.create(request, "seller-2");

        verify(productMapper).toAttributeEntity(any(), anyString());
        verify(productMapper).toImageEntity(any(), anyString());
        assertThat(result).isNotNull();
    }
}
