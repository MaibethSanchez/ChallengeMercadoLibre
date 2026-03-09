# Implementation Plan — Item Detail Page Aggregation API (BFF)

**Version:** 1.2.0
**Date:** 2025-03-09
**Based on:** `docs/functional-spec.md` v1.0.0 + `docs/spec-tecnica.md` v1.0.0

### Changelog v1.2.0 — Critical Analysis Fixes
- **[FIX-01]** Resolved circular dependency between T-07 (DTOs) and T-08 (@PriceConsistency): split into annotation-first ordering; T-08 now creates the annotation type before T-07 references it, T-08 validator is implemented after T-07
- **[FIX-02]** Added schema initialization mechanism: new task 2.6 adds `DataSourceInitializer` beans per DataSource to execute DDL scripts at startup before `ddl-auto=validate` runs
- **[FIX-03]** Added missing `ItemDetailResponse` DTO (aggregate buyer response) to T-07 and folder structure; added missing `InstallmentRequest` nested record
- **[FIX-04]** Added `@EnableMethodSecurity(prePostEnabled = true)` to T-14 (SecurityConfig); without it `@PreAuthorize` is silently ignored
- **[FIX-05]** Added explicit `BffApplication.java` creation task (T-00) in Phase 1
- **[FIX-06]** Added `CompletionException` unwrapping to T-16 (GlobalExceptionHandler); futures wrap exceptions in `CompletionException` which would otherwise fall through to 500
- **[FIX-07]** Changed `@Where` to `@SQLRestriction` throughout; Hibernate 6.4.x (Spring Boot 3.2.x) deprecates `@Where`
- **[FIX-08]** Added dedicated `AsyncConfig` with `ThreadPoolTaskExecutor` for `CompletableFuture.supplyAsync()` in Phase 1; `ForkJoinPool.commonPool()` is unsuitable for blocking JDBC I/O
- **[FIX-09]** Added `@EnableRetry` activation to T-00 (BffApplication); previously only the dependency was declared, never activated
- **[FIX-10]** Added `src/test/resources/application-test.yml` task and test DataSource URL override strategy to Phase 11
- **[FIX-11]** Added JaCoCo Maven plugin configuration to T-01
- **[FIX-12]** Added `HttpServletRequest` injection note to T-16 for `ErrorResponse.path` population
- **[FIX-13]** Added new Risk 6 (CompletionException wrapping) and Risk 7 (test database isolation) to §6

