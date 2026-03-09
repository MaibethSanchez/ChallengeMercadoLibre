package com.mercadolibre.bff.application.ownership;

import com.mercadolibre.bff.domain.product.repository.ProductRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

/**
 * Application-layer service used in @PreAuthorize expressions on SellerItemController.
 * Lives in application/ because it bridges the security context (Spring Security)
 * with the domain repository — a cross-cutting concern that does not belong in domain/.
 *
 * Spring Security calls this as a bean expression: @ownershipService.isSeller(#itemId, authentication)
 */
@Service("ownershipService")
public class OwnershipService {

    private final ProductRepository productRepository;

    public OwnershipService(final ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public boolean isSeller(final String itemId, final Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        final String sellerId = (String) authentication.getPrincipal();
        return productRepository.countByItemIdAndSellerIdIgnoreStatus(itemId, sellerId) > 0;
    }
}
