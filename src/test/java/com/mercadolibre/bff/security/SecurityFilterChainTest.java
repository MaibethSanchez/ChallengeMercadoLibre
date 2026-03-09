package com.mercadolibre.bff.security;

import com.mercadolibre.bff.application.aggregator.ItemAggregatorService;
import com.mercadolibre.bff.application.aggregator.PartialResponse;
import com.mercadolibre.bff.application.aggregator.dto.ItemDetailResponse;
import com.mercadolibre.bff.application.ownership.OwnershipService;
import com.mercadolibre.bff.domain.product.service.ProductService;
import com.mercadolibre.bff.domain.pricing.service.PricingService;
import com.mercadolibre.bff.domain.review.dto.ReviewResponse;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityFilterChainTest {

    @Autowired
    private MockMvc mockMvc;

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

        // Stub aggregator for the public GET endpoint
        final PartialResponse<ItemDetailResponse> stubResponse =
                new PartialResponse<>(null, List.of());
        when(aggregatorService.aggregate(anyString())).thenReturn(stubResponse);
    }

    // ── Anonymous GET /api/v1/items/** → 200 ─────────────────────────────────

    @Test
    void anonymousGet_publicItemEndpoint_returns200() throws Exception {
        mockMvc.perform(get("/api/v1/items/MLI-001"))
                .andExpect(status().isOk());
    }

    // ── No token on seller endpoint → 401 ────────────────────────────────────

    @Test
    void noToken_sellerEndpoint_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/seller/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // ── BUYER JWT on seller endpoint → 403 ───────────────────────────────────

    @Test
    void buyerJwt_sellerEndpoint_returns403() throws Exception {
        final String token = buildToken("user-42", "BUYER",
                new Date(System.currentTimeMillis() + 3_600_000));

        mockMvc.perform(post("/api/v1/seller/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    // ── Expired JWT → 401 with "expired" in message ──────────────────────────

    @Test
    void expiredJwt_returns401WithExpiredMessage() throws Exception {
        final String expiredToken = buildToken("user-01", "BUYER",
                new Date(System.currentTimeMillis() - 1_000)); // past

        mockMvc.perform(get("/api/v1/items/MLI-001")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", containsString("expired")));
    }

    // ── Valid BUYER JWT on POST /items/*/reviews → reaches controller (201) ──

    @Test
    void validBuyerJwt_submitReview_reachesController() throws Exception {
        final String token = buildToken("buyer-99", "BUYER",
                new Date(System.currentTimeMillis() + 3_600_000));

        final ReviewResponse stubReview = new ReviewResponse(
                "RVW-001", "MLI-001", 4, "Good", "buyer-99", "2024-01-01T00:00:00Z");
        when(reviewService.create(any(), anyString(), anyString(), anyString()))
                .thenReturn(stubReview);

        mockMvc.perform(post("/api/v1/items/MLI-001/reviews")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4,\"comment\":\"Good\"}"))
                .andExpect(status().isCreated());
    }

    // ── SELLER JWT on POST /items/*/reviews → 403 ────────────────────────────

    @Test
    void sellerJwt_submitReview_returns403() throws Exception {
        final String token = buildToken("seller-01", "SELLER",
                new Date(System.currentTimeMillis() + 3_600_000));

        when(reviewService.create(any(), anyString(), anyString(), anyString()))
                .thenThrow(new com.mercadolibre.bff.shared.exception.ReviewForbiddenException("seller-01"));

        mockMvc.perform(post("/api/v1/items/MLI-001/reviews")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4,\"comment\":\"Good\"}"))
                .andExpect(status().isForbidden());
    }

    // ── Swagger UI is publicly accessible ────────────────────────────────────

    @Test
    void swaggerUi_noToken_accessible() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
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