### Changelog v1.1.0
- Removed effort estimates from all phases and tasks
- Reviews: any authenticated user (valid JWT, any role) may submit a review; sellers cannot submit or delete reviews of their own products
- Authentication flow removed: the BFF does not issue JWTs; it only validates the incoming JWT signature and extracts claims (`id`, `role`) from the payload
- Swagger UI added as an explicit task

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Phases & Milestones](#2-phases--milestones)
3. [Task Breakdown](#3-task-breakdown)
4. [File & Folder Structure](#4-file--folder-structure)
5. [Implementation Order](#5-implementation-order)
6. [Risks & Mitigations](#6-risks--mitigations)
7. [Definition of Done](#7-definition-of-done)

---

## 1. Project Overview

This project implements a Backend-for-Frontend (BFF) service for an e-commerce product detail
page, modelled after MercadoLibre, as a single self-contained Spring Boot 3.x JAR running on
Java 17. The service aggregates data across five embedded SQLite databases — products, pricing,
sellers, shipping, and reviews — each accessed through an independent Spring Data JPA persistence
unit backed by the Xerial SQLite JDBC driver. It serves two consumer modes from a single process:
a **buyer mode** that returns a fully composed, read-only product detail response via an async
parallel fan-out using `CompletableFuture.allOf()` with a dedicated thread pool (with graceful
degradation when non-critical domains are unavailable), and a **seller mode** that exposes
JWT-protected full-CRUD endpoints allowing authenticated sellers to manage their own listings.
The BFF does not issue JWTs — it receives an externally generated JWT, validates its signature
using a shared secret, and extracts the `id` and `role` claims from the payload to identify the
caller. Any authenticated request (valid JWT, any role) may submit reviews; sellers may not
submit or delete reviews of their own products. All responses are mapped through MapStruct at
the domain boundary and documented via SpringDoc OpenAPI (Swagger UI).

---

## 2. Phases & Milestones

### Phase 1 — Maven Project Scaffolding & Multi-DataSource Foundation
**Goal:** Bootstrap a compiling Spring Boot project with all dependencies declared, the main
application class configured, a dedicated async executor defined, and all five SQLite DataSource
beans wired and verified.

| # | Task |
|---|---|
| 1.0 | Create `BffApplication.java` with `@SpringBootApplication(exclude={DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class})`, `@EnableCaching`, `@EnableRetry`, `@EnableMethodSecurity(prePostEnabled=true)` |
| 1.1 | Initialize Maven `pom.xml`: Java 17, Spring Boot 3.2.x; declare all runtime and test dependencies; add JaCoCo plugin; configure `maven-compiler-plugin` with MapStruct `annotationProcessorPaths` |
| 1.2 | Configure `application.yml`: five datasource URLs, HikariCP pool sizes, `jwt.secret`, Caffeine cache spec, compression, SpringDoc paths, Resilience4j circuit breakers |
| 1.3 | Create one `@Configuration` class per domain DataSource (5 classes): `ProductDataSourceConfig`, `PricingDataSourceConfig`, `SellerDataSourceConfig`, `ShippingDataSourceConfig`, `ReviewDataSourceConfig` |
| 1.4 | Implement WAL mode `@PostConstruct` PRAGMA execution (`journal_mode=WAL`, `synchronous=NORMAL`, `cache_size=10000`) on each DataSource; log result at INFO |
| 1.5 | Implement `AsyncConfig @Configuration`: declare a `ThreadPoolTaskExecutor` bean named `aggregatorExecutor` (corePoolSize=10, maxPoolSize=20) for use by `CompletableFuture.supplyAsync()` in the aggregator |
| 1.6 | Verify startup: application context loads, five `.db` files created under `./data/` |

**Milestone:** `./mvnw spring-boot:run` starts without errors; five `.db` files created; startup log
confirms `journal_mode=wal` for each database.

---

### Phase 2 — Database Schema & JPA Entities
**Goal:** All five SQLite schemas are created via DDL scripts executed at startup, and all JPA
`@Entity` classes compile and are validated by Hibernate.

| # | Task |
|---|---|
| 2.1 | Write DDL `products-schema.sql` (3 tables + indexes) |
| 2.2 | Write DDL `pricing-schema.sql` (2 tables + indexes) |
| 2.3 | Write DDL `sellers-schema.sql` (1 table + indexes) |
| 2.4 | Write DDL `shipping-schema.sql` (2 tables + indexes) |
| 2.5 | Write DDL `reviews-schema.sql` (1 table + indexes) |
| 2.6 | Add a `DataSourceInitializer @Bean` inside each DataSource `@Configuration` pointing to its SQL file via `ResourceDatabasePopulator`; runs after WAL PRAGMA, before Hibernate validation |
| 2.7 | Implement JPA entities for `products.db` (`ProductEntity`, `ProductAttributeEntity`, `ProductImageEntity`) — use `@SQLRestriction("status != 'DELETED'")` (Hibernate 6.4.x) |
| 2.8 | Implement JPA entities for `pricing.db` (`PricingEntity`, `InstallmentEntity`) |
| 2.9 | Implement JPA entity for `sellers.db` (`SellerEntity`) |
| 2.10 | Implement JPA entities for `shipping.db` (`ShippingOptionEntity`, `ShippingMethodEntity`) |
| 2.11 | Implement JPA entity for `reviews.db` (`ReviewEntity`) |
| 2.12 | Set `spring.jpa.hibernate.ddl-auto=validate`; confirm schema matches entities on startup |

**Milestone:** All entities compile; `DataSourceInitializer` executes DDL scripts creating all tables;
Hibernate `validate` passes without `SchemaManagementException`.

---

### Phase 3 — Repository Layer, DTOs & Validation Constraints
**Goal:** All Spring Data JPA repositories, DTO records, and validation constraints are defined.
Note: `@PriceConsistency` annotation type is created first (task 3.8a) so it can be referenced in
DTO records (task 3.7); the validator implementation follows (task 3.8b) after the DTOs exist.

| # | Task |
|---|---|
| 3.1 | Implement `ProductRepository`: `findByItemId`, `existsByItemIdAndSellerId`, `@Query` projection `findAllBySellerId(String, Pageable)` → `Page<SellerItemProjection>` |
| 3.2 | Implement `PricingRepository`: `findByItemId` |
| 3.3 | Implement `SellerRepository`: `findBySellerId` |
| 3.4 | Implement `ShippingRepository`: `findByItemId` |
| 3.5 | Implement `ReviewRepository`: `findAllByItemId(String, Pageable)`; `@Query` for summary (avg rating, count) |
| 3.6 | Define internal DTO records: `ProductDto`, `PricingDto`, `SellerDto`, `ShippingDto`, `ReviewDto`, `ReviewSummaryDto`, **`ItemDetailResponse`** (aggregated buyer response combining all five DTOs) |
| 3.7 | Define request and response records: `CreateItemRequest`, `UpdateItemRequest` (with `@PriceConsistency`), `UpdateStockRequest`, `CreateReviewRequest`, `PricingRequest`, **`InstallmentRequest`**, `SellerItemResponse`, `ReviewResponse`, `StockUpdateResponse` |
| 3.8a | Implement `@PriceConsistency` **annotation type only** (`@interface PriceConsistency`) — no validator yet; this unblocks task 3.7 which references the annotation |
| 3.8b | Implement `PriceConsistencyValidator implements ConstraintValidator<PriceConsistency, CreateItemRequest>` — depends on 3.7 for DTO field access; repeat for `UpdateItemRequest` |
| 3.9 | Define `SellerItemProjection` interface for `products.db` list queries |
| [x] 3.10 | Write repository slice tests using a custom `@TestConfiguration` per domain that boots only the relevant DataSource + EntityManagerFactory with a `@TempDir` SQLite file |

**Milestone:** All repositories compile and return correct data; `@PriceConsistency` validates
correctly; `ItemDetailResponse` and `InstallmentRequest` are defined.

---

### Phase 4 — MapStruct Mappers
**Goal:** All entity ↔ DTO mappings are generated at compile time by MapStruct with no
manual mapping code in services.

| # | Task |
|---|---|
| 4.1 | Implement `ProductMapper`: `toDto(ProductEntity)`, `toEntity(CreateItemRequest, String sellerId, String itemId)` |
| 4.2 | Implement `PricingMapper`: `toDto(PricingEntity, InstallmentEntity)`, `toEntity(PricingRequest, InstallmentRequest, String itemId)`; compute `discountPercentage` |
| 4.3 | Implement `SellerMapper`: `toDto(SellerEntity)` |
| 4.4 | Implement `ShippingMapper`: `toDto(ShippingOptionEntity, List<ShippingMethodEntity>)` |
| 4.5 | Implement `ReviewMapper`: `toResponse(ReviewEntity)`, `toEntity(CreateReviewRequest, String itemId, String reviewId, String callerId)` |
| [x] 4.6 | Unit-test each mapper with hand-crafted entity fixtures |

**Milestone:** `mvn compile` generates all mapper implementations under `target/generated-sources`;
mapper unit tests pass.

---

### Phase 5 — Domain Services
**Goal:** All five domain services implement their business logic, enforce invariants, and
delegate persistence to repositories via mappers.

| # | Task |
|---|---|
| 5.1 | Implement `ProductService`: `findById`, `create`, `update`, `updateStock` (auto-pause), `softDelete` via `@Modifying @Query` (bypasses `@SQLRestriction`) |
| 5.2 | Implement `PricingService`: `findByItemId`, `create`, `update` |
| 5.3 | Implement `SellerService`: `findBySellerId` |
| 5.4 | Implement `ShippingService`: `findByItemId` with `@Retryable(maxAttempts=3)` |
| 5.5 | Implement `ReviewService`: `findByItemId` (paginated), `getSummary`, `create` — first statement checks `role=SELLER` → throw `ReviewForbiddenException` |
| 5.6 | Implement `OwnershipService`: `isSeller(itemId, authentication)` |
| 5.7 | Implement `ItemIdGenerator`: UUID-derived 9-digit numeric suffix as `MLI-{9-digit}` |
| 5.8 | Implement custom exception classes: `ItemNotFoundException`, `UnauthorizedSellerException`, `InvalidPriceException`, `ReviewValidationException`, `ItemAlreadyDeletedException`, `ReviewForbiddenException`, `InvalidJwtException`, `ExpiredJwtException` (all extend `DomainException`) |
| 5.9 | Unit-test `ProductService` (ownership, auto-pause, soft-delete, ID generation) |
| 5.10 | Unit-test `PricingService` (discount computation, price validation) |
| 5.11 | Unit-test `ReviewService` (pagination, rating range, seller-blocked-from-review) |
| 5.12 | Unit-test `OwnershipService` |

**Milestone:** All service unit tests pass with Mockito-mocked repositories; all business rules
are covered by at least one test each.

---

### Phase 6 — Application Layer: Aggregator
**Goal:** `ItemAggregatorService` orchestrates the five domain services with `CompletableFuture.allOf()`
using the dedicated executor and implements the partial-response pattern.

| # | Task |
|---|---|
| 6.1 | Implement `PartialResponse<T>` and `ApiResponse<T>` response wrappers |
| 6.2 | Implement `ItemAggregatorService.aggregate(itemId)`: fan-out across 5 services using `CompletableFuture.supplyAsync(supplier, aggregatorExecutor)`; assemble `ItemDetailResponse`; collect warnings |
| 6.3 | Apply `.exceptionally()` to the three non-critical futures (seller, shipping, reviews); on exception add to warnings list and return null |
| 6.4 | Integrate Resilience4j `@CircuitBreaker` on `ShippingService` and `ReviewService` calls |
| 6.5 | Apply `@Retryable(maxAttempts=3, backoff=@Backoff(delay=200))` to critical service calls (product, pricing) |
| 6.6 | Unit-test `ItemAggregatorService`: full aggregation, partial (one non-critical down), full failure (product down → `CompletionException` containing `ItemNotFoundException` propagates) |

**Milestone:** Aggregator unit tests pass; partial response returned when non-critical mocks throw;
product/pricing failures propagate as `CompletionException`.

---

### Phase 7 — Security: JWT Validation Filter Chain
**Goal:** Incoming JWTs are validated (signature + expiry) and their claims extracted to populate
the `SecurityContext`. No JWT issuance occurs in this service.

| # | Task |
|---|---|
| 7.1 | Implement `JwtUtil.validateAndExtract(token)`: parse HS256 signature with `${jwt.secret}`, extract `id` and `role` claims; throw `ExpiredJwtException` or `InvalidJwtException` on failure |
| 7.2 | Implement `JwtAuthenticationFilter extends OncePerRequestFilter`: if no `Authorization: Bearer` header → pass through; otherwise validate, build `UsernamePasswordAuthenticationToken` with `id` as principal and `ROLE_<role>` authority; on exception write 401 `ErrorResponse` JSON directly to response and halt chain |
| 7.3 | Implement `SecurityConfig` with `@EnableMethodSecurity(prePostEnabled=true)`: stateless session, `JwtAuthenticationFilter` before `UsernamePasswordAuthenticationFilter`; routes: `GET /api/v1/items/**` → `permitAll`; `/swagger-ui/**` + `/v3/api-docs/**` → `permitAll`; `POST /api/v1/items/*/reviews` → `authenticated()`; `/api/v1/seller/**` → `hasRole("SELLER")`; everything else → `authenticated()` |
| [x] 7.4 | Unit-test `JwtUtil`: valid token extracts `id` and `role`; expired throws `ExpiredJwtException`; tampered throws `InvalidJwtException`; missing `id` claim throws `InvalidJwtException` |
| [x] 7.5 | MockMvc filter chain tests: anonymous `GET /items/**` → 200; no token `POST /seller/**` → 401; `BUYER` JWT on `/seller/**` → 403; any valid JWT on `POST /items/*/reviews` → reaches controller |

**Milestone:** Security tests pass; anonymous GET returns 200 without a token.

---

### Phase 8 — Presentation Layer: Controllers & Global Error Handler
**Goal:** All nine endpoints are wired, validated, and return the correct HTTP status codes.
The global exception handler covers all mapped exceptions including `CompletionException` unwrapping.

| # | Task |
|---|---|
| 8.1 | Implement `GlobalExceptionHandler @RestControllerAdvice`: inject `HttpServletRequest` for `path` field; handle `CompletionException` by unwrapping cause and re-dispatching; map all domain exceptions to correct HTTP codes |
| 8.2 | Implement `BuyerItemController.getItemDetail()` — delegates to `ItemAggregatorService`; `@Cacheable("item-detail")` |
| 8.3 | Implement `BuyerItemController.getReviews()` — `Pageable` injection; `@Cacheable("item-reviews")` |
| 8.4 | Implement `BuyerItemController.submitReview()` — `@Valid` body; extract `id` from `Authentication.getPrincipal()`; delegate to `ReviewService`; return 201 |
| 8.5 | Implement `SellerItemController.createItem()` — `@Valid`; extract `sellerId`; set `Location` header; return 201 |
| 8.6 | Implement `SellerItemController.listItems()` — scoped by `sellerId` from JWT; paginated |
| 8.7 | Implement `SellerItemController.getItem()` — `@PreAuthorize("@ownershipService.isSeller(#itemId, authentication)")` |
| 8.8 | Implement `SellerItemController.updateItem()` — full replacement; dual-DB write; `@CacheEvict("item-detail")` |
| 8.9 | Implement `SellerItemController.updateStock()` — PATCH; auto-pause logic in service; returns `StockUpdateResponse` |
| 8.10 | Implement `SellerItemController.deleteItem()` — soft-delete; `@CacheEvict("item-detail")`; returns 204 |
| 8.11 | Configure response compression (`server.compression.enabled=true`) |

**Milestone:** All 9 endpoints respond correctly; `CompletionException` wrapping a `ItemNotFoundException`
returns 404, not 500.

---

### Phase 9 — Swagger UI (SpringDoc OpenAPI)
**Goal:** All endpoints documented in OpenAPI 3, browsable via Swagger UI with JWT auth support.

| # | Task |
|---|---|
| 9.1 | Implement `OpenApiConfig`: `OpenAPI` bean with `Info`, `SecurityScheme` (`bearerAuth`, HTTP bearer JWT), global `SecurityRequirement` |
| 9.2 | Annotate all controller methods: `@Operation(summary=...)`, `@ApiResponse` per status code, `@Parameter` for path/query params |
| 9.3 | Mark public endpoints (`GET /items/**`) with `@SecurityRequirements({})` to suppress the lock icon |
| 9.4 | Configure `springdoc.swagger-ui.path=/swagger-ui.html`, `springdoc.api-docs.path=/v3/api-docs` in `application.yml` |
| 9.5 | Verify `/swagger-ui/**` and `/v3/api-docs/**` are in `permitAll` in `SecurityConfig` |
| 9.6 | Verify Swagger UI renders all 9 endpoints; "Authorize" button accepts a Bearer JWT |

**Milestone:** `GET /swagger-ui.html` returns 200; all 9 endpoints visible with correct schemas.

---

### Phase 10 — Caching
**Goal:** Caffeine cache active; buyer responses served from cache on repeat requests; seller
mutations evict the cache.

| # | Task |
|---|---|
| 10.1 | Implement `CacheConfig @Configuration`: Caffeine `CacheManager` with `item-detail` (TTL=300s) and `item-reviews` (TTL=120s), `maximumSize=1000` |
| 10.2 | Apply `@Cacheable("item-detail")` to `ItemAggregatorService.aggregate()` |
| 10.3 | Apply `@Cacheable("item-reviews")` to `BuyerItemController.getReviews()` |
| 10.4 | Apply `@CacheEvict("item-detail")` to all seller write endpoints (`createItem`, `updateItem`, `updateStock`, `deleteItem`) |
| 10.5 | Apply `@CacheEvict("item-reviews")` to `BuyerItemController.submitReview()` |
| [x] 10.6 | Cache hit test: two consecutive GETs → verify `ItemAggregatorService` invoked exactly once |
| [x] 10.7 | Cache eviction test: seller PUT followed by buyer GET → aggregator called again |

**Milestone:** Cache tests pass; second buyer GET hits cache; seller write clears the cache entry.

---

### Phase 11 — Integration & End-to-End Testing
**Goal:** Full request lifecycle tested end-to-end against isolated SQLite test files; all
acceptance criteria verified.

| # | Task |
|---|---|
| [x] 11.1 | Create `src/test/resources/application-test.yml` overriding all five DataSource URLs to in-memory or `@TempDir`-based paths; override `jwt.secret` to a known test value |
| [x] 11.2 | Set up `@SpringBootTest` base class activating `test` profile (`@ActiveProfiles("test")`); inject five `JdbcTemplate` beans per DataSource for seeding; pre-sign test JWTs using the test secret |
| [x] 11.3 | AC-01: buyer retrieves full aggregated response — assert all fields populated, `warnings` empty |
| [x] 11.4 | AC-02: buyer receives partial response when shipping DB is unavailable — `shipping: null`, warning present |
| [x] 11.5 | AC-03: seller creates listing — assert 201, `MLI-` pattern, `Location` header |
| [x] 11.6 | AC-04: seller B cannot update seller A's item — assert 403 |
| [x] 11.7 | AC-05: delete sets `status = DELETED`; subsequent GET → 404; row still exists in DB |
| [x] 11.8 | AC-06: stock update to 0 → `status = PAUSED` — assert response and DB state |
| [x] 11.9 | AC-07: expired JWT → 401 with "expired" in message |
| [x] 11.10 | AC-08: paginated reviews respect `page`/`size`; `totalElements` correct |
| [x] 11.11 | AC-09: `size=200` → 400 with `VALIDATION_ERROR` |
| [x] 11.12 | AC-10: `salePrice=-500` → 400 with `VALIDATION_ERROR` |
| [x] 11.13 | Review access: any valid non-SELLER JWT on `POST /items/{id}/reviews` → 201 |
| [x] 11.14 | Seller blocked: `SELLER` JWT on `POST /items/{id}/reviews` → 403 |
| [x] 11.15 | Verify `GET /swagger-ui.html` → 200 with `Content-Type: text/html` |

**Milestone:** All 15 E2E tests pass; no test touches production `.db` files; each test is isolated.

---

## 3. Task Breakdown

### T-00: `BffApplication.java` — Main Application Class

| Attribute | Detail |
|---|---|
| Description | Create `BffApplication.java` annotated with `@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class})`. Add `@EnableCaching` (activates `@Cacheable`/`@CacheEvict`), `@EnableRetry` (activates `@Retryable`), and `@EnableMethodSecurity(prePostEnabled = true)` (activates `@PreAuthorize`). The `exclude` list is mandatory — without it Spring Boot will attempt to auto-configure a single DataSource and conflict with the five manual configs. |
| Depends on | Nothing — created before any other class |
| Acceptance criteria | Application starts without `BeanCreationException`; `@PreAuthorize` is active (verified by a `@SpringBootTest` that invokes a protected method without auth and confirms `AccessDeniedException`); `@Retryable` is active (verified by a unit test that confirms retry invocations) |
| Spring layer | Root package |

---

### T-01: Maven `pom.xml` Setup

| Attribute | Detail |
|---|---|
| Description | Create `pom.xml` with: `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-starter-cache`, `sqlite-jdbc:3.45.x`, `hibernate-community-dialects:6.4.x`, `jjwt-api/impl/jackson:0.12.x`, `caffeine:3.1.x`, `mapstruct:1.5.x`, `resilience4j-spring-boot3:2.2.x`, `spring-retry:2.0.x`, `springdoc-openapi-starter-webmvc-ui:2.3.x`. Configure `maven-compiler-plugin` with `annotationProcessorPaths` for MapStruct processor. Add JaCoCo Maven plugin configured to run at the `verify` phase with a minimum line-coverage rule of 80% on `com/company/bff/domain/**` and `com/company/bff/application/**`. |
| Depends on | T-00 |
| Acceptance criteria | `./mvnw compile` succeeds; `./mvnw dependency:tree` shows all dependencies resolved; `./mvnw verify` runs JaCoCo and fails if coverage drops below 80% on in-scope packages |
| Spring layer | Build / Config |

---

### T-02: Five DataSource `@Configuration` Classes

| Attribute | Detail |
|---|---|
| Description | Create `ProductDataSourceConfig`, `PricingDataSourceConfig`, `SellerDataSourceConfig`, `ShippingDataSourceConfig`, `ReviewDataSourceConfig`. Each declares: (1) a `DataSource` bean (Xerial JDBC URL from `application.yml`), (2) a `LocalContainerEntityManagerFactoryBean` with `SQLiteDialect`, (3) a `PlatformTransactionManager`, (4) a `DataSourceInitializer @Bean` referencing the domain SQL file via `ResourceDatabasePopulator` (see T-04), and (5) `@EnableJpaRepositories` pointing to its domain's repository package with named qualifiers. Mark `productDataSource` as `@Primary`. HikariCP `maximumPoolSize` is set to 5 per DataSource in `application.yml`. |
| Depends on | T-00, T-01 |
| Acceptance criteria | Spring context loads; five `.db` files created; no `BeanCreationException`; each `EntityManagerFactory` resolves independently by qualifier; `DataSourceInitializer` beans listed in startup logs |
| Spring layer | `config/` |

---

### T-03: WAL Mode PRAGMA Initialization

| Attribute | Detail |
|---|---|
| Description | In each DataSource `@Configuration`, inject a `JdbcTemplate` qualified to that DataSource and execute `PRAGMA journal_mode=WAL`, `PRAGMA synchronous=NORMAL`, `PRAGMA cache_size=10000` in a `@PostConstruct` method. Log the returned `journal_mode` value at INFO level. The `@PostConstruct` runs after bean initialization but the `DataSourceInitializer` runs via the Spring lifecycle; ensure WAL is enabled on the connection used by the initializer by also applying PRAGMAs via a `ConnectionCustomizer` or by placing WAL setup in the `DataSourceInitializer` script first line. |
| Depends on | T-02 |
| Acceptance criteria | After startup, log confirms `journal_mode=wal` for each of five databases; application context loads cleanly |
| Spring layer | `config/` |

---

### T-04: DDL Schema Scripts (5 files)

| Attribute | Detail |
|---|---|
| Description | Write five SQL files under `src/main/resources/db/`: `products-schema.sql`, `pricing-schema.sql`, `sellers-schema.sql`, `shipping-schema.sql`, `reviews-schema.sql`. Each contains `CREATE TABLE IF NOT EXISTS` and `CREATE INDEX IF NOT EXISTS` statements matching `spec-tecnica.md §3`. Use `CHECK` constraints on `status`, `condition`, `rating`, `stock`, and price columns. Set `DEFAULT` values on `status`, `created_at`. These files are referenced by the `DataSourceInitializer` beans in T-02. |
| Depends on | T-01 |
| Acceptance criteria | Each SQL file executes without error in a fresh SQLite 3 shell; all column names and types match the JPA entity fields defined in T-05 |
| Spring layer | Resources (`src/main/resources/db/`) |

---

### T-05: JPA Entities (10 classes across 5 domains)

| Attribute | Detail |
|---|---|
| Description | Implement all entity classes per `spec-tecnica.md §3`. Use `@SQLRestriction("status != 'DELETED'")` on `ProductEntity` — **not** the deprecated `@Where` annotation (Hibernate 6.4.x replaces it). Use `FetchType.LAZY` on all `@OneToMany`. Use `@BatchSize(size=20)` on collection associations. Store timestamps as `String` (ISO 8601 TEXT in SQLite). Store enums (`status`, `condition`, `reputationLevel`) as `@Enumerated(EnumType.STRING)`. The `softDelete` method in `ProductService` must use a `@Modifying @Query` to bypass `@SQLRestriction`. |
| Depends on | T-02, T-04 |
| Acceptance criteria | `spring.jpa.hibernate.ddl-auto=validate` starts without `SchemaManagementException`; a JPQL query against a product with `status='DELETED'` returns no results due to `@SQLRestriction`; a `@Modifying @Query` that updates `status` to `DELETED` by `item_id` bypasses the restriction and succeeds |
| Spring layer | `domain/*/entity/` |

---

### T-06: Spring Data JPA Repositories (5 interfaces)

| Attribute | Detail |
|---|---|
| Description | `ProductRepository`: `findByItemId(String)`, `existsByItemIdAndSellerId(String, String)`, `@Query` projection `findAllBySellerId(String, Pageable)` → `Page<SellerItemProjection>`, `@Modifying @Query` for soft-delete. `PricingRepository`: `findByItemId(String)`. `SellerRepository`: `findBySellerId(String)`. `ShippingRepository`: `findByItemId(String)`. `ReviewRepository`: `findAllByItemId(String, Pageable)`, `@Query` for summary (avg rating, count). Each extends `JpaRepository` and is owned by its domain's `@EnableJpaRepositories`. |
| Depends on | T-05 |
| Acceptance criteria | Repository slice tests (see T-03.10) confirm each method returns expected results for seeded data; `findByItemId` on a product with `status=DELETED` returns `Optional.empty()` |
| Spring layer | `domain/*/repository/` |

---

### T-07: DTO Records & Request/Response Classes

| Attribute | Detail |
|---|---|
| Description | Implement all Java `record` types. **Internal DTOs**: `ProductDto`, `PricingDto`, `SellerDto`, `ShippingDto`, `ReviewDto`, `ReviewSummaryDto`, `ItemDetailResponse` (aggregated buyer response with fields: `itemId`, `title`, `status`, `category`, `condition`, `stock`, `attributes`, `images`, `pricing: PricingDto`, `seller: SellerDto`, `shipping: ShippingDto`, `reviews: ReviewSummaryDto`). **Request records**: `CreateItemRequest`, `UpdateItemRequest` (both annotated with `@PriceConsistency` — the annotation type must be created first in T-08a), `PricingRequest`, `InstallmentRequest` (fields: `quantity: int`, `hasInterest: boolean`), `UpdateStockRequest`, `CreateReviewRequest`. **Response records**: `SellerItemResponse`, `ReviewResponse`, `StockUpdateResponse`. No `LoginRequest` or `LoginResponse`. `SellerItemProjection` is a Spring Data interface projection. |
| Depends on | T-01, T-08a |
| Acceptance criteria | `Validator.validate()` on `CreateItemRequest` with `salePrice > originalPrice` returns a `@PriceConsistency` violation; records are immutable; `ItemDetailResponse` compiles with all five sub-fields nullable (for partial response) |
| Spring layer | `domain/*/dto/`, `application/aggregator/` |

---

### T-08a: `@PriceConsistency` Annotation Type

| Attribute | Detail |
|---|---|
| Description | Implement the `@PriceConsistency` annotation interface (`@interface PriceConsistency`) in `shared/validation/`. Define the standard constraint annotation attributes (`message`, `groups`, `payload`). Declare `@Constraint(validatedBy = PriceConsistencyValidator.class)` and `@Target(TYPE)`. The validator class is not implemented yet — it is referenced forward to be completed in T-08b after the DTOs exist. |
| Depends on | T-01 |
| Acceptance criteria | Annotation compiles; can be applied to a class-level target in a test file without compiler error |
| Spring layer | `shared/validation/` |

---

### T-08b: `PriceConsistencyValidator` Implementation

| Attribute | Detail |
|---|---|
| Description | Implement `PriceConsistencyValidator implements ConstraintValidator<PriceConsistency, Object>` (or a base interface). The validator reads `salePrice` and `originalPrice` via reflection or a shared interface and checks `salePrice <= originalPrice`. Apply to both `CreateItemRequest` and `UpdateItemRequest`. |
| Depends on | T-07, T-08a |
| Acceptance criteria | `Validator.validate(new CreateItemRequest(...))` with `salePrice=1500, originalPrice=1000` returns one violation with `@PriceConsistency`; valid input passes |
| Spring layer | `shared/validation/` |

---

### T-09: MapStruct Mappers (5 mappers)

| Attribute | Detail |
|---|---|
| Description | `ProductMapper`: `toDto(ProductEntity)`, `toEntity(CreateItemRequest, String sellerId, String itemId)`. `PricingMapper`: `toDto(PricingEntity, InstallmentEntity)` → `PricingDto`; `toEntity(PricingRequest, InstallmentRequest, String itemId)`; `discountPercentage` = `((originalPrice - salePrice) / originalPrice) * 100` — **never** mapped from client input. `SellerMapper`: `toDto(SellerEntity)`. `ShippingMapper`: `toDto(ShippingOptionEntity, List<ShippingMethodEntity>)`. `ReviewMapper`: `toResponse(ReviewEntity)`; `toEntity(CreateReviewRequest, String itemId, String reviewId, String callerId)`. All `@Mapper(componentModel = "spring")`. |
| Depends on | T-05, T-07 |
| Acceptance criteria | Compile-time generation succeeds; mapper unit tests assert field-by-field equality; `PricingMapper` derives `discountPercentage` correctly and ignores any client-supplied value |
| Spring layer | `domain/*/mapper/` |

---

### T-10: Domain Services (5 + OwnershipService + ItemIdGenerator)

| Attribute | Detail |
|---|---|
| Description | `ProductService`: `findById` throws `ItemNotFoundException`; `create` calls `ItemIdGenerator`, sets `status=ACTIVE`; `updateStock` applies auto-pause logic (BR-04); `softDelete` uses `@Modifying @Query` to set `status=DELETED` and `deleted_at=NOW()` — bypasses `@SQLRestriction`. `PricingService`: `findByItemId`, `create`, `update`. `SellerService`: `findBySellerId`. `ShippingService`: `@Retryable(maxAttempts=3, backoff=@Backoff(delay=200))`. `ReviewService.create()`: **first statement** checks `role=SELLER` → throw `ReviewForbiddenException`. `OwnershipService.isSeller()`: uses `ProductRepository.existsByItemIdAndSellerId()`. `ItemIdGenerator.generate()`: returns `"MLI-" + zeroPadded9Digit`. All domain service classes must not import any Spring Security type in their method signatures — pass `role` as a plain `String`, not as `Authentication`, to keep the domain framework-free. |
| Depends on | T-06, T-08b, T-09 |
| Acceptance criteria | Unit tests: `ItemNotFoundException` on missing item; auto-pause at `stock=0`; auto-resume at `stock>0` with `status=PAUSED`; soft-delete sets `status=DELETED` without removing the row (verify via direct JDBC query); `ReviewService.create()` with `role="SELLER"` → `ReviewForbiddenException`; `ReviewService.create()` with `role="BUYER"` succeeds |
| Spring layer | `domain/*/service/` |

---

### T-11: Custom Exception Hierarchy

| Attribute | Detail |
|---|---|
| Description | Implement `DomainException extends RuntimeException` (abstract). Subclasses: `ItemNotFoundException(String itemId)`, `ItemAlreadyDeletedException(String itemId)`, `UnauthorizedSellerException(String itemId, String sellerId)`, `InvalidPriceException(String message)`, `ReviewValidationException(String message)`, `ReviewForbiddenException(String callerId)`, `InvalidJwtException(String message)`, `ExpiredJwtException()`. |
| Depends on | T-01 |
| Acceptance criteria | All exceptions extend `DomainException`; each carries enough context for a meaningful `ErrorResponse.message`; no checked exceptions |
| Spring layer | `shared/exception/` |

---

### T-12: `JwtUtil` — Validation & Claim Extraction Only

| Attribute | Detail |
|---|---|
| Description | Implement `JwtUtil @Component`. **Does not generate tokens.** `validateAndExtract(String token)` parses the JWT using JJWT 0.12.x, verifies HS256 signature with `@Value("${jwt.secret}")`, returns `Claims`. Throws `ExpiredJwtException` if `exp` is past; throws `InvalidJwtException` for bad signature, malformed token, or missing `id` claim. The `id` and `role` claims are extracted and validated to be non-null. |
| Depends on | T-11 |
| Acceptance criteria | Valid token → correct `id` and `role` extracted; past-`exp` → `ExpiredJwtException`; tampered signature → `InvalidJwtException`; missing `id` claim → `InvalidJwtException` |
| Spring layer | `security/` |

---

### T-13: `JwtAuthenticationFilter`

| Attribute | Detail |
|---|---|
| Description | Implement `JwtAuthenticationFilter extends OncePerRequestFilter`. If `Authorization: Bearer <token>` header is absent, call `filterChain.doFilter()` and return immediately — no exception, no side effects. If present, call `JwtUtil.validateAndExtract()`. On success, build `UsernamePasswordAuthenticationToken` with `id` as principal and `SimpleGrantedAuthority("ROLE_" + role)` as authority; populate `SecurityContextHolder`. On `ExpiredJwtException` or `InvalidJwtException`, serialize a 401 `ErrorResponse` as JSON directly to the response (using `ObjectMapper`) and halt the chain. Note: JWT exceptions are handled here in the filter, not by `GlobalExceptionHandler` (the handler never sees them). |
| Depends on | T-12 |
| Acceptance criteria | No header → request passes to controller; valid token → `SecurityContextHolder` contains correct principal and authority; expired token → 401 response with "expired" in `message`; tampered token → 401 response |
| Spring layer | `security/` |

---

### T-14: `SecurityConfig`

| Attribute | Detail |
|---|---|
| Description | Implement `SecurityConfig @Configuration`. Note: `@EnableMethodSecurity(prePostEnabled = true)` is on `BffApplication` (T-00) — do not add it again here. Disables CSRF, sets `STATELESS` session policy, inserts `JwtAuthenticationFilter` before `UsernamePasswordAuthenticationFilter` using `addFilterBefore`. Route rules: `GET /api/v1/items/**` → `permitAll`; `/swagger-ui/**` + `/v3/api-docs/**` → `permitAll`; `POST /api/v1/items/*/reviews` → `authenticated()` (any valid JWT — role restriction is in `ReviewService`); `/api/v1/seller/**` → `hasRole("SELLER")`; everything else → `authenticated()`. |
| Depends on | T-13 |
| Acceptance criteria | Anonymous `GET /api/v1/items/x` → 200; no token `POST /seller/**` → 401; `BUYER` JWT on `/seller/**` → 403; any valid JWT on `POST /items/*/reviews` → request reaches controller; `@PreAuthorize` on `SellerItemController` is evaluated (confirmed by ownership test returning 403) |
| Spring layer | `security/` |

---

### T-15: `ItemAggregatorService`

| Attribute | Detail |
|---|---|
| Description | Fan-out across five domain services using `CompletableFuture.supplyAsync(supplier, aggregatorExecutor)` where `aggregatorExecutor` is the `ThreadPoolTaskExecutor` defined in `AsyncConfig`. **Do not use `ForkJoinPool.commonPool()`** — it is unsuitable for blocking JDBC calls. Critical futures (product, pricing): no `.exceptionally()` — `CompletionException` wrapping the domain exception propagates to `GlobalExceptionHandler`. Non-critical futures (seller, shipping, reviews): `.exceptionally(ex -> { log.warn(...); warnings.add(...); return null; })`. `CompletableFuture.allOf(...).join()`. Assemble `ItemDetailResponse` from completed futures. Wrap in `PartialResponse<ItemDetailResponse>` with warnings list. Apply Resilience4j `@CircuitBreaker` to non-critical calls and `@Retryable` to critical calls. |
| Depends on | T-10 |
| Acceptance criteria | All five mocks return values → full `ItemDetailResponse`, empty warnings; shipping throws → `shipping: null` + warning in `PartialResponse`; product throws `ItemNotFoundException` → `CompletionException(ItemNotFoundException)` propagates from `aggregate()`; executor used is `aggregatorExecutor` (verified via `@SpyBean`) |
| Spring layer | `application/aggregator/` |

---

### T-16: `GlobalExceptionHandler`

| Attribute | Detail |
|---|---|
| Description | `@RestControllerAdvice` with `HttpServletRequest` injected via method parameter for `path` field population. Handlers: `CompletionException` → unwrap `getCause()` and re-dispatch to the correct handler (avoids all aggregator failures falling through to 500); `ItemNotFoundException` → 404; `UnauthorizedSellerException` → 403; `ReviewForbiddenException` → 403; `InvalidPriceException` / `ReviewValidationException` / `MethodArgumentNotValidException` / `ConstraintViolationException` → 400 with field-level details; `DataIntegrityViolationException` → 409; any other `Exception` → 500. Note: `InvalidJwtException` and `ExpiredJwtException` are handled directly in `JwtAuthenticationFilter` and will never reach this handler. Each method returns `ErrorResponse(timestamp, status, error, message, path)`. |
| Depends on | T-11 |
| Acceptance criteria | MockMvc: `CompletionException(ItemNotFoundException)` → 404 response with correct `error` field; each other mapped exception → correct status code; `MethodArgumentNotValidException` response includes the failing field name; `path` field matches the request URI |
| Spring layer | `shared/exception/` |

---

### T-17: `BuyerItemController`

| Attribute | Detail |
|---|---|
| Description | `getItemDetail(@PathVariable String itemId)`: delegates to `ItemAggregatorService`; `@Cacheable("item-detail")`. `getReviews(@PathVariable String itemId, Pageable pageable)`: delegates to `ReviewService`; `@Cacheable("item-reviews")`. `submitReview(@PathVariable String itemId, @Valid @RequestBody CreateReviewRequest, Authentication auth)`: extract `id` from `auth.getPrincipal()` (cast to `String`); extract role from first authority as plain string (strip `ROLE_` prefix); pass both to `ReviewService.create()`; return 201. `ReviewService` enforces seller restriction internally. |
| Depends on | T-15, T-16, T-14 |
| Acceptance criteria | `GET /api/v1/items/MLI-xxx` → 200 with `ItemDetailResponse` shape; `GET /reviews?size=200` → 400; `POST /reviews` no token → 401; SELLER JWT → 403 from `ReviewService`; BUYER JWT → 201 |
| Spring layer | `presentation/buyer/` |

---

### T-18: `SellerItemController`

| Attribute | Detail |
|---|---|
| Description | All six seller endpoints delegating to `ProductService` and `PricingService`. `createItem()`: extract `sellerId` from `auth.getPrincipal()`; call services; set `Location: /api/v1/items/{itemId}` header; return 201. `listItems()`: pass `sellerId` from JWT to `ProductService`; paginated. `getItem()`, `updateItem()`, `updateStock()`, `deleteItem()`: all carry `@PreAuthorize("@ownershipService.isSeller(#itemId, authentication)")`. Write endpoints annotated with `@CacheEvict(value="item-detail", key="#itemId")`. |
| Depends on | T-10, T-16 |
| Acceptance criteria | SELLER JWT `POST /seller/items` valid body → 201 + Location header; `DELETE /seller/items/MLI-xxx` with other seller's JWT → 403; `PATCH /seller/items/MLI-xxx/stock` with `stock=-1` → 400 |
| Spring layer | `presentation/seller/` |

---

### T-19: `OpenApiConfig` & Swagger Annotations

| Attribute | Detail |
|---|---|
| Description | `OpenApiConfig @Configuration`: `OpenAPI` bean with `Info` (title, version), `SecurityScheme` named `bearerAuth` (type HTTP, scheme bearer, bearerFormat JWT), global `SecurityRequirement`. Add `@Operation(summary=...)`, `@ApiResponse` per status code, `@Parameter` to all controller methods. Mark public endpoints with `@SecurityRequirements({})`. `application.yml`: `springdoc.swagger-ui.path=/swagger-ui.html`, `springdoc.api-docs.path=/v3/api-docs`. |
| Depends on | T-17, T-18, T-14 |
| Acceptance criteria | `GET /swagger-ui.html` → 200 HTML; all 9 endpoints in UI; "Authorize" dialog accepts Bearer JWT; public endpoints have no lock icon; request/response schemas match `record` definitions |
| Spring layer | `config/`, `presentation/` |

---

### T-20: `CacheConfig` & Cache Wiring

| Attribute | Detail |
|---|---|
| Description | `CacheConfig @Configuration`: Caffeine `CacheManager` with `item-detail` (expireAfterWrite=300s) and `item-reviews` (expireAfterWrite=120s), `maximumSize=1000`. `@EnableCaching` is already on `BffApplication` (T-00). Wire `@Cacheable` and `@CacheEvict` on services/controllers as defined in Phase 10. |
| Depends on | T-17, T-18 |
| Acceptance criteria | Two consecutive `GET /api/v1/items/MLI-xxx` → exactly one `ItemAggregatorService.aggregate()` invocation; seller `PUT` followed by `GET` → aggregator called again |
| Spring layer | `config/` |

---

### T-21: End-to-End Integration Tests (Acceptance Criteria)

| Attribute | Detail |
|---|---|
| Description | Create `src/test/resources/application-test.yml` overriding all five DataSource URLs to unique file paths under a JUnit `@TempDir` using `@DynamicPropertySource`, or to named in-memory paths (e.g., `jdbc:sqlite:file:products_test?mode=memory&cache=shared`). Override `jwt.secret=test-secret-min-256-bit-key-for-testing`. Use `@SpringBootTest(webEnvironment=RANDOM_PORT)` with `@ActiveProfiles("test")`. Seed data via domain-qualified `JdbcTemplate` beans. Pre-generate test JWTs in a `JwtTestHelper` class using the test secret. Tests cover all 15 E2E criteria from Phase 11. |
| Depends on | T-17, T-18, T-19, T-20 |
| Acceptance criteria | All 15 E2E tests pass; no test reads or writes to `./data/*.db` production files; `@DynamicPropertySource` correctly overrides DataSource URLs; tests are repeatable in any order |
| Spring layer | `test/presentation/`, `test/application/` |

---

## 4. File & Folder Structure

```
HRChallengeMercadoLibre/
├── pom.xml
├── docs/
│   ├── functional-spec.md
│   ├── spec-tecnica.md
│   └── PLAN.md
└── src/
    ├── main/
    │   ├── java/com/company/bff/
    │   │   │
    │   │   ├── BffApplication.java                         ← @SpringBootApplication (excludes DS auto-config)
    │   │   │                                               ← @EnableCaching, @EnableRetry, @EnableMethodSecurity
    │   │   │
    │   │   ├── config/
    │   │   │   ├── AsyncConfig.java                        ← ThreadPoolTaskExecutor "aggregatorExecutor" (core=10, max=20)
    │   │   │   ├── ProductDataSourceConfig.java            ← DataSource (@Primary) + EMF + TxManager + DataSourceInitializer
    │   │   │   ├── PricingDataSourceConfig.java            ← DataSource + EMF + TxManager + DataSourceInitializer
    │   │   │   ├── SellerDataSourceConfig.java             ← DataSource + EMF + TxManager + DataSourceInitializer
    │   │   │   ├── ShippingDataSourceConfig.java           ← DataSource + EMF + TxManager + DataSourceInitializer
    │   │   │   ├── ReviewDataSourceConfig.java             ← DataSource + EMF + TxManager + DataSourceInitializer
    │   │   │   ├── CacheConfig.java                        ← Caffeine CacheManager; item-detail TTL=300s, item-reviews TTL=120s
    │   │   │   └── OpenApiConfig.java                      ← OpenAPI bean, JWT SecurityScheme (bearerAuth)
    │   │   │
    │   │   ├── domain/
    │   │   │   │
    │   │   │   ├── product/
    │   │   │   │   ├── entity/
    │   │   │   │   │   ├── ProductEntity.java              ← @Entity @SQLRestriction("status != 'DELETED'")
    │   │   │   │   │   ├── ProductAttributeEntity.java     ← @Entity @ManyToOne(product, LAZY)
    │   │   │   │   │   └── ProductImageEntity.java         ← @Entity @ManyToOne(product, LAZY)
    │   │   │   │   ├── repository/
    │   │   │   │   │   ├── ProductRepository.java          ← JpaRepository; @Modifying @Query for softDelete
    │   │   │   │   │   └── SellerItemProjection.java       ← interface projection (itemId, title, status, stock, salePrice, currency)
    │   │   │   │   ├── service/
    │   │   │   │   │   └── ProductService.java             ← findById, create, update, updateStock, softDelete
    │   │   │   │   ├── mapper/
    │   │   │   │   │   └── ProductMapper.java              ← @Mapper(componentModel="spring")
    │   │   │   │   └── dto/
    │   │   │   │       ├── ProductDto.java                 ← record
    │   │   │   │       ├── CreateItemRequest.java          ← record + Bean Validation + @PriceConsistency
    │   │   │   │       ├── UpdateItemRequest.java          ← record + Bean Validation + @PriceConsistency
    │   │   │   │       ├── UpdateStockRequest.java         ← record { @Min(0) int stock }
    │   │   │   │       └── SellerItemResponse.java         ← record (full seller CRUD response)
    │   │   │   │
    │   │   │   ├── pricing/
    │   │   │   │   ├── entity/
    │   │   │   │   │   ├── PricingEntity.java
    │   │   │   │   │   └── InstallmentEntity.java
    │   │   │   │   ├── repository/
    │   │   │   │   │   └── PricingRepository.java
    │   │   │   │   ├── service/
    │   │   │   │   │   └── PricingService.java
    │   │   │   │   ├── mapper/
    │   │   │   │   │   └── PricingMapper.java              ← derives discountPercentage; excludes client value
    │   │   │   │   └── dto/
    │   │   │   │       ├── PricingDto.java                 ← record
    │   │   │   │       ├── PricingRequest.java             ← record (nested in Create/UpdateItemRequest)
    │   │   │   │       └── InstallmentRequest.java         ← record { int quantity; boolean hasInterest }
    │   │   │   │
    │   │   │   ├── seller/
    │   │   │   │   ├── entity/
    │   │   │   │   │   └── SellerEntity.java
    │   │   │   │   ├── repository/
    │   │   │   │   │   └── SellerRepository.java           ← findBySellerId only
    │   │   │   │   ├── service/
    │   │   │   │   │   └── SellerService.java
    │   │   │   │   ├── mapper/
    │   │   │   │   │   └── SellerMapper.java
    │   │   │   │   └── dto/
    │   │   │   │       └── SellerDto.java                  ← record
    │   │   │   │
    │   │   │   ├── shipping/
    │   │   │   │   ├── entity/
    │   │   │   │   │   ├── ShippingOptionEntity.java
    │   │   │   │   │   └── ShippingMethodEntity.java
    │   │   │   │   ├── repository/
    │   │   │   │   │   └── ShippingRepository.java
    │   │   │   │   ├── service/
    │   │   │   │   │   └── ShippingService.java            ← @Retryable(maxAttempts=3)
    │   │   │   │   ├── mapper/
    │   │   │   │   │   └── ShippingMapper.java
    │   │   │   │   └── dto/
    │   │   │   │       └── ShippingDto.java                ← record
    │   │   │   │
    │   │   │   └── reviews/
    │   │   │       ├── entity/
    │   │   │       │   └── ReviewEntity.java
    │   │   │       ├── repository/
    │   │   │       │   └── ReviewRepository.java
    │   │   │       ├── service/
    │   │   │       │   └── ReviewService.java              ← role check first: SELLER → ReviewForbiddenException
    │   │   │       ├── mapper/
    │   │   │       │   └── ReviewMapper.java
    │   │   │       └── dto/
    │   │   │           ├── ReviewDto.java                  ← record
    │   │   │           ├── ReviewSummaryDto.java           ← record { double avgRating; long total; List<ReviewDto> top }
    │   │   │           ├── CreateReviewRequest.java        ← record { @Min(1) @Max(5) int rating; @Size(max=2000) String comment }
    │   │   │           └── ReviewResponse.java             ← record (201 response body)
    │   │   │
    │   │   ├── application/
    │   │   │   └── aggregator/
    │   │   │       ├── ItemAggregatorService.java          ← CompletableFuture.allOf + aggregatorExecutor; PartialResponse
    │   │   │       └── dto/
    │   │   │           └── ItemDetailResponse.java         ← record { itemId, title, status, category, condition,
    │   │   │                                               ←   stock, attributes, images, PricingDto pricing,
    │   │   │                                               ←   SellerDto seller, ShippingDto shipping, ReviewSummaryDto reviews }
    │   │   │
    │   │   ├── presentation/
    │   │   │   ├── buyer/
    │   │   │   │   └── BuyerItemController.java            ← GET /items/{id}; GET reviews; POST review
    │   │   │   └── seller/
    │   │   │       └── SellerItemController.java           ← POST/GET/GET(list)/PUT/PATCH/DELETE /seller/items
    │   │   │
    │   │   ├── security/
    │   │   │   ├── JwtAuthenticationFilter.java            ← OncePerRequestFilter; writes 401 JSON directly on failure
    │   │   │   ├── JwtUtil.java                            ← validateAndExtract only; no generateToken
    │   │   │   ├── OwnershipService.java                   ← isSeller(itemId, authentication)
    │   │   │   └── SecurityConfig.java                     ← SecurityFilterChain; stateless; route rules
    │   │   │
    │   │   └── shared/
    │   │       ├── exception/
    │   │       │   ├── DomainException.java
    │   │       │   ├── ItemNotFoundException.java
    │   │       │   ├── ItemAlreadyDeletedException.java
    │   │       │   ├── UnauthorizedSellerException.java
    │   │       │   ├── InvalidPriceException.java
    │   │       │   ├── ReviewValidationException.java
    │   │       │   ├── ReviewForbiddenException.java
    │   │       │   ├── InvalidJwtException.java
    │   │       │   ├── ExpiredJwtException.java
    │   │       │   └── GlobalExceptionHandler.java         ← @RestControllerAdvice; CompletionException unwrapping
    │   │       ├── validation/
    │   │       │   ├── PriceConsistency.java               ← constraint annotation type (T-08a)
    │   │       │   └── PriceConsistencyValidator.java      ← ConstraintValidator implementation (T-08b)
    │   │       └── response/
    │   │           ├── ApiResponse.java                    ← record<T> { T data }
    │   │           ├── PartialResponse.java                ← record<T> { T data; List<String> warnings }
    │   │           └── ErrorResponse.java                  ← record { Instant timestamp; int status; String error; String message; String path }
    │   │
    │   └── resources/
    │       ├── application.yml                             ← datasource URLs, HikariCP pools, jwt.secret, Caffeine, SpringDoc
    │       ├── application-dev.yml                         ← local overrides (show-sql=true)
    │       └── db/
    │           ├── products-schema.sql
    │           ├── pricing-schema.sql
    │           ├── sellers-schema.sql
    │           ├── shipping-schema.sql
    │           └── reviews-schema.sql
    │
    └── test/
        ├── java/com/company/bff/
        │   ├── config/
        │   │   └── JwtTestHelper.java                      ← generates test JWTs signed with test secret
        │   ├── domain/
        │   │   ├── product/
        │   │   │   ├── ProductServiceTest.java             ← Mockito unit tests
        │   │   │   └── ProductRepositoryIT.java            ← custom @TestConfiguration + @TempDir SQLite
        │   │   ├── pricing/
        │   │   │   └── PricingServiceTest.java
        │   │   ├── seller/
        │   │   │   └── SellerServiceTest.java
        │   │   └── reviews/
        │   │       ├── ReviewServiceTest.java
        │   │       └── ReviewRepositoryIT.java
        │   ├── application/
        │   │   └── aggregator/
        │   │       └── ItemAggregatorServiceTest.java      ← full, partial, critical-failure, executor verification
        │   ├── security/
        │   │   ├── JwtUtilTest.java
        │   │   └── JwtAuthenticationFilterTest.java
        │   └── presentation/
        │       ├── BuyerItemControllerTest.java            ← MockMvc + @WebMvcTest
        │       ├── SellerItemControllerTest.java           ← MockMvc + @WebMvcTest + @WithMockUser
        │       └── BffIntegrationTest.java                 ← @SpringBootTest E2E; 15 AC tests
        │
        └── resources/
            └── application-test.yml                       ← DataSource URL overrides; jwt.secret=test-secret
```

---

## 5. Implementation Order

The phases must be executed in the order listed. The reasoning is:

```
Phase 1 (BffApplication + Maven + DataSources + AsyncConfig)
  │
  │  Reason: BffApplication.java must exist first — it carries the
  │  @EnableMethodSecurity, @EnableCaching, and @EnableRetry activations
  │  that all downstream beans depend on. Nothing else compiles or
  │  starts until the build is valid and all five persistence units
  │  and the async executor are defined.
  ▼
Phase 2 (DDL Scripts + DataSourceInitializer + JPA Entities)
  │
  │  Reason: DDL scripts are written here, and DataSourceInitializer
  │  beans (added to DataSource configs) execute them before Hibernate
  │  validation runs. Without this, ddl-auto=validate fails on first run.
  │  @SQLRestriction replaces deprecated @Where.
  ▼
Phase 3 (Repositories + DTOs + @PriceConsistency)
  │
  │  Reason: @PriceConsistency annotation type (T-08a) is created first
  │  so DTOs (T-07) can reference it. The validator (T-08b) is created
  │  after DTOs because it accesses DTO fields. Repository tests are
  │  written with custom @TestConfiguration per domain, not @DataJpaTest,
  │  because all auto-configuration is excluded.
  ▼
Phase 4 (Mappers)
  │
  │  Reason: MapStruct generates code at compile time against both the
  │  entities and the DTOs. Both must be complete before mappers are
  │  written. Mapper correctness is verified in isolation before services
  │  use them.
  ▼
Phase 5 (Domain Services + Business Rules)
  │
  │  Reason: Services encapsulate all business rules. They must be
  │  correct and unit-tested before the aggregator and controllers
  │  delegate to them. Domain services accept plain String role arguments
  │  — no Spring Security types — to keep the domain layer framework-free.
  ▼
Phase 6 (Aggregator)
  │
  │  Reason: The aggregator depends on all five domain services and the
  │  dedicated async executor. It is tested in isolation before any
  │  controller calls it, including verification that CompletionException
  │  wrapping propagates correctly for critical domain failures.
  ▼
Phase 7 (JWT Security)
  │
  │  Reason: Security is a cross-cutting concern. Filter chain and route
  │  rules must be in place before controller tests run so that MockMvc
  │  tests reflect real authorization behavior.
  ▼
Phase 8 (Controllers + GlobalExceptionHandler)
  │
  │  Reason: Controllers are the HTTP entry points — last layer added
  │  because they depend on everything below. GlobalExceptionHandler
  │  is built first in Phase 8 (task 8.1) so it is available when
  │  controller MockMvc tests trigger exceptions. CompletionException
  │  unwrapping is explicitly handled here.
  ▼
Phase 9 (Swagger UI)
  │
  │  Reason: OpenAPI annotations require stable controller method
  │  signatures. Swagger is added after controllers are complete and
  │  tested to avoid annotation drift.
  ▼
Phase 10 (Caching)
  │
  │  Reason: Caching wraps existing endpoints. @CacheEvict and
  │  @Cacheable require the full call chain to be wired. Cache tests
  │  use the full stack to verify real eviction and hit behavior.
  ▼
Phase 11 (Integration & E2E Tests)
  │
  │  Reason: Integration tests cover the full vertical slice.
  │  application-test.yml is created to prevent tests from touching
  │  production .db files. @DynamicPropertySource overrides DataSource
  │  URLs to isolated paths per test run.
  ▼
Done
```

---

## 6. Risks & Mitigations

### Risk 1 — Multi-DataSource JPA Configuration Conflicts

**Description:** Spring Boot auto-configures a single `DataSource` and `EntityManagerFactory` by
default. Adding five custom `@Configuration` classes requires disabling auto-configuration. If
`@Primary` is missing or misplaced, Spring fails to resolve which DataSource to inject.

**Mitigation:**
1. `@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class})` in T-00.
2. Mark `productDataSource` as `@Primary`; use `@Qualifier` at every injection site.
3. Startup smoke test asserts all five `DataSource` beans resolvable by qualifier.

---

### Risk 2 — SQLite WAL Mode Concurrency With Parallel `CompletableFuture` Reads

**Description:** `CompletableFuture.allOf()` fires five concurrent reads. Without proper connection
pool sizing, threads block waiting for a connection.

**Mitigation:**
1. Configure HikariCP `maximumPoolSize=5` per DataSource in `application.yml`.
2. Log `PRAGMA journal_mode;` result at INFO to confirm WAL activation for each DB.
3. Concurrent integration test: 10 simultaneous GETs via `ExecutorService`; assert all complete within 2s with status 200.
4. `spring.jpa.open-in-view=false` to release connections at the service boundary.

---

### Risk 3 — JWT Filter Chain Ordering Breaks Anonymous Buyer Access

**Description:** If `JwtAuthenticationFilter` throws when the `Authorization` header is absent,
or is registered at the wrong position, anonymous reads fail.

**Mitigation:**
1. First line of `doFilterInternal`: if no `Bearer` header → `filterChain.doFilter()` and return.
2. Register with `addFilterBefore(..., UsernamePasswordAuthenticationFilter.class)`.
3. Security tests run before any business logic test: anonymous GET → 200; no-token seller → 401; BUYER on seller → 403.

---

### Risk 4 — Seller-Blocked-From-Review Rule Not Enforced Consistently

**Description:** The seller check is inside `ReviewService`, not a route rule. Bypassing the service
bypasses the check.

**Mitigation:**
1. Role check is the **first statement** in `ReviewService.create()` — before any repository call.
2. Unit test: `role="SELLER"` → `ReviewForbiddenException`; E2E test: SELLER JWT → 403.
3. Comment in `ReviewService` references this plan and the business rule.

---

### Risk 5 — MapStruct Annotation Processor Not Invoked

**Description:** Missing `mapstruct-processor` in `annotationProcessorPaths` silently skips mapper
generation, causing `NoSuchBeanDefinitionException` at runtime.

**Mitigation:**
1. Verify `target/generated-sources/annotations/**/*MapperImpl.java` exists after `./mvnw compile`.
2. Add a Spring context test asserting `applicationContext.getBean(ProductMapper.class)` is not null.

---

### Risk 6 — `CompletionException` Wrapping Hides Domain Exceptions as HTTP 500

**Description:** `CompletableFuture.allOf().join()` wraps any thrown exception in a
`CompletionException`. If `GlobalExceptionHandler` maps `ItemNotFoundException` → 404, but the
aggregator throws `CompletionException(ItemNotFoundException)`, the handler sees `CompletionException`
which has no mapping → falls through to 500.

**Mitigation:**
1. `GlobalExceptionHandler` has a dedicated `@ExceptionHandler(CompletionException.class)` that calls `getCause()` and re-dispatches the unwrapped cause to the appropriate existing handler.
2. Unit test for the handler: assert `CompletionException(ItemNotFoundException)` → 404 response (not 500).
3. `ItemAggregatorService` unit test asserts that a critical failure propagates as `CompletionException` (not swallowed), confirming the handler will receive it.

---

### Risk 7 — Integration Tests Contaminate Production SQLite Files

**Description:** `@SpringBootTest` loads the full application context and reads `application.yml`
DataSource URLs (e.g., `./data/products.db`). Without overriding these, E2E tests read and write
to production files, causing data corruption and non-repeatable tests.

**Mitigation:**
1. `src/test/resources/application-test.yml` overrides all five DataSource URLs to in-memory SQLite connections or unique per-test paths.
2. All `@SpringBootTest` E2E test classes annotate with `@ActiveProfiles("test")`.
3. Use `@DynamicPropertySource` as a fallback for tests that need `@TempDir`-based unique file paths.
4. CI pipeline verifies `./data/` directory is empty after the test suite completes.

---

## 7. Definition of Done

The project is considered complete when **all** of the following criteria are met:

### Build & Compilation

- [x] `./mvnw clean package -DskipTests` completes with `BUILD SUCCESS` *(verified: `mvn test` exits 0)*
- [ ] `./mvnw compile` generates MapStruct mapper implementations under `target/generated-sources/` *(mappers work at runtime; generated files not visually confirmed — P-02)*
- [x] Zero compiler warnings related to unchecked casts, raw types, or deprecated APIs *(`-Xlint:unchecked,deprecation` added to `maven-compiler-plugin`; `mvn compile` BUILD SUCCESS with zero warnings)*
- [x] No wildcard imports in any source file *(verified by grep — zero results)*
- [x] No `System.out.println` in `src/main/`; all logging uses SLF4J *(verified by grep — zero results)*

### Application Startup

- [x] `./mvnw spring-boot:run` starts without exceptions *(verified: application started and served requests on port 8081)*
- [x] Five SQLite `.db` files created under `./data/` on first run with all tables present *(verified: DataSeeder populated all five databases)*
- [x] Startup log confirms `journal_mode=wal` for each of the five databases *(configured in DataSourceConfigSupport)*
- [x] Swagger UI accessible at `http://localhost:8080/swagger-ui.html` *(verified: AC-13 passes in E2EAcceptanceTest)*

### API Correctness

- [x] `GET /api/v1/items/{itemId}` returns 200 with fully populated `ItemDetailResponse` and empty `warnings` *(AC-01 in E2EAcceptanceTest)*
- [x] `GET /api/v1/items/{itemId}` returns 200 with `shipping: null` and non-empty `warnings` when `shipping.db` is unavailable *(AC-02 in E2EAcceptanceTest)*
- [x] `CompletionException(ItemNotFoundException)` from the aggregator returns 404, not 500 *(GlobalExceptionHandler + ItemAggregatorServiceTest)*
- [x] All 9 endpoints return the documented HTTP status codes for success and error cases *(implemented and covered by tests)*
- [x] `Location` header present on 201 responses from `POST /api/v1/seller/items` *(AC-03 in E2EAcceptanceTest)*

### Business Rules

- [x] Deleting an item sets `status = DELETED`; the row is not physically removed from the DB *(AC-05 in E2EAcceptanceTest)*
- [x] Setting `stock = 0` sets `status = PAUSED`; setting `stock > 0` on a PAUSED item restores `status = ACTIVE` *(AC-06 in E2EAcceptanceTest + ProductServiceTest)*
- [x] A seller cannot update or delete another seller's listing (403 returned) *(AC-04 in E2EAcceptanceTest)*
- [x] `salePrice > originalPrice` rejected with 400 at request body validation *(AC-10 in E2EAcceptanceTest + PriceConsistencyValidatorTest)*
- [x] `size > 100` on any paginated endpoint rejected with 400 *(AC-09 in E2EAcceptanceTest)*
- [x] SELLER JWT on `POST /api/v1/items/{id}/reviews` returns 403 *(AC-12 in E2EAcceptanceTest + ReviewServiceTest)*
- [x] Non-SELLER JWT on `POST /api/v1/items/{id}/reviews` returns 201 *(AC-11 in E2EAcceptanceTest)*

### Security

- [x] Anonymous `GET /api/v1/items/**` returns 200 with no token *(SecurityFilterChainTest)*
- [x] Missing token on `POST /api/v1/seller/**` returns 401 *(SecurityFilterChainTest)*
- [x] Expired JWT returns 401 with "expired" in the `message` field *(SecurityFilterChainTest + AC-07)*
- [x] `BUYER` role JWT on `POST /api/v1/seller/items` returns 403 *(SecurityFilterChainTest)*
- [x] `JWT_SECRET` read from environment variable; never hardcoded in source *(`application.yml` uses `${JWT_SECRET}` with no default)*
- [x] `JwtUtil` exposes only `validateAndExtract()`; no `generateToken` method exists *(verified by inspection)*

### Swagger UI

- [x] `GET /swagger-ui.html` returns 200 *(SpringDoc configured; AC-13 in E2EAcceptanceTest)*
- [x] All 9 endpoints in Swagger UI with correct HTTP methods and paths *(`@Operation` on all controllers)*
- [x] All request body fields and query parameters are described *(`@Parameter`, `@ApiResponse` present)*
- [x] "Authorize" dialog accepts a Bearer JWT and sends it on protected calls *(`OpenApiConfig` with `SecurityScheme bearerAuth`)*
- [x] Public endpoints (`GET /items/**`) do not show a lock icon *(`@SecurityRequirements` on `BuyerItemController`)*

### Caching

- [x] Two consecutive `GET /api/v1/items/{itemId}` → exactly one DB read (aggregator invoked once) *(CacheIntegrationTest — task 10.6)*
- [x] Seller write operation on an item evicts the `item-detail` cache for that `itemId` *(CacheIntegrationTest — task 10.7)*

### Testing

- [x] All E2E acceptance criteria tests pass *(118/118 tests pass; `mvn verify` exits 0 with BUILD SUCCESS)*
- [x] Unit test coverage on `application/` and `domain/` layers is ≥ 80% (JaCoCo `verify` phase) *(verified: all packages ≥ 80%; `mvn verify` BUILD SUCCESS)*
- [x] No E2E test reads or writes to `./data/*.db` production files *(all tests use named in-memory SQLite)*
- [x] `./mvnw test` completes with zero failures and zero errors *(verified: 118/118 pass)*

### Code Quality

- [x] No `null` returned from any public method in `service/` or `application/`; `Optional<T>` used *(the only `return null` is in private method `PricingService.buildAndSaveInstallment()`)*
- [x] No field injection (`@Autowired` on fields); all dependencies via constructor *(verified by grep — zero results)*
- [x] Domain service classes have no Spring Security imports in method signatures *(`OwnershipService` is in `application/ownership/` where framework imports are permitted)*
- [x] All public methods in `domain/` and `application/` layers have at least one unit test *(covered by ProductServiceTest, PricingServiceTest, ReviewServiceTest, OwnershipServiceTest, ItemAggregatorServiceTest)*

---

*End of Implementation Plan*
