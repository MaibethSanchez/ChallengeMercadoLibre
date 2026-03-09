package com.mercadolibre.bff.domain.product.service;

import com.mercadolibre.bff.domain.product.dto.CreateItemRequest;
import com.mercadolibre.bff.domain.product.dto.ProductDto;
import com.mercadolibre.bff.domain.product.dto.StockUpdateResponse;
import com.mercadolibre.bff.domain.product.dto.UpdateItemRequest;
import com.mercadolibre.bff.domain.product.repository.SellerItemProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.mercadolibre.bff.domain.product.entity.ProductAttributeEntity;
import com.mercadolibre.bff.domain.product.entity.ProductEntity;
import com.mercadolibre.bff.domain.product.entity.ProductImageEntity;
import com.mercadolibre.bff.domain.product.mapper.ProductMapper;
import com.mercadolibre.bff.domain.product.repository.ProductAttributeRepository;
import com.mercadolibre.bff.domain.product.repository.ProductImageRepository;
import com.mercadolibre.bff.domain.product.repository.ProductRepository;
import com.mercadolibre.bff.shared.exception.ItemAlreadyDeletedException;
import com.mercadolibre.bff.shared.exception.ItemNotFoundException;
import com.mercadolibre.bff.shared.exception.UnauthorizedSellerException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ProductService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_PAUSED = "PAUSED";
    private static final String STATUS_DELETED = "DELETED";

    private final ProductRepository productRepository;
    private final ProductAttributeRepository attributeRepository;
    private final ProductImageRepository imageRepository;
    private final ProductMapper productMapper;
    private final ItemIdGenerator itemIdGenerator;

    public ProductService(final ProductRepository productRepository,
                          final ProductAttributeRepository attributeRepository,
                          final ProductImageRepository imageRepository,
                          final ProductMapper productMapper,
                          final ItemIdGenerator itemIdGenerator) {
        this.productRepository = productRepository;
        this.attributeRepository = attributeRepository;
        this.imageRepository = imageRepository;
        this.productMapper = productMapper;
        this.itemIdGenerator = itemIdGenerator;
    }

    @Transactional(value = "productTransactionManager", readOnly = true)
    public ProductDto findById(final String itemId) {
        return productRepository.findByItemId(itemId)
                .map(productMapper::toDto)
                .orElseThrow(() -> new ItemNotFoundException(itemId));
    }

    public Page<SellerItemProjection> listBySeller(final String sellerId, final Pageable pageable) {
        return productRepository.findAllBySellerId(sellerId, pageable);
    }

    @Transactional("productTransactionManager")
    public ProductDto create(final CreateItemRequest request, final String sellerId) {
        final String itemId = itemIdGenerator.generate();
        final ProductEntity entity = productMapper.toEntity(request, sellerId, itemId);
        entity.setCreatedAt(Instant.now().toString());
        entity.setUpdatedAt(Instant.now().toString());
        entity.setStatus(STATUS_ACTIVE);

        final List<ProductAttributeEntity> attrs = buildAttributes(request, itemId);
        final List<ProductImageEntity> images = buildImages(request, itemId);
        entity.setAttributes(attrs);
        entity.setImages(images);

        return productMapper.toDto(productRepository.save(entity));
    }

    @Transactional("productTransactionManager")
    public ProductDto update(final String itemId, final UpdateItemRequest request, final String sellerId) {
        final ProductEntity entity = findEntityOrThrow(itemId);
        verifyOwnership(entity, sellerId);

        entity.setTitle(request.title());
        entity.setCategory(request.category());
        entity.setCondition(request.condition());
        entity.setStock(request.stock());
        entity.setUpdatedAt(Instant.now().toString());

        // Delete old children via direct JPQL before Hibernate initializes the lazy collections.
        // Unidirectional @OneToMany + @JoinColumn would otherwise emit UPDATE item_id=null
        // before DELETE, violating the NOT NULL constraint on product_attributes/product_images.
        attributeRepository.deleteAllByItemId(itemId);
        imageRepository.deleteAllByItemId(itemId);

        // Lazy collections now initialize empty (clearAutomatically flushed L1 cache).
        entity.getAttributes().addAll(buildAttributesFromUpdate(request, itemId));
        entity.getImages().addAll(buildImagesFromUpdate(request, itemId));

        return productMapper.toDto(productRepository.save(entity));
    }

    @Transactional("productTransactionManager")
    public StockUpdateResponse updateStock(final String itemId, final int newStock, final String sellerId) {
        final ProductEntity entity = findEntityOrThrow(itemId);
        verifyOwnership(entity, sellerId);

        entity.setStock(newStock);
        if (newStock == 0) {
            entity.setStatus(STATUS_PAUSED);
        } else if (STATUS_PAUSED.equals(entity.getStatus())) {
            entity.setStatus(STATUS_ACTIVE);
        }
        entity.setUpdatedAt(Instant.now().toString());
        final ProductEntity saved = productRepository.save(entity);
        return new StockUpdateResponse(saved.getItemId(), saved.getStock(), saved.getStatus());
    }

    @Transactional("productTransactionManager")
    public void softDelete(final String itemId, final String sellerId) {
        final ProductEntity entity = findEntityOrThrow(itemId);
        verifyOwnership(entity, sellerId);
        if (STATUS_DELETED.equals(entity.getStatus())) {
            throw new ItemAlreadyDeletedException(itemId);
        }
        productRepository.softDeleteByItemId(itemId, Instant.now().toString());
    }

    private ProductEntity findEntityOrThrow(final String itemId) {
        return productRepository.findByItemId(itemId)
                .orElseThrow(() -> new ItemNotFoundException(itemId));
    }

    private void verifyOwnership(final ProductEntity entity, final String sellerId) {
        if (!entity.getSellerId().equals(sellerId)) {
            throw new UnauthorizedSellerException(entity.getItemId(), sellerId);
        }
    }

    private List<ProductAttributeEntity> buildAttributes(final CreateItemRequest request, final String itemId) {
        if (request.attributes() == null) return List.of();
        return request.attributes().stream()
                .map(a -> productMapper.toAttributeEntity(a, itemId))
                .toList();
    }

    private List<ProductImageEntity> buildImages(final CreateItemRequest request, final String itemId) {
        if (request.images() == null) return List.of();
        return request.images().stream()
                .map(img -> {
                    final ProductImageEntity e = productMapper.toImageEntity(img, itemId);
                    e.setImageId("IMG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
                    return e;
                }).toList();
    }

    private List<ProductAttributeEntity> buildAttributesFromUpdate(final UpdateItemRequest req, final String itemId) {
        if (req.attributes() == null) return List.of();
        return req.attributes().stream()
                .map(a -> {
                    final ProductAttributeEntity e = new ProductAttributeEntity();
                    e.setItemId(itemId);
                    e.setName(a.name());
                    e.setValue(a.value());
                    return e;
                }).toList();
    }

    private List<ProductImageEntity> buildImagesFromUpdate(final UpdateItemRequest req, final String itemId) {
        if (req.images() == null) return List.of();
        return req.images().stream()
                .map(img -> {
                    final ProductImageEntity e = new ProductImageEntity();
                    e.setItemId(itemId);
                    e.setImageId("IMG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
                    e.setUrl(img.url());
                    e.setPrimary(img.isPrimary());
                    return e;
                }).toList();
    }
}
