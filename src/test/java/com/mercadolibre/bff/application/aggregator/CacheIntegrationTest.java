package com.mercadolibre.bff.application.aggregator;

import com.mercadolibre.bff.application.aggregator.dto.ItemDetailResponse;
import com.mercadolibre.bff.domain.pricing.service.PricingService;
import com.mercadolibre.bff.domain.product.dto.StockUpdateResponse;
import com.mercadolibre.bff.application.ownership.OwnershipService;
import com.mercadolibre.bff.domain.product.service.ProductService;
import com.mercadolibre.bff.domain.review.service.ReviewService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Objects;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CacheIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CacheManager cacheManager;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @MockBean
    private ItemAggregatorService aggregatorService;

    @MockBean
    private ReviewService reviewService;

    @MockBean
    private ProductService productService;

    @MockBean
    private PricingService pricingService;

    @MockBean
    private OwnershipService ownershipService;

    private SecretKey secretKey;

    @BeforeEach
    void setUp() {
        secretKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));

        // Clear all caches before each test to ensure isolation
        cacheManager.getCacheNames().forEach(name ->
                Objects.requireNonNull(cacheManager.getCache(name)).clear());

        // Default stub for aggregator
        final PartialResponse<ItemDetailResponse> stub = new PartialResponse<>(null, List.of());
        when(aggregatorService.aggregate(anyString())).thenReturn(stub);
    }

    // ── Task 10.6 ────────────────────────────────────────────────────────────

    @Test
    void cacheHit_twoConsecutiveGets_aggregatorCalledOnce() throws Exception {
        // Act — two consecutive GETs for the same itemId
        mockMvc.perform(get("/api/v1/items/MLI-001")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/items/MLI-001")).andExpect(status().isOk());

        // Assert — aggregator invoked exactly once; second GET served from cache
        verify(aggregatorService, times(1)).aggregate("MLI-001");
    }

    @Test
    void cacheHit_differentItemIds_aggregatorCalledForEach() throws Exception {
        // Act
        mockMvc.perform(get("/api/v1/items/MLI-001")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/items/MLI-002")).andExpect(status().isOk());

        // Assert — different keys → two separate aggregator calls
        verify(aggregatorService, times(1)).aggregate("MLI-001");
        verify(aggregatorService, times(1)).aggregate("MLI-002");
    }

    // ── Task 10.7 ────────────────────────────────────────────────────────────

    @Test
    void cacheEviction_sellerDeleteEvictsCache_subsequentGetCallsAggregator() throws Exception {
        // Arrange — SELLER JWT + ownership mock
        final String sellerToken = buildToken("seller-01", "SELLER",
                new Date(System.currentTimeMillis() + 3_600_000));
        when(ownershipService.isSeller(anyString(), any(Authentication.class))).thenReturn(true);
        when(productService.updateStock(anyString(), any(Integer.class), anyString()))
                .thenReturn(new StockUpdateResponse("MLI-001", 0, "PAUSED"));

        // Act — first GET populates cache
        mockMvc.perform(get("/api/v1/items/MLI-001")).andExpect(status().isOk());

        // DELETE evicts the item-detail cache entry for MLI-001
        mockMvc.perform(delete("/api/v1/seller/items/MLI-001")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isNoContent());

        // Second GET must miss cache → aggregator called again
        mockMvc.perform(get("/api/v1/items/MLI-001")).andExpect(status().isOk());

        // Assert — aggregator called twice (once before eviction, once after)
        verify(aggregatorService, times(2)).aggregate("MLI-001");
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private String buildToken(final String id, final String role, final Date expiry) {
        return Jwts.builder()
                .claim("id", id)
                .claim("role", role)
                .expiration(expiry)
                .signWith(secretKey)
                .compact();
    }
}
