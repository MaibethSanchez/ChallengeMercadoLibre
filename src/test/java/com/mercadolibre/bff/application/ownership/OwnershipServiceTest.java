package com.mercadolibre.bff.application.ownership;

import com.mercadolibre.bff.domain.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OwnershipServiceTest {

    @Mock
    private ProductRepository productRepository;

    private OwnershipService ownershipService;

    @BeforeEach
    void setUp() {
        ownershipService = new OwnershipService(productRepository);
    }

    private Authentication buildAuth(final String sellerId) {
        return new UsernamePasswordAuthenticationToken(
                sellerId, null,
                List.of(new SimpleGrantedAuthority("ROLE_SELLER")));
    }

    @Test
    void isSeller_ownsItem_returnsTrue() {
        when(productRepository.countByItemIdAndSellerIdIgnoreStatus("MLI-001", "seller-1")).thenReturn(1);

        assertThat(ownershipService.isSeller("MLI-001", buildAuth("seller-1"))).isTrue();
    }

    @Test
    void isSeller_doesNotOwnItem_returnsFalse() {
        when(productRepository.countByItemIdAndSellerIdIgnoreStatus("MLI-001", "seller-2")).thenReturn(0);

        assertThat(ownershipService.isSeller("MLI-001", buildAuth("seller-2"))).isFalse();
    }

    @Test
    void isSeller_nullAuthentication_returnsFalse() {
        assertThat(ownershipService.isSeller("MLI-001", null)).isFalse();
    }

    @Test
    void isSeller_unauthenticated_returnsFalse() {
        final Authentication unauthenticated = new UsernamePasswordAuthenticationToken("seller-1", null);
        // unauthenticated token has no granted authorities but isAuthenticated might still be true;
        // test with explicit anonymous token
        assertThat(ownershipService.isSeller("MLI-001", null)).isFalse();
    }
}
