# Functional Specification — Item Detail Page Aggregation API (BFF)

**Version:** 1.0.0
**Date:** 2025-03-09
**Status:** Draft
**Author:** Architecture Team

---

## Table of Contents

1. [Executive Summary](#1-executive-summary)
2. [Architecture Overview](#2-architecture-overview)
3. [Actors & Roles](#3-actors--roles)
4. [Use Cases](#4-use-cases)
5. [Endpoint Specification](#5-endpoint-specification)
6. [Business Rules](#6-business-rules)
7. [Error Handling](#7-error-handling)
8. [Authentication & Authorization](#8-authentication--authorization)
9. [Performance](#9-performance)
10. [Project Structure](#10-project-structure)
11. [Acceptance Criteria](#11-acceptance-criteria)

---

## 1. Executive Summary

### Purpose

The **Item Detail Page Aggregation API** is a Backend-for-Frontend (BFF) service that acts as the
single integration point between client applications and the five domain data stores that compose
a product detail page. Rather than requiring clients to perform multiple round-trips or understand
the internal domain boundaries, this BFF aggregates data from products, pricing, sellers,
shipping, and reviews into a single, purpose-built response tailored to each consumer.

The service is deployed as a single self-contained Spring Boot JAR. All data persistence is handled
via embedded SQLite databases — one per domain — accessed through Spring Data JPA with the Xerial
SQLite JDBC driver. There are no external microservices, message brokers, or remote databases in
scope. The entire system runs in a single JVM process.

### Business Value

| Value Driver | Description |
|---|---|
| Reduced client complexity | Clients fetch one endpoint instead of orchestrating five independent calls |
| Faster time-to-market | Seller CRUD lives inside the BFF boundary; no separate listing service needed |
| Resilience by design | Non-critical domains (shipping, reviews) degrade gracefully; buyers always see a product |
| Self-contained deployment | Single JAR with zero external infrastructure — ideal for demos, staging, and embedded environments |
| Security at the boundary | JWT validation and ownership enforcement happen in one place, not distributed across services |

### Target Consumers

- **Buyer Frontend** — A product detail page (web or mobile) that needs a complete, ready-to-render
  response in a single HTTP call. Unauthenticated access is supported for anonymous browsing.
- **Seller Dashboard** — An authenticated management UI where sellers create, edit, and remove their
  own product listings. All mutations are scoped to the authenticated seller's identity via JWT claims.

---

## 2. Architecture Overview

### System Diagram

```mermaid
graph TB
    subgraph Clients
        BF[Buyer Frontend<br/>Anonymous / Authenticated]
        SD[Seller Dashboard<br/>JWT Bearer Token]
    end

    subgraph BFF["Spring Boot BFF — Single JAR"]
        direction TB

        subgraph Security["Spring Security Filter Chain"]
            JF[JwtAuthenticationFilter<br/>OncePerRequestFilter]
            SC[SecurityConfig<br/>Route Permit Rules]
        end

        subgraph Presentation["presentation/"]
            BC[BuyerItemController]
            SLC[SellerItemController]
            AC[AuthController]
        end

        subgraph Application["application/"]
            AGG[ItemAggregatorService<br/>CompletableFuture.allOf]
        end

        subgraph Domain["domain/"]
            PS[ProductService]
            PRS[PricingService]
            SS[SellerService]
            SHS[ShippingService]
            RS[ReviewService]
        end

        subgraph Mappers["MapStruct Mappers"]
            PM[ProductMapper]
            PRM[PricingMapper]
            SM[SellerMapper]
            SHM[ShippingMapper]
            RM[ReviewMapper]
        end

        subgraph Repos["Spring Data JPA Repositories"]
            PR[ProductRepository]
            PRR[PricingRepository]
            SR[SellerRepository]
            SHR[ShippingRepository]
            RR[ReviewRepository]
        end
    end

    subgraph Databases["Embedded SQLite Databases"]
        PDB[(products.db)]
        PRDB[(pricing.db)]
        SLDB[(sellers.db)]
        SHDB[(shipping.db)]
        RDB[(reviews.db)]
    end

    BF -->|HTTP GET| JF
    SD -->|HTTP POST/PUT/PATCH/DELETE + Bearer| JF
    JF --> SC
    SC --> BC
    SC --> SLC
    SC --> AC
    BC --> AGG
    SLC --> PS
    SLC --> PRS
    AGG --> PS
    AGG --> PRS
    AGG --> SS
    AGG --> SHS
    AGG --> RS
    PS --> PM --> PR --> PDB
    PRS --> PRM --> PRR --> PRDB
    SS --> SM --> SR --> SLDB
    SHS --> SHM --> SHR --> SHDB
    RS --> RM --> RR --> RDB
```

### Multi-DataSource Configuration

Each SQLite file is registered as a separate `DataSource` bean in Spring Boot. Because Hibernate
does not support multiple persistence units from a single `application.yml` block, each domain
gets its own `@Configuration` class that declares its own `DataSource`, `EntityManagerFactory`,
and `TransactionManager` beans.

```
config/
├── ProductDataSourceConfig.java      # DataSource → products.db
├── PricingDataSourceConfig.java      # DataSource → pricing.db
├── SellerDataSourceConfig.java       # DataSource → sellers.db
├── ShippingDataSourceConfig.java     # DataSource → shipping.db
└── ReviewDataSourceConfig.java       # DataSource → reviews.db
```

Each config class follows this pattern:

```java
@Configuration
@EnableJpaRepositories(
    basePackages = "com.company.bff.domain.product.repository",
    entityManagerFactoryRef = "productEntityManagerFactory",
    transactionManagerRef = "productTransactionManager"
)
public class ProductDataSourceConfig {

    @Bean
    @ConfigurationProperties("spring.datasource.product")
    public DataSource productDataSource() {
        return DataSourceBuilder.create()
            .driverClassName("org.sqlite.JDBC")
            .url("jdbc:sqlite:./data/products.db")
            .build();
    }

    @Bean
    public LocalContainerEntityManagerFactoryBean productEntityManagerFactory(
            @Qualifier("productDataSource") DataSource dataSource) {
        // ... Hibernate + SQLite dialect configuration
    }

    @Bean
    public PlatformTransactionManager productTransactionManager(
            @Qualifier("productEntityManagerFactory") EntityManagerFactory emf) {
        return new JpaTransactionManager(emf);
    }
}
```

WAL mode is enabled at startup via a `@PostConstruct` PRAGMA execution on each `DataSource`.

---

## 3. Actors & Roles

| Actor | Authentication | Permissions | Spring Role |
|---|---|---|---|
| **Anonymous Buyer** | None | `GET /api/v1/items/**` — read product detail and paginated reviews | `ROLE_ANONYMOUS` (permitAll) |
| **Authenticated Buyer** | JWT with `role: BUYER` | All anonymous permissions + `POST /api/v1/items/{itemId}/reviews` | `ROLE_BUYER` |
| **Authenticated Seller** | JWT with `role: SELLER` + `sellerId` claim | Full CRUD on own listings via `/api/v1/seller/**` | `ROLE_SELLER` |
| **BFF Application** | N/A — internal orchestrator | Aggregates responses across all five domain services | Internal |
| **Embedded SQLite DBs** | N/A — file-system access | One DB per domain; accessed exclusively via JPA repositories | Internal |

### Role Escalation Rules

- A `SELLER` token also grants read access to all buyer endpoints.
- A `BUYER` token cannot access any `/api/v1/seller/**` endpoints (403).
- An anonymous request to a protected endpoint returns 401, not 403.

---

## 4. Use Cases

| # | Actor | Action | Precondition | Expected Result | Spring Layer |
|---|---|---|---|---|---|
| UC-01 | Anonymous Buyer | Fetch full product detail page (aggregated) | Item exists and is `ACTIVE` | 200 with fully composed `ItemDetailResponse`; partial response if shipping/reviews unavailable | `BuyerItemController` → `ItemAggregatorService` |
| UC-02 | Anonymous Buyer | View paginated reviews for a product | Item exists | 200 with `Page<ReviewResponse>` ordered by date descending | `BuyerItemController` → `ReviewService` |
| UC-03 | Authenticated Buyer | Submit a review for a product | Buyer has JWT with `role: BUYER`; item is `ACTIVE` | 201 with created `ReviewResponse` | `BuyerItemController` → `ReviewService` |
| UC-04 | Authenticated Seller | Create a new listing | Seller has JWT with `role: SELLER` and valid `sellerId` | 201 with `{ "itemId": "MLI-750925654" }` | `SellerItemController` → `ProductService`, `PricingService` |
| UC-05 | Authenticated Seller | Read own listing details | Seller is authenticated; item belongs to seller | 200 with full listing data including pricing | `SellerItemController` → `ProductService`, `PricingService` |
| UC-06 | Authenticated Seller | Update price or stock of their listing | Seller owns the listing; listing is not `DELETED` | 200 with updated `SellerItemResponse` | `SellerItemController` → `PricingService`, `ProductService` |
| UC-07 | Authenticated Seller | Soft-delete their listing | Seller owns the listing; listing is not already `DELETED` | 204; subsequent GET returns 404 | `SellerItemController` → `ProductService` |
| UC-08 | Authenticated Seller | List all their own listings (paginated) | Seller is authenticated | 200 with `Page<SellerItemResponse>` | `SellerItemController` → `ProductService` |
| UC-09 | Any Client | Login and receive JWT | Valid credentials in `sellers.db` | 200 with `{ "token": "eyJ..." }` | `AuthController` → `AuthService` |
| UC-10 | BFF Application | Partial aggregation when shipping DB is down | Product and pricing data are available | 200 with `data` populated; `warnings` array includes `"shipping data unavailable"` | `ItemAggregatorService` |

---

## 5. Endpoint Specification

### 5.1 Authentication

#### `POST /api/v1/auth/login`

| Attribute | Value |
|---|---|
| Controller | `AuthController.login()` |
| Auth required | None |
| DB accessed | `sellers.db` |
| Repository | `SellerRepository` |

**Request Body:**
```json
{
  "email": "seller@tiendaexpress.com",
  "password": "S3cur3Pass!"
}
```

**Response — 200 OK:**
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJzZWxsZXJAdGllbmRhZXhwcmVzcy5jb20iLCJzZWxsZXJJZCI6IlNMUi0wMDEiLCJyb2xlIjoiU0VMTEVSIiwiaWF0IjoxNzQxNDcyMDAwLCJleHAiOjE3NDkwNzY4MDB9.abc123",
  "expiresAt": "2025-06-06T00:00:00Z",
  "sellerId": "SLR-001"
}
```

**Status Codes:**

| Code | Condition |
|---|---|
| 200 | Credentials valid; JWT issued |
| 400 | Missing or malformed request body |
| 401 | Invalid email or password |
| 500 | Internal server error |

---

### 5.2 Buyer Endpoints

#### `GET /api/v1/items/{itemId}`

| Attribute | Value |
|---|---|
| Controller | `BuyerItemController.getItemDetail()` |
| Auth required | None (public) |
| DBs accessed | `products.db`, `pricing.db`, `sellers.db`, `shipping.db`, `reviews.db` |
| Repositories | `ProductRepository`, `PricingRepository`, `SellerRepository`, `ShippingRepository`, `ReviewRepository` |
| Cache | `@Cacheable("item-detail")` — TTL 5 min, key = `#itemId` |

**Request Headers:**
```
Accept: application/json
```

**Response — 200 OK (full aggregation):**
```json
{
  "data": {
    "itemId": "MLI-750925654",
    "title": "Smartphone Samsung Galaxy S24 Ultra 256GB Negro",
    "status": "ACTIVE",
    "category": "SMARTPHONES",
    "condition": "NEW",
    "stock": 42,
    "attributes": [
      { "name": "RAM", "value": "12 GB" },
      { "name": "Storage", "value": "256 GB" },
      { "name": "Color", "value": "Phantom Black" }
    ],
    "images": [
      { "id": "IMG-001", "url": "https://cdn.example.com/MLI-750925654-1.jpg", "isPrimary": true },
      { "id": "IMG-002", "url": "https://cdn.example.com/MLI-750925654-2.jpg", "isPrimary": false }
    ],
    "pricing": {
      "originalPrice": 1499999.00,
      "salePrice": 1199999.00,
      "currency": "ARS",
      "discountPercentage": 20,
      "installments": {
        "quantity": 12,
        "amount": 99999.92,
        "hasInterest": false
      }
    },
    "seller": {
      "sellerId": "SLR-001",
      "displayName": "Tienda Express Oficial",
      "reputationLevel": "PLATINUM",
      "positiveRatingPercent": 98.5,
      "totalSales": 15240
    },
    "shipping": {
      "isFree": true,
      "estimatedDeliveryDays": 2,
      "methods": [
        { "id": "SHP-STD", "name": "Envío estándar", "cost": 0.00 },
        { "id": "SHP-EXP", "name": "Envío express", "cost": 1500.00 }
      ]
    },
    "reviews": {
      "averageRating": 4.7,
      "totalReviews": 1832,
      "topReviews": [
        {
          "reviewId": "RVW-00441",
          "rating": 5,
          "comment": "Excelente producto, llegó antes de lo esperado.",
          "buyerAlias": "comprador_2847",
          "createdAt": "2025-02-14T09:30:00Z"
        }
      ]
    }
  },
  "warnings": []
}
```

**Response — 200 OK (partial — shipping DB unavailable):**
```json
{
  "data": {
    "itemId": "MLI-750925654",
    "title": "Smartphone Samsung Galaxy S24 Ultra 256GB Negro",
    "pricing": { ... },
    "seller": { ... },
    "shipping": null,
    "reviews": { ... }
  },
  "warnings": ["shipping data temporarily unavailable"]
}
```

**Status Codes:**

| Code | Condition |
|---|---|
| 200 | Item found; full or partial response |
| 404 | Item not found or `status = DELETED` |
| 500 | Critical domain (product or pricing) failure |

---

#### `GET /api/v1/items/{itemId}/reviews`

| Attribute | Value |
|---|---|
| Controller | `BuyerItemController.getReviews()` |
| Auth required | None (public) |
| DBs accessed | `reviews.db` |
| Repository | `ReviewRepository` |

**Request Headers:**
```
Accept: application/json
```

**Query Parameters:**

| Parameter | Type | Default | Max | Description |
|---|---|---|---|---|
| `page` | int | 0 | — | Zero-based page index |
| `size` | int | 20 | 100 | Page size |
| `sort` | string | `createdAt,desc` | — | Sort field and direction |

**Response — 200 OK:**
```json
{
  "content": [
    {
      "reviewId": "RVW-00441",
      "rating": 5,
      "comment": "Excelente producto, llegó antes de lo esperado.",
      "buyerAlias": "comprador_2847",
      "createdAt": "2025-02-14T09:30:00Z"
    },
    {
      "reviewId": "RVW-00398",
      "rating": 4,
      "comment": "Muy buena relación precio-calidad.",
      "buyerAlias": "usuario_mx_9312",
      "createdAt": "2025-01-30T14:15:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1832,
  "totalPages": 92
}
```

**Status Codes:**

| Code | Condition |
|---|---|
| 200 | Reviews returned (may be empty array) |
| 400 | `size` exceeds max of 100 |
| 404 | Item not found |
| 500 | Reviews DB failure |

---

#### `POST /api/v1/items/{itemId}/reviews`

| Attribute | Value |
|---|---|
| Controller | `BuyerItemController.submitReview()` |
| Auth required | `ROLE_BUYER` |
| DBs accessed | `reviews.db`, `products.db` (existence check) |
| Repositories | `ReviewRepository`, `ProductRepository` |

**Request Headers:**
```
Authorization: Bearer <jwt-token>
Content-Type: application/json
```

**Request Body:**
```json
{
  "rating": 5,
  "comment": "Producto increíble. La pantalla es espectacular y la batería dura todo el día."
}
```

**Response — 201 Created:**
```json
{
  "reviewId": "RVW-01901",
  "itemId": "MLI-750925654",
  "rating": 5,
  "comment": "Producto increíble. La pantalla es espectacular y la batería dura todo el día.",
  "buyerAlias": "comprador_7741",
  "createdAt": "2025-03-09T10:00:00Z"
}
```

**Status Codes:**

| Code | Condition |
|---|---|
| 201 | Review created |
| 400 | Validation failure (rating out of range, comment too long) |
| 401 | Missing or invalid JWT |
| 404 | Item not found |
| 500 | Reviews DB failure |

---

### 5.3 Seller Endpoints

#### `POST /api/v1/seller/items`

| Attribute | Value |
|---|---|
| Controller | `SellerItemController.createItem()` |
| Auth required | `ROLE_SELLER` |
| DBs written | `products.db`, `pricing.db` |
| Repositories | `ProductRepository`, `PricingRepository` |

**Request Headers:**
```
Authorization: Bearer <jwt-token>
Content-Type: application/json
```

**Request Body — `CreateItemRequest` (Java record):**
```json
{
  "title": "Auriculares Inalámbricos Sony WH-1000XM5 Negro",
  "category": "AURICULARES",
  "condition": "NEW",
  "stock": 15,
  "attributes": [
    { "name": "Conectividad", "value": "Bluetooth 5.2" },
    { "name": "Autonomía", "value": "30 horas" }
  ],
  "images": [
    { "url": "https://cdn.example.com/sony-xm5-1.jpg", "isPrimary": true }
  ],
  "pricing": {
    "originalPrice": 299999.00,
    "salePrice": 249999.00,
    "currency": "ARS",
    "installments": {
      "quantity": 6,
      "hasInterest": false
    }
  }
}
```

**Response — 201 Created:**
```json
{
  "itemId": "MLI-750925655",
  "title": "Auriculares Inalámbricos Sony WH-1000XM5 Negro",
  "status": "ACTIVE",
  "createdAt": "2025-03-09T10:05:00Z"
}
```

**Status Codes:**

| Code | Condition |
|---|---|
| 201 | Item created; `Location` header set to `/api/v1/items/{itemId}` |
| 400 | Validation failure (missing title, price ≤ 0, stock < 0) |
| 401 | Missing or invalid JWT |
| 403 | Token role is not `SELLER` |
| 500 | DB write failure |

---

#### `GET /api/v1/seller/items/{itemId}`

| Attribute | Value |
|---|---|
| Controller | `SellerItemController.getItem()` |
| Auth required | `ROLE_SELLER` + ownership |
| DBs accessed | `products.db`, `pricing.db` |
| Repositories | `ProductRepository`, `PricingRepository` |

**Request Headers:**
```
Authorization: Bearer <jwt-token>
```

**Response — 200 OK:**
```json
{
  "itemId": "MLI-750925654",
  "sellerId": "SLR-001",
  "title": "Smartphone Samsung Galaxy S24 Ultra 256GB Negro",
  "status": "ACTIVE",
  "category": "SMARTPHONES",
  "condition": "NEW",
  "stock": 42,
  "attributes": [ { "name": "RAM", "value": "12 GB" } ],
  "images": [ { "id": "IMG-001", "url": "https://cdn.example.com/MLI-750925654-1.jpg", "isPrimary": true } ],
  "pricing": {
    "originalPrice": 1499999.00,
    "salePrice": 1199999.00,
    "currency": "ARS",
    "discountPercentage": 20
  },
  "createdAt": "2024-11-15T08:00:00Z",
  "updatedAt": "2025-03-01T12:30:00Z"
}
```

**Status Codes:**

| Code | Condition |
|---|---|
| 200 | Item found and owned by authenticated seller |
| 401 | Missing or invalid JWT |
| 403 | Item exists but belongs to a different seller |
| 404 | Item not found or `status = DELETED` |

---

#### `GET /api/v1/seller/items`

| Attribute | Value |
|---|---|
| Controller | `SellerItemController.listItems()` |
| Auth required | `ROLE_SELLER` |
| DBs accessed | `products.db`, `pricing.db` |
| Repositories | `ProductRepository`, `PricingRepository` |

**Request Headers:**
```
Authorization: Bearer <jwt-token>
```

**Query Parameters:** `page` (default 0), `size` (default 20, max 100), `status` (optional filter)

**Response — 200 OK:**
```json
{
  "content": [
    {
      "itemId": "MLI-750925654",
      "title": "Smartphone Samsung Galaxy S24 Ultra 256GB Negro",
      "status": "ACTIVE",
      "stock": 42,
      "salePrice": 1199999.00,
      "currency": "ARS"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 47,
  "totalPages": 3
}
```

**Status Codes:** 200, 400 (invalid pagination), 401, 403

---

#### `PUT /api/v1/seller/items/{itemId}`

| Attribute | Value |
|---|---|
| Controller | `SellerItemController.updateItem()` |
| Auth required | `ROLE_SELLER` + ownership |
| DBs written | `products.db`, `pricing.db` |
| Repositories | `ProductRepository`, `PricingRepository` |

**Request Headers:**
```
Authorization: Bearer <jwt-token>
Content-Type: application/json
```

**Request Body — `UpdateItemRequest` (Java record):**
```json
{
  "title": "Smartphone Samsung Galaxy S24 Ultra 256GB Negro Titanio",
  "stock": 35,
  "attributes": [
    { "name": "RAM", "value": "12 GB" },
    { "name": "Storage", "value": "256 GB" }
  ],
  "pricing": {
    "originalPrice": 1499999.00,
    "salePrice": 1099999.00,
    "currency": "ARS",
    "installments": {
      "quantity": 18,
      "hasInterest": false
    }
  }
}
```

**Response — 200 OK:** Same schema as `GET /api/v1/seller/items/{itemId}` with updated values.

**Status Codes:**

| Code | Condition |
|---|---|
| 200 | Item updated |
| 400 | Validation failure |
| 401 | Missing or invalid JWT |
| 403 | Ownership violation |
| 404 | Item not found or `status = DELETED` |
| 409 | Concurrent modification conflict |

---

#### `PATCH /api/v1/seller/items/{itemId}/stock`

| Attribute | Value |
|---|---|
| Controller | `SellerItemController.updateStock()` |
| Auth required | `ROLE_SELLER` + ownership |
| DBs written | `products.db` |
| Repository | `ProductRepository` |

**Request Body:**
```json
{
  "stock": 0
}
```

**Response — 200 OK:**
```json
{
  "itemId": "MLI-750925654",
  "stock": 0,
  "status": "PAUSED"
}
```

> When `stock` is set to 0, the item `status` is automatically transitioned to `PAUSED` by the service layer.

**Status Codes:** 200, 400, 401, 403, 404

---

#### `DELETE /api/v1/seller/items/{itemId}`

| Attribute | Value |
|---|---|
| Controller | `SellerItemController.deleteItem()` |
| Auth required | `ROLE_SELLER` + ownership |
| DBs written | `products.db` |
| Repository | `ProductRepository` |

**Request Headers:**
```
Authorization: Bearer <jwt-token>
```

**Response — 204 No Content** (empty body)

**Status Codes:**

| Code | Condition |
|---|---|
| 204 | Soft-delete successful; `status = DELETED` persisted |
| 401 | Missing or invalid JWT |
| 403 | Ownership violation |
| 404 | Item not found or already `DELETED` |

---

## 6. Business Rules

### BR-01: Seller Ownership Enforcement

A seller may only read, update, or delete listings where the `sellerId` on the `Product` entity
matches the `sellerId` claim in the authenticated JWT. This check is performed in the `@Service`
layer via `OwnershipService.validateOwnership(itemId, sellerId)` and additionally enforced
declaratively with:

```java
@PreAuthorize("@ownershipService.isSeller(#itemId, authentication)")
```

Violation results in `UnauthorizedSellerException`, which maps to HTTP 403.

### BR-02: Price and Stock Invariants

Enforced via Jakarta Bean Validation on request DTOs **and** re-validated in the domain service:

| Field | Rule | Validation |
|---|---|---|
| `salePrice` | Must be > 0 | `@DecimalMin("0.01")` |
| `originalPrice` | Must be > 0 | `@DecimalMin("0.01")` |
| `salePrice` | Must be ≤ `originalPrice` | Custom `@PriceConsistency` constraint |
| `stock` | Must be ≥ 0 | `@Min(0)` |
| `discountPercentage` | Derived; not accepted from client | Computed in `PricingService` |

### BR-03: Soft Delete

Items are never physically removed from `products.db`. A `DELETE` request sets
`status = DELETED` and `deletedAt = now()` on the entity. All read queries include a
`WHERE status != 'DELETED'` clause enforced by a `@Where` Hibernate annotation on the entity:

```java
@Entity
@Where(clause = "status != 'DELETED'")
public class ProductEntity { ... }
```

### BR-04: Auto-Pause on Zero Stock

When a `PATCH /stock` request or a `PUT` update results in `stock = 0`, the service layer
unconditionally sets `status = PAUSED` before persisting. This logic lives in
`ProductService.updateStock()` and is not bypassable by the client.

```
IF stock == 0 AND status == ACTIVE THEN status = PAUSED
IF stock > 0 AND status == PAUSED THEN status = ACTIVE
```

### BR-05: JWT Claims Requirements

The JWT must contain all of the following claims for seller operations to be authorized:

| Claim | Type | Description |
|---|---|---|
| `sub` | String | Seller email address |
| `sellerId` | String | Seller identifier (e.g., `SLR-001`) |
| `role` | String | Must be `SELLER` or `BUYER` |
| `iat` | Long | Issued-at epoch seconds |
| `exp` | Long | Expiry epoch seconds |

Missing or malformed claims result in 401.

### BR-06: Partial Aggregation for Buyer View

The buyer aggregated response (`GET /api/v1/items/{itemId}`) uses `CompletableFuture.allOf()`
across five domain services. Product and pricing are **critical** domains — failure in either
causes a 500 response. Seller, shipping, and reviews are **non-critical** — failure is caught,
logged as WARN, and the corresponding field is returned as `null` with a human-readable entry
in the `warnings` array.

| Domain | Critical | On Failure |
|---|---|---|
| `products.db` | YES | 500 Internal Server Error |
| `pricing.db` | YES | 500 Internal Server Error |
| `sellers.db` | No | `seller: null`, warning added |
| `shipping.db` | No | `shipping: null`, warning added |
| `reviews.db` | No | `reviews: null`, warning added |

### BR-07: Pagination Constraints

| Parameter | Default | Maximum | Enforcement |
|---|---|---|---|
| `size` | 20 | 100 | `@Max(100)` on request param; `PageRequest.of(page, Math.min(size, 100))` |
| `page` | 0 | None | `@Min(0)` on request param |

### BR-08: Review Rating Range

Review `rating` must be an integer between 1 and 5 inclusive, enforced by `@Min(1) @Max(5)`.
Review `comment` is optional but limited to 2000 characters (`@Size(max = 2000)`).

### BR-09: Item ID Generation

Item IDs follow the format `MLI-{9-digit-number}` (e.g., `MLI-750925654`). IDs are generated
by `ItemIdGenerator` in the application layer using UUID-derived numeric suffix, padded to 9 digits.

---

## 7. Error Handling

### Global Exception Handler

All exceptions are caught by `GlobalExceptionHandler` annotated with `@RestControllerAdvice`.
It maps exception types to HTTP status codes and serializes a standard `ErrorResponse` record.

```java
public record ErrorResponse(
    Instant timestamp,
    int status,
    String error,
    String message,
    String path
) {}
```

**Standard error response example:**
```json
{
  "timestamp": "2025-03-09T10:00:00Z",
  "status": 404,
  "error": "NOT_FOUND",
  "message": "Item with id 'MLI-750925654' not found",
  "path": "/api/v1/items/MLI-750925654"
}
```

### Custom Exception Hierarchy

```
DomainException (abstract, RuntimeException)
├── product/
│   ├── ItemNotFoundException
│   └── ItemAlreadyDeletedException
├── pricing/
│   └── InvalidPriceException
├── seller/
│   ├── SellerNotFoundException
│   └── UnauthorizedSellerException
├── shipping/
│   └── ShippingUnavailableException
├── reviews/
│   └── ReviewValidationException
└── security/
    ├── InvalidJwtException
    └── ExpiredJwtException
```

### Exception-to-HTTP Mapping

| Exception | HTTP Status | `error` field |
|---|---|---|
| `ItemNotFoundException` | 404 | `NOT_FOUND` |
| `SellerNotFoundException` | 404 | `NOT_FOUND` |
| `UnauthorizedSellerException` | 403 | `FORBIDDEN` |
| `InvalidPriceException` | 400 | `BAD_REQUEST` |
| `ReviewValidationException` | 400 | `BAD_REQUEST` |
| `InvalidJwtException` | 401 | `UNAUTHORIZED` |
| `ExpiredJwtException` | 401 | `UNAUTHORIZED` |
| `MethodArgumentNotValidException` | 400 | `VALIDATION_ERROR` |
| `DataIntegrityViolationException` | 409 | `CONFLICT` |
| `ShippingUnavailableException` | — | Suppressed; adds to `warnings` |
| Any other `Exception` | 500 | `INTERNAL_SERVER_ERROR` |

### Partial Response Envelope

When non-critical domain services fail during buyer aggregation, the BFF returns HTTP 200 with
a `PartialResponse<T>` envelope rather than propagating the error:

```java
public record PartialResponse<T>(
    T data,
    List<String> warnings
) {}
```

**JSON output:**
```json
{
  "data": {
    "itemId": "MLI-750925654",
    "shipping": null,
    "reviews": null
  },
  "warnings": [
    "shipping data temporarily unavailable",
    "reviews temporarily unavailable"
  ]
}
```

### Circuit Breaker Strategy

Spring Retry with `@Retryable` is applied to all five domain service methods that access SQLite.
Resilience4j `CircuitBreaker` wraps the `ItemAggregatorService` calls to non-critical domains.

```
ProductService.findById()     → @Retryable(maxAttempts=3, backoff=@Backoff(200ms))
ReviewService.findByItemId()  → CircuitBreaker("reviews-db"), fallback: empty list + warning
ShippingService.findByItemId()→ CircuitBreaker("shipping-db"), fallback: null + warning
```

---

## 8. Authentication & Authorization

### Login Flow

```
POST /api/v1/auth/login
    ↓
AuthController.login(LoginRequest)
    ↓
AuthService.authenticate(email, password)
    ↓ BCrypt password verify against sellers.db
SellerRepository.findByEmail(email)
    ↓
JwtUtil.generateToken(sellerEntity)
    ↓
LoginResponse { token, expiresAt, sellerId }
```

### JWT Configuration

| Property | Value |
|---|---|
| Algorithm | HS256 (HMAC-SHA256) |
| Expiry | 90 days |
| Secret source | Environment variable `JWT_SECRET` (min 256-bit) |
| Library | JJWT (`io.jsonwebtoken:jjwt-impl:0.12.x`) |

**JWT Payload:**
```json
{
  "sub": "seller@tiendaexpress.com",
  "sellerId": "SLR-001",
  "role": "SELLER",
  "iat": 1741472000,
  "exp": 1749248000
}
```

### Spring Security Filter Chain

```java
@Bean
public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    return http
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(STATELESS))
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
        .authorizeHttpRequests(auth -> auth
            .requestMatchers(HttpMethod.GET,  "/api/v1/items/**").permitAll()
            .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
            .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
            .requestMatchers("/api/v1/seller/**").hasRole("SELLER")
            .requestMatchers(HttpMethod.POST, "/api/v1/items/*/reviews").hasRole("BUYER")
            .anyRequest().authenticated()
        )
        .build();
}
```

### `JwtAuthenticationFilter`

```java
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }
        String token = header.substring(7);
        Claims claims = jwtUtil.validateAndExtract(token); // throws InvalidJwtException / ExpiredJwtException
        UsernamePasswordAuthenticationToken auth = buildAuthentication(claims);
        SecurityContextHolder.getContext().setAuthentication(auth);
        filterChain.doFilter(request, response);
    }
}
```

### Ownership Check

```java
@Component
public class OwnershipService {

    public boolean isSeller(String itemId, Authentication authentication) {
        String sellerId = extractSellerId(authentication);
        return productRepository.existsByItemIdAndSellerId(itemId, sellerId);
    }
}
```

Used in controllers via `@PreAuthorize`:
```java
@PreAuthorize("@ownershipService.isSeller(#itemId, authentication)")
public ResponseEntity<SellerItemResponse> updateItem(@PathVariable String itemId, ...) { ... }
```

---

## 9. Performance

### Caching

Spring Cache with Caffeine is used for buyer-facing read endpoints:

```yaml
spring:
  cache:
    type: caffeine
    caffeine:
      spec: maximumSize=1000,expireAfterWrite=300s
```

| Endpoint | Cache Name | Key | TTL |
|---|---|---|---|
| `GET /api/v1/items/{itemId}` | `item-detail` | `#itemId` | 5 min |
| `GET /api/v1/items/{itemId}/reviews` | `item-reviews` | `#itemId + '-' + #page + '-' + #size` | 2 min |

Cache is evicted on any seller mutation (`@CacheEvict(value = "item-detail", key = "#itemId")`).

### SQLite WAL Mode

WAL (Write-Ahead Logging) is enabled at DataSource initialization to allow concurrent reads
without blocking writes:

```java
@PostConstruct
public void enableWalMode() {
    jdbcTemplate.execute("PRAGMA journal_mode=WAL");
    jdbcTemplate.execute("PRAGMA synchronous=NORMAL");
    jdbcTemplate.execute("PRAGMA cache_size=10000");
}
```

### Async Aggregation

The buyer detail aggregation uses `CompletableFuture.allOf()` to fan out across all five
domain services concurrently, reducing total latency to the slowest non-failing DB query:

```java
CompletableFuture<ProductDto> productFuture  = CompletableFuture.supplyAsync(() -> productService.findById(itemId));
CompletableFuture<PricingDto> pricingFuture  = CompletableFuture.supplyAsync(() -> pricingService.findByItemId(itemId));
CompletableFuture<SellerDto>  sellerFuture   = CompletableFuture.supplyAsync(() -> sellerService.findById(sellerId));
CompletableFuture<ShippingDto> shippingFuture = CompletableFuture.supplyAsync(() -> shippingService.findByItemId(itemId))
    .exceptionally(ex -> { warnings.add("shipping data temporarily unavailable"); return null; });
CompletableFuture<ReviewSummaryDto> reviewFuture = CompletableFuture.supplyAsync(() -> reviewService.getSummary(itemId))
    .exceptionally(ex -> { warnings.add("reviews temporarily unavailable"); return null; });

CompletableFuture.allOf(productFuture, pricingFuture, sellerFuture, shippingFuture, reviewFuture).join();
```

### JPA Query Optimizations

- Use `@Query` with interface-based projections for list endpoints to avoid loading full entities:

```java
@Query("SELECT p.itemId as itemId, p.title as title, p.status as status, " +
       "p.stock as stock FROM ProductEntity p WHERE p.sellerId = :sellerId AND p.status != 'DELETED'")
Page<SellerItemProjection> findAllBySellerId(@Param("sellerId") String sellerId, Pageable pageable);
```

- `FetchType.LAZY` on all `@OneToMany` associations.
- `@BatchSize(size = 20)` on collection associations to avoid N+1 queries.

### Database Index Recommendations

**products.db:**
```sql
CREATE INDEX idx_products_seller_id   ON products(seller_id);
CREATE INDEX idx_products_status      ON products(status);
CREATE INDEX idx_products_category    ON products(category, status);
```

**reviews.db:**
```sql
CREATE INDEX idx_reviews_item_id      ON reviews(item_id);
CREATE INDEX idx_reviews_item_rating  ON reviews(item_id, rating);
CREATE INDEX idx_reviews_created_at   ON reviews(created_at DESC);
```

**pricing.db:**
```sql
CREATE INDEX idx_pricing_item_id      ON pricing(item_id);
```

**shipping.db:**
```sql
CREATE INDEX idx_shipping_item_id     ON shipping_methods(item_id);
```

### Response Compression

```yaml
server:
  compression:
    enabled: true
    mime-types: application/json
    min-response-size: 1024
```

---

## 10. Project Structure

```
src/
├── main/
│   ├── java/com/company/bff/
│   │   ├── config/
│   │   │   ├── ProductDataSourceConfig.java
│   │   │   ├── PricingDataSourceConfig.java
│   │   │   ├── SellerDataSourceConfig.java
│   │   │   ├── ShippingDataSourceConfig.java
│   │   │   ├── ReviewDataSourceConfig.java
│   │   │   ├── CacheConfig.java
│   │   │   └── OpenApiConfig.java
│   │   │
│   │   ├── domain/
│   │   │   ├── product/
│   │   │   │   ├── entity/
│   │   │   │   │   ├── ProductEntity.java
│   │   │   │   │   ├── ProductAttributeEntity.java
│   │   │   │   │   └── ProductImageEntity.java
│   │   │   │   ├── repository/
│   │   │   │   │   └── ProductRepository.java
│   │   │   │   ├── service/
│   │   │   │   │   └── ProductService.java
│   │   │   │   ├── mapper/
│   │   │   │   │   └── ProductMapper.java          ← MapStruct
│   │   │   │   └── dto/
│   │   │   │       ├── ProductDto.java              ← Java record
│   │   │   │       ├── CreateItemRequest.java       ← Java record
│   │   │   │       ├── UpdateItemRequest.java       ← Java record
│   │   │   │       ├── SellerItemResponse.java      ← Java record
│   │   │   │       └── SellerItemProjection.java    ← interface projection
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
│   │   │   │   │   └── PricingMapper.java
│   │   │   │   └── dto/
│   │   │   │       ├── PricingDto.java
│   │   │   │       └── PricingRequest.java
│   │   │   │
│   │   │   ├── seller/
│   │   │   │   ├── entity/
│   │   │   │   │   └── SellerEntity.java
│   │   │   │   ├── repository/
│   │   │   │   │   └── SellerRepository.java
│   │   │   │   ├── service/
│   │   │   │   │   └── SellerService.java
│   │   │   │   ├── mapper/
│   │   │   │   │   └── SellerMapper.java
│   │   │   │   └── dto/
│   │   │   │       ├── SellerDto.java
│   │   │   │       └── LoginRequest.java
│   │   │   │
│   │   │   ├── shipping/
│   │   │   │   ├── entity/
│   │   │   │   │   ├── ShippingOptionEntity.java
│   │   │   │   │   └── ShippingMethodEntity.java
│   │   │   │   ├── repository/
│   │   │   │   │   └── ShippingRepository.java
│   │   │   │   ├── service/
│   │   │   │   │   └── ShippingService.java
│   │   │   │   ├── mapper/
│   │   │   │   │   └── ShippingMapper.java
│   │   │   │   └── dto/
│   │   │   │       └── ShippingDto.java
│   │   │   │
│   │   │   └── reviews/
│   │   │       ├── entity/
│   │   │       │   └── ReviewEntity.java
│   │   │       ├── repository/
│   │   │       │   └── ReviewRepository.java
│   │   │       ├── service/
│   │   │       │   └── ReviewService.java
│   │   │       ├── mapper/
│   │   │       │   └── ReviewMapper.java
│   │   │       └── dto/
│   │   │           ├── ReviewDto.java
│   │   │           ├── ReviewSummaryDto.java
│   │   │           ├── CreateReviewRequest.java
│   │   │           └── ReviewResponse.java
│   │   │
│   │   ├── application/
│   │   │   ├── aggregator/
│   │   │   │   └── ItemAggregatorService.java      ← CompletableFuture.allOf orchestration
│   │   │   └── auth/
│   │   │       └── AuthService.java
│   │   │
│   │   ├── presentation/
│   │   │   ├── buyer/
│   │   │   │   └── BuyerItemController.java
│   │   │   ├── seller/
│   │   │   │   └── SellerItemController.java
│   │   │   └── auth/
│   │   │       └── AuthController.java
│   │   │
│   │   ├── security/
│   │   │   ├── JwtAuthenticationFilter.java
│   │   │   ├── JwtUtil.java
│   │   │   ├── OwnershipService.java
│   │   │   └── SecurityConfig.java
│   │   │
│   │   └── shared/
│   │       ├── exception/
│   │       │   ├── DomainException.java
│   │       │   ├── ItemNotFoundException.java
│   │       │   ├── UnauthorizedSellerException.java
│   │       │   ├── InvalidPriceException.java
│   │       │   ├── ReviewValidationException.java
│   │       │   ├── InvalidJwtException.java
│   │       │   ├── ExpiredJwtException.java
│   │       │   └── GlobalExceptionHandler.java
│   │       └── response/
│   │           ├── ApiResponse.java                ← Java record
│   │           ├── PartialResponse.java             ← Java record
│   │           └── ErrorResponse.java              ← Java record
│   │
│   └── resources/
│       ├── application.yml
│       ├── application-dev.yml
│       └── data/                                   ← SQLite DB files (gitignored in prod)
│           ├── products.db
│           ├── pricing.db
│           ├── sellers.db
│           ├── shipping.db
│           └── reviews.db
│
└── test/
    └── java/com/company/bff/
        ├── application/
        │   └── aggregator/
        │       └── ItemAggregatorServiceTest.java
        ├── domain/
        │   ├── product/
        │   │   └── ProductServiceTest.java
        │   ├── pricing/
        │   │   └── PricingServiceTest.java
        │   ├── seller/
        │   │   └── SellerServiceTest.java
        │   └── reviews/
        │       └── ReviewServiceTest.java
        ├── infrastructure/
        │   ├── ProductRepositoryIT.java
        │   └── ReviewRepositoryIT.java
        └── presentation/
            ├── BuyerItemControllerTest.java
            └── SellerItemControllerTest.java
```

---

## 11. Acceptance Criteria

### AC-01: Buyer successfully retrieves aggregated item detail

```
GIVEN an item with itemId "MLI-750925654" exists in products.db with status "ACTIVE"
  AND matching pricing data exists in pricing.db
  AND seller, shipping, and reviews data are all available
WHEN an anonymous client sends GET /api/v1/items/MLI-750925654
THEN the response status is 200
  AND the response body contains "itemId": "MLI-750925654"
  AND the response body contains non-null "pricing", "seller", "shipping", "reviews" fields
  AND the "warnings" array is empty
```

---

### AC-02: Buyer receives partial response when shipping DB is unavailable

```
GIVEN an item with itemId "MLI-750925654" exists and is active
  AND products.db and pricing.db are reachable
  AND shipping.db is unreachable (simulated connection failure)
WHEN an anonymous client sends GET /api/v1/items/MLI-750925654
THEN the response status is 200
  AND the "data.shipping" field is null
  AND the "warnings" array contains "shipping data temporarily unavailable"
  AND all other data fields (pricing, seller, reviews) are populated
```

---

### AC-03: Authenticated seller creates a listing and receives 201 with itemId

```
GIVEN a seller is authenticated with a valid JWT containing sellerId "SLR-001" and role "SELLER"
  AND the request body contains a valid title, stock >= 1, salePrice > 0, and currency
WHEN the seller sends POST /api/v1/seller/items with the Authorization header
THEN the response status is 201
  AND the response body contains a non-null "itemId" matching the pattern "MLI-\d{9}"
  AND the "Location" response header points to /api/v1/items/{itemId}
  AND the item can be retrieved via GET /api/v1/items/{itemId}
```

---

### AC-04: Seller cannot update another seller's listing

```
GIVEN seller "SLR-001" owns item "MLI-750925654"
  AND seller "SLR-002" is authenticated with a valid JWT
WHEN seller "SLR-002" sends PUT /api/v1/seller/items/MLI-750925654
THEN the response status is 403
  AND the response body contains "error": "FORBIDDEN"
  AND the item in products.db is unchanged
```

---

### AC-05: Deleting an item sets status = DELETED; subsequent GET returns 404

```
GIVEN seller "SLR-001" owns item "MLI-750925654" with status "ACTIVE"
  AND seller "SLR-001" is authenticated with a valid JWT
WHEN the seller sends DELETE /api/v1/seller/items/MLI-750925654
THEN the response status is 204
  AND the item's status in products.db is "DELETED"
  AND a subsequent GET /api/v1/items/MLI-750925654 returns 404
  AND the item record is NOT physically removed from the database
```

---

### AC-06: Stock update to 0 triggers status = PAUSED

```
GIVEN seller "SLR-001" owns item "MLI-750925654" with status "ACTIVE" and stock = 5
  AND seller "SLR-001" is authenticated with a valid JWT
WHEN the seller sends PATCH /api/v1/seller/items/MLI-750925654/stock with body { "stock": 0 }
THEN the response status is 200
  AND the response body contains "stock": 0
  AND the response body contains "status": "PAUSED"
  AND the item's status in products.db is "PAUSED"
```

---

### AC-07: JWT expired returns 401 with descriptive error message

```
GIVEN a JWT token whose "exp" claim is in the past
WHEN a client sends any protected request with the expired token in the Authorization header
THEN the response status is 401
  AND the response body contains "error": "UNAUTHORIZED"
  AND the response body contains a "message" that includes the word "expired"
  AND no business logic is executed
```

---

### AC-08: Paginated review response respects page/size params and returns correct total count

```
GIVEN item "MLI-750925654" has 47 reviews in reviews.db
WHEN an anonymous client sends GET /api/v1/items/MLI-750925654/reviews?page=1&size=20
THEN the response status is 200
  AND the "content" array contains exactly 20 reviews
  AND "page" is 1
  AND "size" is 20
  AND "totalElements" is 47
  AND "totalPages" is 3
  AND reviews are ordered by "createdAt" descending by default
```

---

### AC-09: Request with size exceeding maximum is rejected

```
GIVEN any list endpoint that accepts a "size" query parameter
WHEN a client sends a request with size=200
THEN the response status is 400
  AND the response body contains "error": "VALIDATION_ERROR"
  AND the "message" indicates the maximum allowed size is 100
```

---

### AC-10: Price validation rejects non-positive values

```
GIVEN a seller is authenticated with a valid JWT
WHEN the seller sends POST /api/v1/seller/items with "salePrice": -500
THEN the response status is 400
  AND the response body contains "error": "VALIDATION_ERROR"
  AND the item is NOT persisted in products.db or pricing.db
```

---

*End of Functional Specification*
