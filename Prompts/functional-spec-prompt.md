## PROMPT

You are a senior Java software architect. Write a detailed `functional-spec.md` for an
**Item Detail Page Aggregation API** — a BFF service for an e-commerce product detail
page inspired by MercadoLibre, built with **Java 17+, Spring Boot 3.x, and embedded SQLite databases**.

The Item Detail Page Aggregation API is a Backend-for-Frontend (BFF) that serves two consumer
modes from a single deployable process. In **buyer mode** it returns a fully composed, read-only
product detail page response by joining data across five embedded SQLite databases (products,
pricing, sellers, shipping, reviews), and allows authenticated buyers to submit reviews for
products they have viewed. In **seller mode** it exposes authenticated full-CRUD endpoints so that
sellers can create, update, and delete their own listings without leaving the BFF boundary.


---

## System Context

Instead of external microservices, all domains (product, pricing, seller, shipping,
and reviews) are backed by **embedded SQLite databases** accessed via **Spring Data JPA
with the Xerial SQLite JDBC driver**. The BFF is a single deployable Spring Boot JAR.

Each domain has its own SQLite file:
- `products.db` — product catalog, attributes, images
- `pricing.db` — price, discounts, installments
- `sellers.db` — seller profile, reputation, metrics
- `shipping.db` — available methods, estimated delivery, cost
- `reviews.db` — ratings, comments, buyer metadata

---

## Tech Stack

- **Runtime:** Java 17+
- **Framework:** Spring Boot 3.x
- **Persistence:** Spring Data JPA + Hibernate + Xerial SQLite JDBC (`sqlite-jdbc`)
- **Security:** Spring Security + JWT (JJWT library)
- **Validation:** Jakarta Bean Validation (`@Valid`, `@NotNull`, `@Size`, etc.)
- **Mapping:** MapStruct for entity ↔ DTO mapping
- **Testing:** JUnit 5 + Mockito + MockMvc + Testcontainers (SQLite file per test)
- **Documentation:** SpringDoc OpenAPI 3 (Swagger UI)
- **Build:** Maven or Gradle

---

## Scope

Cover two consumer modes:
1. **Buyer view** — aggregated read-only response for the product detail page
2. **Seller view** — full CRUD to create, read, update, and delete their own listings

---

## Required Sections

### 1. Executive Summary
- Purpose of the BFF
- Business value
- Target consumers (buyer frontend, seller dashboard)

### 2. Architecture Overview
- ASCII or Mermaid diagram showing:
  - Spring Boot BFF ↔ 5 SQLite DBs
  - Spring Security filter chain (JWT)
  - Service layer orchestrating domain services
  - MapStruct mappers between entities and DTOs
- Describe the multi-DataSource Spring Boot configuration for 5 SQLite files

### 3. Actors & Roles
- **Anonymous Buyer** — unauthenticated, read-only access
- **Authenticated Seller** — JWT bearer token, CRUD on own listings only
- **BFF Application** — Spring Boot orchestrator
- **Embedded SQLite DBs** — one per domain, accessed via JPA repositories

### 4. Use Cases
Provide a table with columns: Actor | Action | Precondition | Expected Result | Spring Layer

Cover at minimum:
- Buyer fetches full product detail page (aggregated)
- Buyer views paginated reviews
- Seller creates a new listing
- Seller updates price/stock of their listing
- Seller deletes their listing
- Seller reads their own listing details

### 5. Endpoint Specification

For each endpoint provide:
- HTTP method and path
- Spring Controller class and method name
- Request headers (including `Authorization: Bearer <token>` where required)
- Request body (JSON schema with realistic field examples as Java record or DTO)
- Response body (JSON schema with realistic field examples)
- HTTP status codes (200, 201, 400, 401, 403, 404, 409, 500)
- Which SQLite DB(s) are read/written
- Which JPA Repository interfaces are involved

