package com.mercadolibre.bff.e2e;

import com.mercadolibre.bff.domain.shipping.service.ShippingService;
import com.mercadolibre.bff.shared.exception.ItemNotFoundException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end acceptance tests exercising the full application stack against
 * named shared in-memory SQLite databases (see application-test.yml).
 *
 * Each test cleans all tables in @BeforeEach to guarantee isolation.
 * No test touches production ./data/*.db files.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class E2EAcceptanceTest {

    // ── Infrastructure ────────────────────────────────────────────────────────

    @Autowired
    private MockMvc mockMvc;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @SpyBean
    private ShippingService shippingService;

    // ── Per-domain JDBC access for seeding ────────────────────────────────────

    @Autowired
    @Qualifier("productDataSource")
    private DataSource productDataSource;

    @Autowired
    @Qualifier("pricingDataSource")
    private DataSource pricingDataSource;

    @Autowired
    @Qualifier("sellerDataSource")
    private DataSource sellerDataSource;

    @Autowired
    @Qualifier("shippingDataSource")
    private DataSource shippingDataSource;

    @Autowired
    @Qualifier("reviewDataSource")
    private DataSource reviewDataSource;

    private JdbcTemplate products;
    private JdbcTemplate pricing;
    private JdbcTemplate sellers;
    private JdbcTemplate shipping;
    private JdbcTemplate reviews;
    private SecretKey secretKey;

    @BeforeEach
    void setUp() {
        products  = new JdbcTemplate(productDataSource);
        pricing   = new JdbcTemplate(pricingDataSource);
        sellers   = new JdbcTemplate(sellerDataSource);
        shipping  = new JdbcTemplate(shippingDataSource);
        reviews   = new JdbcTemplate(reviewDataSource);

        secretKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));

        // Wipe all data — order matters (child rows first)
        products.execute("DELETE FROM product_images");
        products.execute("DELETE FROM product_attributes");
        products.execute("DELETE FROM products");
        pricing.execute("DELETE FROM installments");
        pricing.execute("DELETE FROM pricing");
        sellers.execute("DELETE FROM sellers");
        shipping.execute("DELETE FROM shipping_methods");
        shipping.execute("DELETE FROM shipping_options");
        reviews.execute("DELETE FROM reviews");

        // Reset any spy stubs set by individual tests
        reset(shippingService);
    }

    // ── AC-01: Full aggregated response ───────────────────────────────────────

    @Test
    void ac01_buyerGetFullItem_allFieldsPopulated_noWarnings() throws Exception {
        seedFullItem("MLI-001", "SELLER-01");

        mockMvc.perform(get("/api/v1/items/MLI-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemId").value("MLI-001"))
                .andExpect(jsonPath("$.data.title").value("Test TV"))
                .andExpect(jsonPath("$.data.pricing", notNullValue()))
                .andExpect(jsonPath("$.data.seller", notNullValue()))
                .andExpect(jsonPath("$.data.shipping", notNullValue()))
                .andExpect(jsonPath("$.warnings", empty()));
    }

    // ── AC-02: Partial response — shipping unavailable ────────────────────────

    @Test
    void ac02_shippingUnavailable_shippingNullWithWarning() throws Exception {
        seedProductAndPricing("MLI-001", "SELLER-01");
        seedSeller("SELLER-01");
        // Spy throws immediately (no retry delays) to simulate shipping service failure
        doThrow(new ItemNotFoundException("MLI-001"))
                .when(shippingService).findByItemId(anyString());

        mockMvc.perform(get("/api/v1/items/MLI-001"))
                .andExpect(status().isOk())
                // shipping field is null in the JSON response
                .andExpect(jsonPath("$.data.shipping", nullValue()))
                // at least one warning about shipping being unavailable
                .andExpect(jsonPath("$.warnings", not(empty())));
    }

    // ── AC-03: Seller creates listing ─────────────────────────────────────────

    @Test
    void ac03_sellerCreatesItem_returns201WithLocationAndMliId() throws Exception {
        final String token = buildToken("SELLER-01", "SELLER", future());

        final String body = """
                {
                  "title": "Brand New Laptop",
                  "category": "Electronics",
                  "condition": "NEW",
                  "stock": 5,
                  "attributes": [],
                  "images": [],
                  "pricing": {
                    "originalPrice": 1500.00,
                    "salePrice": 1200.00,
                    "currency": "CLP",
                    "installments": { "quantity": 12, "hasInterest": false }
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/seller/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/seller/items/MLI-")))
                .andExpect(jsonPath("$.itemId", startsWith("MLI-")));
    }

    // ── AC-04: Seller B cannot update Seller A's item ─────────────────────────

    @Test
    void ac04_sellerBCannotUpdateSellerAItem_returns403() throws Exception {
        seedProductAndPricing("MLI-001", "SELLER-01");
        final String sellerBToken = buildToken("SELLER-02", "SELLER", future());

        final String body = """
                {
                  "title": "Updated Title That Is Long Enough",
                  "category": "Electronics",
                  "condition": "NEW",
                  "stock": 3,
                  "attributes": [],
                  "images": [],
                  "pricing": {
                    "originalPrice": 1000.00,
                    "salePrice": 900.00,
                    "currency": "CLP",
                    "installments": { "quantity": 6, "hasInterest": false }
                  }
                }
                """;

        mockMvc.perform(put("/api/v1/seller/items/MLI-001")
                        .header("Authorization", "Bearer " + sellerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    // ── AC-05: Soft-delete — status=DELETED, row preserved, GET returns 404 ───

    @Test
    void ac05_deleteItem_statusDeletedRowPreservedGetReturns404() throws Exception {
        seedProductAndPricing("MLI-001", "SELLER-01");
        final String token = buildToken("SELLER-01", "SELLER", future());

        // DELETE request
        mockMvc.perform(delete("/api/v1/seller/items/MLI-001")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Verify row still exists in DB with status=DELETED
        final String status = products.queryForObject(
                "SELECT status FROM products WHERE item_id = 'MLI-001'", String.class);
        org.assertj.core.api.Assertions.assertThat(status).isEqualTo("DELETED");

        // GET must return 404 (@SQLRestriction filters DELETED rows → ItemNotFoundException)
        mockMvc.perform(get("/api/v1/items/MLI-001"))
                .andExpect(status().isNotFound());
    }

    // ── AC-06: Stock=0 → status=PAUSED ───────────────────────────────────────

    @Test
    void ac06_stockZero_statusBecomePaused() throws Exception {
        seedProductAndPricing("MLI-001", "SELLER-01");
        final String token = buildToken("SELLER-01", "SELLER", future());

        mockMvc.perform(patch("/api/v1/seller/items/MLI-001/stock")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stock\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(0))
                .andExpect(jsonPath("$.status").value("PAUSED"));
    }

    // ── AC-07: Expired JWT → 401 ──────────────────────────────────────────────

    @Test
    void ac07_expiredJwt_returns401WithExpiredMessage() throws Exception {
        final String expiredToken = buildToken("user-01", "BUYER",
                new Date(System.currentTimeMillis() - 1_000));

        mockMvc.perform(get("/api/v1/items/MLI-001")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", containsString("expired")));
    }

    // ── AC-08: Paginated reviews ──────────────────────────────────────────────

    @Test
    void ac08_paginatedReviews_correctPageAndCount() throws Exception {
        seedProductAndPricing("MLI-001", "SELLER-01");
        for (int i = 1; i <= 5; i++) {
            reviews.update(
                    "INSERT INTO reviews (review_id,item_id,rating,comment,buyer_alias,created_at) VALUES (?,?,?,?,?,?)",
                    "RVW-00" + i, "MLI-001", 4, "Comment " + i, "buyer" + i, Instant.now().toString());
        }

        mockMvc.perform(get("/api/v1/items/MLI-001/reviews?page=0&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(greaterThanOrEqualTo(3)));
    }

    // ── AC-09: size=200 → 400 with VALIDATION_ERROR ───────────────────────────

    @Test
    void ac09_reviewsSizeTooLarge_returns400ValidationError() throws Exception {
        mockMvc.perform(get("/api/v1/items/MLI-001/reviews?size=200"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    // ── AC-10: salePrice > originalPrice → 400 ────────────────────────────────

    @Test
    void ac10_salePriceAboveOriginal_returns400ValidationError() throws Exception {
        final String token = buildToken("SELLER-01", "SELLER", future());

        final String body = """
                {
                  "title": "Valid Long Title Here",
                  "category": "Electronics",
                  "condition": "NEW",
                  "stock": 1,
                  "attributes": [],
                  "images": [],
                  "pricing": {
                    "originalPrice": 100.00,
                    "salePrice": 500.00,
                    "currency": "CLP",
                    "installments": { "quantity": 1, "hasInterest": false }
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/seller/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    // ── AC-11: Non-SELLER JWT on review submission → 201 ──────────────────────

    @Test
    void ac11_nonSellerJwtOnReview_returns201() throws Exception {
        seedProductAndPricing("MLI-001", "SELLER-01");
        final String buyerToken = buildToken("buyer-99", "BUYER", future());

        mockMvc.perform(post("/api/v1/items/MLI-001/reviews")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4,\"comment\":\"Great product!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewId", notNullValue()))
                .andExpect(jsonPath("$.itemId").value("MLI-001"));
    }

    // ── AC-12: SELLER JWT on review submission → 403 ──────────────────────────

    @Test
    void ac12_sellerJwtOnReview_returns403() throws Exception {
        seedProductAndPricing("MLI-001", "SELLER-01");
        final String sellerToken = buildToken("SELLER-01", "SELLER", future());

        mockMvc.perform(post("/api/v1/items/MLI-001/reviews")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"comment\":\"My own product is great!\"}"))
                .andExpect(status().isForbidden());
    }

    // ── AC-13: Swagger UI accessible ──────────────────────────────────────────

    @Test
    void ac13_swaggerUi_returns200() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection()); // SpringDoc redirects to /swagger-ui/index.html
    }

    @Test
    void ac13_openApiDocs_returns200WithJson() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title", notNullValue()));
    }

    // ── Seeding helpers ───────────────────────────────────────────────────────

    private void seedFullItem(final String itemId, final String sellerId) {
        seedProductAndPricing(itemId, sellerId);
        seedSeller(sellerId);
        seedShipping(itemId);
    }

    private void seedProductAndPricing(final String itemId, final String sellerId) {
        products.update(
                "INSERT INTO products (item_id,seller_id,title,category,condition,status,stock,created_at,updated_at) " +
                "VALUES (?,?,?,?,?,?,?,?,?)",
                itemId, sellerId, "Test TV", "Electronics", "NEW", "ACTIVE", 10,
                Instant.now().toString(), Instant.now().toString());

        pricing.update(
                "INSERT INTO pricing (item_id,original_price,sale_price,currency,discount_percentage,updated_at) " +
                "VALUES (?,?,?,?,?,?)",
                itemId, 1000.0, 800.0, "CLP", 20.0, Instant.now().toString());

        pricing.update(
                "INSERT INTO installments (item_id,quantity,amount,has_interest) VALUES (?,?,?,?)",
                itemId, 3, 266.67, 0);
    }

    private void seedSeller(final String sellerId) {
        sellers.update(
                "INSERT INTO sellers (seller_id,email,password_hash,display_name,reputation_level," +
                "positive_rating_percent,total_sales,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?,?)",
                sellerId, sellerId.toLowerCase() + "@test.com", "hash",
                "Test Seller", "GOLD", 95.0, 200,
                Instant.now().toString(), Instant.now().toString());
    }

    private void seedShipping(final String itemId) {
        shipping.update(
                "INSERT INTO shipping_options (item_id,is_free,estimated_delivery_days) VALUES (?,?,?)",
                itemId, 1, 3);
        shipping.update(
                "INSERT INTO shipping_methods (method_id,item_id,name,cost) VALUES (?,?,?,?)",
                "METHOD-001", itemId, "Standard", 0.0);
    }

    // ── JWT helpers ───────────────────────────────────────────────────────────

    private String buildToken(final String id, final String role, final Date expiry) {
        return Jwts.builder()
                .claim("id", id)
                .claim("role", role)
                .expiration(expiry)
                .signWith(secretKey)
                .compact();
    }

    private Date future() {
        return new Date(System.currentTimeMillis() + 3_600_000);
    }
}
