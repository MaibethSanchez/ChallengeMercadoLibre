package com.mercadolibre.bff.domain.product.repository;

import com.mercadolibre.bff.domain.product.entity.ProductEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<ProductEntity, Long> {

    // Explicit JPQL prevents Hibernate 6 from auto-joining the LAZY @OneToMany
    // collections (@JoinColumn on non-PK item_id), which would return N rows and
    // cause NonUniqueResultException. The @Transactional session in ProductService
    // keeps the session open so lazy loading still works when the mapper accesses
    // .getAttributes() and .getImages().
    @Query("SELECT p FROM ProductEntity p WHERE p.itemId = :itemId")
    Optional<ProductEntity> findByItemId(@Param("itemId") String itemId);

    boolean existsByItemIdAndSellerId(String itemId, String sellerId);

    // Native query bypasses @SQLRestriction so deleted items remain visible for ownership checks.
    // Used by OwnershipService to distinguish "not your item" (403) from "deleted item" (404).
    // Returns count as int; SQLite does not map COUNT(*) > 0 to boolean directly.
    @Query(value = "SELECT COUNT(*) FROM products WHERE item_id = :itemId AND seller_id = :sellerId",
           nativeQuery = true)
    int countByItemIdAndSellerIdIgnoreStatus(@Param("itemId") String itemId,
                                             @Param("sellerId") String sellerId);

    // Projection query: returns only the fields needed for the seller's list view.
    @Query("SELECT p.itemId AS itemId, p.title AS title, p.status AS status, " +
           "p.category AS category, p.condition AS condition, p.stock AS stock, " +
           "p.createdAt AS createdAt, p.updatedAt AS updatedAt " +
           "FROM ProductEntity p WHERE p.sellerId = :sellerId")
    Page<SellerItemProjection> findAllBySellerId(@Param("sellerId") String sellerId, Pageable pageable);

    // Soft-delete: bypasses @SQLRestriction by using @Modifying @Query directly.
    @Modifying
    @Transactional
    @Query("UPDATE ProductEntity p SET p.status = 'DELETED', p.deletedAt = :deletedAt WHERE p.itemId = :itemId")
    int softDeleteByItemId(@Param("itemId") String itemId, @Param("deletedAt") String deletedAt);
}