```

### 6. Business Rules

Cover:
- Ownership enforcement: sellers can only modify their own listings (validated in `@Service` layer)
- Stock must be >= 0; price must be > 0 (Bean Validation + domain rules)
- Soft delete: listings are marked `status = DELETED`, never hard-deleted
- A listing with `stock = 0` is automatically set to `status = PAUSED`
- JWT claims must include `sellerId` and `role`; validated by Spring Security filter
- Aggregated buyer response must succeed even if non-critical domains (shipping, reviews) fail (partial response pattern)
- Pagination: default page size = 20, max = 100

### 7. Error Handling

Cover:
- Global exception handler using `@RestControllerAdvice`
- Custom exception classes per domain (e.g., `ItemNotFoundException`, `UnauthorizedSellerException`)
- Standard error response body:
  ```json
  {
    "timestamp": "2025-03-09T10:00:00Z",
    "status": 404,
    "error": "NOT_FOUND",
    "message": "Item with id 'MLI-0042' not found",
    "path": "/api/v1/items/MLI-0042"
  }
  ```
- SQLite DB failure strategy: which domains are critical (product, pricing) vs. non-critical (shipping, reviews)
- Partial response envelope when non-critical domains fail:
  ```json
  {
    "data": { ... },
    "warnings": ["shipping data unavailable", "reviews temporarily unavailable"]
  }
  ```
- Circuit breaker pattern using Spring Retry or Resilience4j for DB access

### 8. Authentication & Authorization

Cover:
- `POST /api/v1/auth/login` issues a JWT (signed with HS256, expiry: 90 days)
- JWT payload: `{ "sub": "seller@email.com", "sellerId": "SLR-001", "role": "SELLER", "iat": ..., "exp": ... }`
- Spring Security filter chain: `JwtAuthenticationFilter extends OncePerRequestFilter`
- Public routes (permit all): `GET /api/v1/items/**`, `POST /api/v1/auth/login`
- Protected routes (ROLE_SELLER): `POST/PUT/PATCH/DELETE /api/v1/seller/**`
- `@PreAuthorize("@ownershipService.isSeller(#itemId, authentication)")` for ownership checks

### 9. Performance

Cover:
- Spring Cache (`@Cacheable`) with Caffeine for buyer aggregated responses (TTL: 5 min)
- SQLite WAL mode enabled for concurrent reads (`PRAGMA journal_mode=WAL`)
- JPA query optimization: use `@Query` projections instead of full entity fetch where possible
- `Spring Data Pageable` for all list endpoints
- Response compression (gzip) via Spring Boot `server.compression.enabled=true`
- Index recommendations per SQLite DB (e.g., `idx_items_seller_id`, `idx_reviews_item_id`)
- Async aggregation for buyer view using `CompletableFuture.allOf()` across domain services

### 10. Project Structure

Provide the recommended Maven/Gradle folder structure following DDD layers:

```
src/main/java/com/company/bff/
├── config/              # DataSource configs (one @Configuration per SQLite DB), Security, Cache
├── domain/
│   ├── product/
│   │   ├── entity/      # JPA @Entity classes
│   │   ├── repository/  # Spring Data JPA interfaces
│   │   ├── service/     # Domain service
│   │   └── dto/         # Request/Response records (Java record)
│   ├── pricing/
│   ├── seller/
│   ├── shipping/
│   └── reviews/
├── application/
│   └── aggregator/      # ItemAggregatorService (orchestrates domain services)
├── presentation/
│   ├── buyer/           # BuyerItemController
│   └── seller/          # SellerItemController
├── security/            # JwtFilter, JwtUtil, SecurityConfig
└── shared/
    ├── exception/        # GlobalExceptionHandler, custom exceptions
    └── response/         # ApiResponse<T>, PartialResponse<T>, ErrorResponse
```

### 11. Acceptance Criteria

Provide verifiable BDD-style acceptance criteria per feature:

```
GIVEN / WHEN / THEN format
```

Cover:
- Buyer successfully retrieves aggregated item detail
- Buyer receives partial response when shipping DB is unavailable
- Authenticated seller creates a listing and receives 201 with itemId
- Seller cannot update another seller's listing (403)
- Deleting an item sets status = DELETED, GET returns 404
- Stock update to 0 triggers status = PAUSED
- JWT expired returns 401 with descriptive error message
- Paginated review response respects page/size params and returns correct total count

---

## Output Instructions

- Output must be a single complete `functional-spec.md` file
- Use Markdown with clear section headers
- All JSON examples must use realistic, MercadoLibre-style data (e.g., `"itemId": "MLI-750925654"`)
- All Java class/interface names must follow PascalCase and match the project structure above
- Mermaid diagrams must be valid and renderable in GitHub
- The document must be immediately usable by a Java development team to start implementation
