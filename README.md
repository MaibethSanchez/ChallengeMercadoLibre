# Item Detail Page BFF — MercadoLibre Challenge

A **Backend-for-Frontend (BFF)** REST API built with Spring Boot 3.2.5 that aggregates product, pricing, seller, shipping, and review data from five independent SQLite databases and exposes a unified JSON interface for an e-commerce product detail page.

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [API Design](#2-api-design)
3. [Main Endpoints](#3-main-endpoints)
4. [Setup Instructions](#4-setup-instructions)
5. [Project Structure](#5-project-structure)
6. [Key Architectural Decisions](#6-key-architectural-decisions)

---

## 1. Project Overview

### What the API does

This service acts as the single entry point for two consumer types:

- **Buyers (anonymous or authenticated)** — read-only access to aggregated item data. A single `GET /api/v1/items/{itemId}` call returns product details, pricing, seller info, shipping options, and review summaries in one response, even if some non-critical databases are temporarily unavailable.
- **Sellers (authenticated with `ROLE_SELLER`)** — full CRUD operations on their own listings. Sellers can create, update, reprice, restock, and soft-delete items. Ownership is enforced at every write endpoint: a seller cannot modify another seller's listing.

### Technology Stack

| Layer | Technology |
|-------|-----------|
| Runtime | Java 17+ |
| Framework | Spring Boot 3.2.5 |
| Persistence | Spring Data JPA + Hibernate 6 + SQLite (5 independent databases) |
| Security | Spring Security 6 · Stateless JWT (HS256) |
| Async | `CompletableFuture` + dedicated virtual-thread executor |
| Resilience | Resilience4j Circuit Breaker · Spring Retry |
| Caching | Caffeine (in-process, TTL-based) |
| Mapping | MapStruct 1.5 (compile-time, zero-reflection) |
| API Docs | SpringDoc OpenAPI 3 / Swagger UI |
| Build | Apache Maven 3.8+ |

---

## 2. API Design

### BFF Pattern

The BFF pattern places a dedicated backend layer between the frontend and the underlying data sources. Instead of the browser making five separate calls to five different services, the BFF receives one request, fans out reads in parallel across all five SQLite databases, assembles a single domain-rich response, and applies frontend-specific transformations (field selection, warnings, pagination). This eliminates over-fetching, reduces frontend complexity, and centralises cross-cutting concerns (auth, caching, error handling).

### Two Consumer Modes

**Buyer (read-only, mostly public)**

Anonymous buyers can read any active item without a token. Authenticated buyers (non-sellers) can also post reviews. All buyer endpoints are served from Caffeine cache after the first DB hit, minimising latency under repeated traffic.

**Seller (authenticated, CRUD)**

Every seller endpoint requires a valid JWT with `ROLE_SELLER`. Beyond role checking, `@PreAuthorize` delegates to `OwnershipService` to verify the authenticated seller ID matches the listing's `seller_id` column — a 403 is returned on mismatch, not a 404, to avoid information leakage.

### Domain Separation Across 5 SQLite Databases

Each bounded context owns its own schema and its own JPA `EntityManagerFactory` / `TransactionManager`:

| Database file | Domain | Tables |
|---------------|--------|--------|
| `products.db` | Product catalogue | `products`, `product_attributes`, `product_images` |
| `pricing.db` | Pricing & discounts | `pricing`, `installments` |
| `sellers.db` | Seller profiles | `sellers` |
| `shipping.db` | Shipping options | `shipping_options`, `shipping_methods` |
| `reviews.db` | Buyer reviews | `reviews` |

Databases share no foreign-key constraints; cross-domain references use the logical `item_id` string. This enables independent schema evolution and avoids cross-transaction coupling.

### Aggregation Strategy — `CompletableFuture.allOf()`

Item detail retrieval uses a **two-phase fan-out**:

**Phase 1 — critical (sequential):** The product record is fetched first because its `seller_id` field is required to look up the seller profile in phase 2. A missing or deleted product immediately returns 404.

**Phase 2 — parallel:** Pricing (critical), seller info, shipping, and reviews are fetched concurrently on a dedicated `aggregatorExecutor` thread pool using `CompletableFuture.supplyAsync()`. `CompletableFuture.allOf()` blocks until all four complete.

```
GET /api/v1/items/{itemId}
        │
        ▼  Phase 1 (critical, sequential)
   ProductService.findById()
        │ product.sellerId
        ▼  Phase 2 (parallel fan-out)
   ┌──────────────┬────────────────┬────────────────┐
   ▼              ▼                ▼                ▼
PricingService SellerService  ShippingService  ReviewService
 (critical)   (non-critical)  (non-critical)  (non-critical)
```

### Partial Response Pattern

Pricing is treated as **critical** — its failure propagates a `CompletionException` that resolves to a 500. Seller, shipping, and reviews are **non-critical**: each is wrapped in `.exceptionally()`. If a non-critical service fails (database unreachable, circuit open), its field in the response is set to `null` and a human-readable warning is appended to the `warnings` array:

```json
{
  "data": { "itemId": "MLI-001", "shipping": null, ... },
  "warnings": ["shipping data temporarily unavailable"]
}
```

The buyer page loads and displays the product even when peripheral databases are down.

---

## 3. Main Endpoints

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `POST` | `/api/v1/auth/login` | None | Obtain a JWT token (supply `sellerId` + `password`) |
| `GET` | `/api/v1/items` | None | Search / list active items (paginated) |
| `GET` | `/api/v1/items/{itemId}` | None | Full aggregated item detail with partial-response support |
| `GET` | `/api/v1/items/{itemId}/reviews` | None | Paginated reviews for an item (max `size=100`) |
| `POST` | `/api/v1/items/{itemId}/reviews` | JWT (any non-seller) | Submit a buyer review; sellers receive 403 |
| `POST` | `/api/v1/seller/items` | JWT · `ROLE_SELLER` | Create a new listing; returns `201 + Location` header |
| `GET` | `/api/v1/seller/items` | JWT · `ROLE_SELLER` | List all items owned by the authenticated seller |
| `GET` | `/api/v1/seller/items/{itemId}` | JWT · `ROLE_SELLER` (owner) | Get a single owned listing with pricing |
| `PUT` | `/api/v1/seller/items/{itemId}` | JWT · `ROLE_SELLER` (owner) | Full replacement update of product + pricing |
| `PATCH` | `/api/v1/seller/items/{itemId}/price` | JWT · `ROLE_SELLER` (owner) | Update pricing only |
| `PATCH` | `/api/v1/seller/items/{itemId}/stock` | JWT · `ROLE_SELLER` (owner) | Update stock; auto-pauses at 0, auto-resumes above 0 |
| `DELETE` | `/api/v1/seller/items/{itemId}` | JWT · `ROLE_SELLER` (owner) | Soft-delete (sets `status = DELETED`, row preserved) |

Full interactive documentation is available at **[http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html)** once the application is running. The "Authorize" button accepts a `Bearer <token>` for protected endpoints.

---

## 4. Setup Instructions

### Prerequisites

- **Java 17+** — verify with `java -version`
- **Maven 3.8+** — verify with `mvn -version`

### Clone & Build

```bash
git clone <repo-url>
cd HRChallengeMercadoLibre/ChallengeMercadoLibre
./mvnw clean install
```

### Environment Variables

Set these before running the application:

| Variable | Required | Description | Example |
|----------|----------|-------------|---------|
| `JWT_SECRET` | **Yes** | HS256 signing key (min 256-bit / 32 chars) | `my-super-secret-key-at-least-32-chars` |

> The application will fail to start if `JWT_SECRET` is not set. There is no hardcoded default — this is intentional to prevent accidental insecure deployments.

### Run the Application

```bash
export JWT_SECRET=my-super-secret-key-at-least-32-chars
./mvnw spring-boot:run
```

The server starts on **port 8081**. SQLite database files are created automatically under `./data/` on first startup.

### Run with Seed Data

To populate all five databases with sample data (10 products, 5 sellers, pricing, shipping, ~30 reviews):

```bash
export JWT_SECRET=my-super-secret-key-at-least-32-chars
SPRING_PROFILES_ACTIVE=seed ./mvnw spring-boot:run
```

The `DataSeeder` bean runs once at startup and is only active under the `seed` profile. It is completely absent from the default and test profiles.

### Run Tests

```bash
./mvnw test
```

All 118 tests run against named in-memory SQLite databases — no `./data/*.db` production files are touched.

To also verify JaCoCo coverage (≥ 80% on `domain/` and `application/` layers):

```bash
./mvnw verify
```

The HTML coverage report is generated at `target/site/jacoco/index.html`.

---

## 5. Project Structure

```
ChallengeMercadoLibre/
├── src/
│   ├── main/
│   │   ├── java/com/mercadolibre/bff/
│   │   │   ├── BffApplication.java          # Entry point; enables @EnableMethodSecurity
│   │   │   │
│   │   │   ├── config/                      # Cross-cutting Spring configuration
│   │   │   │   ├── AsyncConfig.java         # Dedicated aggregatorExecutor thread pool
│   │   │   │   ├── CacheConfig.java         # Caffeine cache beans (item-detail, item-reviews)
│   │   │   │   ├── DataSeeder.java          # @Profile("seed") seed data runner
│   │   │   │   ├── OpenApiConfig.java       # SpringDoc bearerAuth security scheme
│   │   │   │   └── datasource/             # One @Configuration per SQLite DataSource
│   │   │   │       ├── ProductDataSourceConfig.java
│   │   │   │       ├── PricingDataSourceConfig.java
│   │   │   │       ├── SellerDataSourceConfig.java
│   │   │   │       ├── ShippingDataSourceConfig.java
│   │   │   │       └── ReviewDataSourceConfig.java
│   │   │   │
│   │   │   ├── domain/                      # Business logic; no Spring Security imports
│   │   │   │   ├── product/
│   │   │   │   │   ├── entity/              # ProductEntity, ProductAttributeEntity, ProductImageEntity
│   │   │   │   │   ├── repository/          # ProductRepository (@Query, SellerItemProjection)
│   │   │   │   │   ├── service/             # ProductService, ItemIdGenerator
│   │   │   │   │   ├── mapper/              # ProductMapper (MapStruct)
│   │   │   │   │   └── dto/                 # CreateItemRequest, UpdateItemRequest, ProductDto, …
│   │   │   │   ├── pricing/                 # PricingEntity, PricingService, PricingMapper, …
│   │   │   │   ├── seller/                  # SellerEntity, SellerService, SellerMapper, …
│   │   │   │   ├── shipping/                # ShippingOptionEntity, ShippingService, …
│   │   │   │   └── review/                  # ReviewEntity, ReviewService, ReviewMapper, …
│   │   │   │
│   │   │   ├── application/                 # Orchestration layer (may import Spring)
│   │   │   │   ├── aggregator/
│   │   │   │   │   ├── ItemAggregatorService.java  # Two-phase CompletableFuture fan-out
│   │   │   │   │   ├── PartialResponse.java        # Wraps data + warnings list
│   │   │   │   │   └── dto/ItemDetailResponse.java # Unified buyer response record
│   │   │   │   └── ownership/
│   │   │   │       └── OwnershipService.java       # @PreAuthorize helper: isSeller()
│   │   │   │
│   │   │   ├── presentation/                # REST controllers
│   │   │   │   ├── buyer/BuyerItemController.java   # GET items, GET reviews, POST reviews
│   │   │   │   └── seller/SellerItemController.java # Seller CRUD endpoints
│   │   │   │
│   │   │   ├── security/                    # JWT filter chain
│   │   │   │   ├── SecurityConfig.java      # HttpSecurity: stateless, role rules
│   │   │   │   ├── JwtAuthenticationFilter.java  # Validates Bearer token per request
│   │   │   │   └── JwtUtil.java             # validateAndExtract() only — no token generation
│   │   │   │
│   │   │   └── shared/                      # Cross-domain utilities
│   │   │       ├── exception/               # DomainException hierarchy + GlobalExceptionHandler
│   │   │       └── validation/              # @PriceConsistency cross-field validator
│   │   │
│   │   └── resources/
│   │       ├── application.yml              # DataSource URLs, cache, resilience4j, JWT config
│   │       └── application-test.yml         # In-memory SQLite overrides for test profile
│   │
│   └── test/
│       └── java/com/mercadolibre/bff/
│           ├── application/                 # ItemAggregatorServiceTest, CacheIntegrationTest
│           ├── domain/                      # Service, mapper, repository, entity unit tests
│           ├── e2e/                         # E2EAcceptanceTest (14 acceptance criteria)
│           ├── security/                    # JwtUtilTest, SecurityFilterChainTest
│           └── shared/                      # PriceConsistencyValidatorTest
│
├── docs/
│   ├── spec-funcional.md                    # Functional requirements and acceptance criteria
│   ├── spec-tecnica.md                      # Architecture, schema, and API contracts
│   ├── PLAN.md                              # Phased implementation plan and DoD
│   └── PLAN-PENDING.md                      # Resolved and pending task tracker
│
└── pom.xml
```

---

## 6. Key Architectural Decisions

### One SQLite database per domain

Each of the five business domains (products, pricing, sellers, shipping, reviews) lives in its own `.db` file with its own `DataSource`, `EntityManagerFactory`, and `TransactionManager`. This enforces schema isolation — a breaking change to the `reviews` schema cannot affect the `products` schema — and allows each domain's connection pool to be tuned independently. There are no cross-database foreign keys; all joins are done in application code using the logical `item_id` string.

### `CompletableFuture.allOf()` for aggregation

Fetching five databases sequentially would serialise latencies. The aggregator fires four domain reads in parallel on a dedicated executor (`aggregatorExecutor`) and calls `CompletableFuture.allOf()` to await all of them in one blocking step. The product fetch is the only sequential operation (needed first to obtain `sellerId`). Total wall-clock time for a cache miss is roughly `max(pricingLatency, sellerLatency, shippingLatency, reviewLatency)` rather than their sum.

### Partial response pattern (non-critical domains)

Seller, shipping, and reviews are wrapped in `.exceptionally()` handlers. If one fails (DB locked, circuit open, item not found in that domain), the field is `null` in the response and a warning string is appended. The buyer page remains fully functional because product and pricing data — the minimum required to display price and title — always propagate their exceptions and return proper 4xx/5xx codes.

### Constructor injection only

All Spring-managed beans declare their dependencies exclusively through constructors and store them as `final` fields. This makes dependencies explicit, enables immutability, and allows unit tests to instantiate any service directly without a Spring context (`@ExtendWith(MockitoExtension.class)`).

### `@Profile("seed")` for DataSeeder

The `DataSeeder` class is annotated `@Component @Profile("seed")`. It is absent from the default Spring context and will never execute in production or test environments. Seed data is activated explicitly via the `seed` profile, preventing accidental data insertion.

### MapStruct for DTO mapping

All entity-to-DTO and DTO-to-entity conversions are performed by MapStruct-generated `*MapperImpl` classes. Code is generated at compile time by the MapStruct annotation processor — no reflection, no dynamic proxies. Mapping errors (missing fields, type mismatches) are caught at compile time rather than at runtime.

### Caffeine cache with eviction on write

`GET /api/v1/items/{itemId}` is annotated `@Cacheable(value = "item-detail", key = "#itemId")`. The first request populates the cache; subsequent requests return the cached `PartialResponse` without touching any database. Any seller write operation (`PUT`, `PATCH`, `DELETE`) on the same `itemId` is annotated `@CacheEvict(value = "item-detail", key = "#itemId")`, ensuring stale data is never served after a mutation.

### Soft delete (`status = DELETED`)

`DELETE /api/v1/seller/items/{itemId}` does not physically remove the row. It calls a `@Modifying @Query` that sets `status = 'DELETED'` and records `deleted_at`. The `ProductEntity` carries `@SQLRestriction("status != 'DELETED'")` so all ordinary JPA queries automatically exclude deleted items without extra predicates. The row is preserved for audit and potential recovery.

### JWT — validate only, never generate

`JwtUtil` exposes a single public method: `validateAndExtract(token)`. There is no `generateToken` method in the production codebase. Token issuance is out of scope for this service; the `/api/v1/auth/login` endpoint returns a signed token for development convenience only. The signing key is always read from the `JWT_SECRET` environment variable — no default value exists in `application.yml`.
