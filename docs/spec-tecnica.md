# Technical Specification — Item Detail Page Aggregation API (BFF)

**Version:** 1.0.0
**Date:** 2025-03-09
**Status:** Draft
**Source of Truth:** `docs/functional-spec.md` v1.0.0

---

## Table of Contents

1. [System Architecture](#1-system-architecture)
2. [REST API Specification](#2-rest-api-specification)
3. [Database Schema](#3-database-schema)
4. [Design Decisions](#4-design-decisions)
5. [Dependencies & Libraries](#5-dependencies--libraries)

---

## 1. System Architecture

### 1.1 Layer Diagram

```
┌─────────────────────────────────────────────────────────────────────────┐
│                          CLIENT LAYER                                   │
│                                                                         │
│   ┌──────────────────────┐          ┌──────────────────────────────┐   │
│   │   Buyer Frontend     │          │      Seller Dashboard        │   │
│   │  (anonymous / JWT)   │          │   (JWT: role=SELLER)         │   │
│   └──────────┬───────────┘          └──────────────┬───────────────┘   │
└──────────────┼──────────────────────────────────────┼───────────────────┘
               │  HTTP/1.1 + gzip                     │  HTTP/1.1 + gzip
               ▼                                      ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                     SPRING BOOT BFF — single JAR                        │
│                                                                         │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                  SECURITY FILTER CHAIN                           │  │
│  │                                                                  │  │
│  │   JwtAuthenticationFilter (OncePerRequestFilter)                 │  │
│  │     │                                                            │  │
│  │     ├─ Extract Bearer token from Authorization header            │  │
│  │     ├─ JwtUtil.validateAndExtract(token) → Claims                │  │
│  │     ├─ Build UsernamePasswordAuthenticationToken                 │  │
│  │     └─ Populate SecurityContextHolder                            │  │
│  │                                                                  │  │
│  │   SecurityConfig (route rules)                                   │  │
│  │     permitAll  → GET /api/v1/items/**                            │  │
│  │     permitAll  → POST /api/v1/auth/login                         │  │
│  │     ROLE_BUYER → POST /api/v1/items/{id}/reviews                 │  │
│  │     ROLE_SELLER → /api/v1/seller/**                              │  │
│  └──────────────────────────────┬───────────────────────────────────┘  │
│                                 │                                       │
│  ┌──────────────────────────────▼───────────────────────────────────┐  │
│  │                    PRESENTATION LAYER                            │  │
│  │                                                                  │  │
│  │   AuthController          BuyerItemController                    │  │
│  │   POST /auth/login        GET  /items/{id}                       │  │
│  │                           GET  /items/{id}/reviews               │  │
│  │                           POST /items/{id}/reviews               │  │
│  │                                                                  │  │
│  │   SellerItemController                                           │  │
│  │   POST   /seller/items                                           │  │
│  │   GET    /seller/items                                           │  │
│  │   GET    /seller/items/{id}                                      │  │
│  │   PUT    /seller/items/{id}                                      │  │
│  │   PATCH  /seller/items/{id}/stock                                │  │
│  │   DELETE /seller/items/{id}                                      │  │
│  └──────────────────────────────┬───────────────────────────────────┘  │
│                                 │                                       │
│  ┌──────────────────────────────▼───────────────────────────────────┐  │
│  │                    APPLICATION LAYER                             │  │
│  │                                                                  │  │
│  │   ItemAggregatorService          AuthService                     │  │
│  │   ┌───────────────────────┐      BCrypt verify                   │  │
│  │   │ CompletableFuture     │      JwtUtil.generateToken()         │  │
│  │   │ .supplyAsync(product) │                                      │  │
│  │   │ .supplyAsync(pricing) │  ← critical: 500 on failure          │  │
│  │   │ .supplyAsync(seller)  │  ← non-critical: null + warning      │  │
│  │   │ .supplyAsync(shipping)│  ← non-critical: null + warning      │  │
│  │   │ .supplyAsync(reviews) │  ← non-critical: null + warning      │  │
│  │   │ .allOf(...).join()    │                                      │  │
│  │   └───────────────────────┘                                      │  │
│  └─────┬────────┬────────┬────────┬────────┬──────────────────────┘  │
│        │        │        │        │        │                           │
│  ┌─────▼──┐ ┌───▼───┐ ┌──▼──┐ ┌──▼─────┐ ┌▼──────┐                  │
│  │DOMAIN  │ │DOMAIN │ │DOM. │ │DOMAIN  │ │DOMAIN │                  │
│  │product │ │pricing│ │sell.│ │shipping│ │review │                  │
│  │Service │ │Service│ │Svc  │ │Service │ │Service│                  │
│  └─────┬──┘ └───┬───┘ └──┬──┘ └──┬─────┘ └┬──────┘                  │
│        │        │        │        │        │                           │
│  ┌─────▼──┐ ┌───▼───┐ ┌──▼──┐ ┌──▼─────┐ ┌▼──────┐  MapStruct       │
│  │Product │ │Pricing│ │Sell.│ │Shipping│ │Review │  Mappers         │
│  │Mapper  │ │Mapper │ │Map. │ │Mapper  │ │Mapper │  (entity↔DTO)   │
│  └─────┬──┘ └───┬───┘ └──┬──┘ └──┬─────┘ └┬──────┘                  │
│        │        │        │        │        │                           │
│  ┌─────▼──┐ ┌───▼───┐ ┌──▼──┐ ┌──▼─────┐ ┌▼──────┐                  │
│  │Product │ │Pricing│ │Sell.│ │Shipping│ │Review │  Spring Data     │
│  │Repo    │ │Repo   │ │Repo │ │Repo    │ │Repo   │  JPA Repos       │
│  └─────┬──┘ └───┬───┘ └──┬──┘ └──┬─────┘ └┬──────┘                  │
│        │        │        │        │        │                           │
└────────┼────────┼────────┼────────┼────────┼───────────────────────────┘
         │        │        │        │        │   Xerial SQLite JDBC
         ▼        ▼        ▼        ▼        ▼
    products.db  pricing.db  sellers.db  shipping.db  reviews.db
    (WAL mode)  (WAL mode)  (WAL mode)  (WAL mode)  (WAL mode)
```

---

### 1.2 Request Lifecycle — Buyer GET (aggregated item detail)

```
Client                    BFF                           SQLite DBs
  │                        │                                 │
  │  GET /api/v1/items/    │                                 │
  │  MLI-750925654         │                                 │
  │──────────────────────► │                                 │
  │                        │                                 │
  │                   [1] JwtAuthenticationFilter            │
  │                        │  No Authorization header →      │
  │                        │  skip token parsing, continue   │
  │                        │                                 │
  │                   [2] SecurityConfig                     │
  │                        │  GET /api/v1/items/** → permitAll│
  │                        │                                 │
  │                   [3] BuyerItemController                │
  │                   .getItemDetail("MLI-750925654")        │
  │                        │                                 │
  │                   [4] CacheManager                       │
  │                        │  @Cacheable("item-detail")      │
  │                        │  MISS → proceed                 │
  │                        │                                 │
  │                   [5] ItemAggregatorService              │
  │                        │  fan-out with CompletableFuture │
  │                        │─────────────────────────────────│
  │                        │  supplyAsync → ProductService   │──► products.db
  │                        │  supplyAsync → PricingService   │──► pricing.db
  │                        │  supplyAsync → SellerService    │──► sellers.db
  │                        │  supplyAsync → ShippingService  │──► shipping.db
  │                        │  supplyAsync → ReviewService    │──► reviews.db
  │                        │  .allOf(...).join()             │
  │                        │─────────────────────────────────│
  │                        │                                 │
  │                   [6] Assemble PartialResponse<T>        │
  │                        │  critical failures → throw 500  │
  │                        │  non-critical failures → warning│
  │                        │                                 │
  │                   [7] MapStruct mappers                  │
  │                        │  entity → DTO per domain        │
  │                        │                                 │
  │                   [8] CacheManager                       │
  │                        │  PUT result in "item-detail"    │
  │                        │  TTL = 300 seconds              │
  │                        │                                 │
  │  200 OK + JSON body    │                                 │
  │◄──────────────────────  │                                 │
```

---

### 1.3 Request Lifecycle — Seller CRUD (create listing)

```
Seller Client              BFF                           SQLite DBs
  │                        │                                 │
  │  POST /api/v1/seller/  │                                 │
  │  items  + Bearer JWT   │                                 │
  │──────────────────────► │                                 │
  │                        │                                 │
  │                   [1] JwtAuthenticationFilter            │
  │                        │  Extract token from header      │
  │                        │  JwtUtil.validateAndExtract()   │
  │                        │  → Claims { sellerId, role }    │
  │                        │  Populate SecurityContextHolder │
  │                        │                                 │
  │                   [2] SecurityConfig                     │
  │                        │  /api/v1/seller/** → ROLE_SELLER│
  │                        │  role = SELLER → pass          │
  │                        │                                 │
  │                   [3] SellerItemController               │
  │                   .createItem(CreateItemRequest)         │
  │                        │  @Valid on request body         │
  │                        │  Jakarta BV runs annotations    │
  │                        │  validation failure → 400       │
  │                        │                                 │
  │                   [4] ProductService.create()            │
  │                        │  Extract sellerId from JWT      │
  │                        │  ItemIdGenerator → "MLI-xxxxx" │
  │                        │  Map DTO → ProductEntity        │
  │                        │  status = ACTIVE                │
  │                        │──────────────────────────────── │
  │                        │  ProductRepository.save()       │──► products.db
  │                        │─────────────────────────────────│
  │                        │                                 │
  │                   [5] PricingService.create()            │
  │                        │  Map pricing DTO → PricingEntity│
  │                        │  Compute discountPercentage     │
  │                        │──────────────────────────────── │
  │                        │  PricingRepository.save()       │──► pricing.db
  │                        │─────────────────────────────────│
  │                        │                                 │
  │                   [6] CacheEviction                      │
  │                        │  @CacheEvict("item-detail")     │
  │                        │  key = new itemId               │
  │                        │                                 │
  │  201 Created           │                                 │
  │  Location: /api/v1/    │                                 │
  │  items/MLI-xxxxx       │                                 │
  │◄──────────────────────  │                                 │
```

---

### 1.4 Multi-DataSource Bootstrap Sequence

At application startup, Spring Boot initializes five independent persistence units in this order:

```
1. DataSource beans created (one per SQLite file)
2. PRAGMA journal_mode=WAL executed on each connection (@PostConstruct)
3. PRAGMA synchronous=NORMAL; PRAGMA cache_size=10000 applied
4. Hibernate DDL validation runs per EntityManagerFactory
5. Caffeine cache manager initialized (item-detail TTL=300s, item-reviews TTL=120s)
6. Spring Security filter chain assembled
7. ApplicationContext fully started → ready to serve requests
```

---

## 2. REST API Specification

### 2.1 Common Conventions

| Convention | Value |
|---|---|
| Base path | `/api/v1` |
| Content-Type | `application/json` |
| Charset | UTF-8 |
| Date format | ISO 8601 — `2025-03-09T10:00:00Z` |
| Pagination style | Zero-based page index (`page=0`) |
| ID format — items | `MLI-{9-digit-number}` e.g. `MLI-750925654` |
| ID format — sellers | `SLR-{3-digit-number}` e.g. `SLR-001` |
| ID format — reviews | `RVW-{5-digit-number}` e.g. `RVW-00441` |
| Auth header | `Authorization: Bearer <jwt>` |
| Error envelope | `ErrorResponse` (see §2.2) |
| Partial envelope | `PartialResponse<T>` (see §2.3) |

### 2.2 Standard Error Response

All 4xx and 5xx responses share this schema:

```json
{
  "timestamp": "2025-03-09T10:00:00Z",
  "status": 404,
  "error": "NOT_FOUND",
  "message": "Item with id 'MLI-750925654' not found",
  "path": "/api/v1/items/MLI-750925654"
}
```

| Field | Type | Description |
|---|---|---|
| `timestamp` | ISO 8601 string | Server time of the error |
| `status` | int | HTTP status code |
| `error` | string | Uppercase error code |
| `message` | string | Human-readable description |
| `path` | string | Request URI that caused the error |

### 2.3 Partial Response Envelope

Used exclusively by `GET /api/v1/items/{itemId}` when non-critical domains fail:

```json
{
  "data": { },
  "warnings": ["shipping data temporarily unavailable"]
}
```

When all domains succeed, `"warnings"` is an empty array `[]` — never omitted.

---

### 2.4 Endpoint Reference

#### EP-01 — `POST /api/v1/auth/login`

| Property | Value |
|---|---|
| Auth | None — public |
| Controller method | `AuthController.login(LoginRequest)` |
| DB | `sellers.db` |

**Path params:** none

**Request body:**

| Field | Type | Required | Constraints |
|---|---|---|---|
| `email` | string | yes | `@Email`, `@NotBlank` |
| `password` | string | yes | `@NotBlank`, `@Size(min=8)` |

```json
{ "email": "seller@tiendaexpress.com", "password": "S3cur3Pass!" }
```

**Success — 200:**

| Field | Type | Description |
|---|---|---|
| `token` | string | Signed HS256 JWT |
| `expiresAt` | ISO 8601 | Token expiry timestamp |
| `sellerId` | string | Authenticated seller identifier |

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJzZWxsZXJAdGllbmRhZXhwcmVzcy5jb20iLCJzZWxsZXJJZCI6IlNMUi0wMDEiLCJyb2xlIjoiU0VMTEVSIiwiaWF0IjoxNzQxNDcyMDAwLCJleHAiOjE3NDkwNzY4MDB9.sig",
  "expiresAt": "2025-06-06T00:00:00Z",
  "sellerId": "SLR-001"
}
```

**Error responses:**

| Status | `error` | Condition |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Missing or invalid request body fields |
| 401 | `UNAUTHORIZED` | Email not found or password mismatch |
| 500 | `INTERNAL_SERVER_ERROR` | `sellers.db` unreachable |

---

#### EP-02 — `GET /api/v1/items/{itemId}`

| Property | Value |
|---|---|
| Auth | None — public |
| Controller method | `BuyerItemController.getItemDetail(String itemId)` |
| DBs | `products.db` (critical), `pricing.db` (critical), `sellers.db`, `shipping.db`, `reviews.db` |
| Cache | `@Cacheable("item-detail")` key=`itemId` TTL=300s |

**Path params:**

| Param | Type | Pattern | Description |
|---|---|---|---|
| `itemId` | string | `MLI-\d{9}` | Unique item identifier |

**Query params:** none

**Request headers:** `Accept: application/json`

**Success — 200 (full):**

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

**Success — 200 (partial, shipping unavailable):**

```json
{
  "data": {
    "itemId": "MLI-750925654",
    "title": "Smartphone Samsung Galaxy S24 Ultra 256GB Negro",
    "pricing": { "...": "..." },
    "seller": { "...": "..." },
    "shipping": null,
    "reviews": { "...": "..." }
  },
  "warnings": ["shipping data temporarily unavailable"]
}
```

**Error responses:**

| Status | `error` | Condition |
|---|---|---|
| 404 | `NOT_FOUND` | Item not found or `status = DELETED` |
| 500 | `INTERNAL_SERVER_ERROR` | `products.db` or `pricing.db` failure |

---

#### EP-03 — `GET /api/v1/items/{itemId}/reviews`

| Property | Value |
|---|---|
| Auth | None — public |
| Controller method | `BuyerItemController.getReviews(String itemId, Pageable pageable)` |
| DBs | `reviews.db` |
| Cache | `@Cacheable("item-reviews")` key=`itemId+page+size` TTL=120s |

**Path params:**

| Param | Type | Description |
|---|---|---|
| `itemId` | string | Unique item identifier |

**Query params:**

| Param | Type | Default | Max | Validation |
|---|---|---|---|---|
| `page` | int | 0 | — | `@Min(0)` |
| `size` | int | 20 | 100 | `@Min(1) @Max(100)` |
| `sort` | string | `createdAt,desc` | — | Field must exist on `ReviewEntity` |

**Success — 200:**

```json
{
  "content": [
    {
      "reviewId": "RVW-00441",
      "rating": 5,
      "comment": "Excelente producto, llegó antes de lo esperado.",
      "buyerAlias": "comprador_2847",
      "createdAt": "2025-02-14T09:30:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1832,
  "totalPages": 92
}
```

**Error responses:**

| Status | `error` | Condition |
|---|---|---|
| 400 | `VALIDATION_ERROR` | `size` > 100 or `page` < 0 |
| 404 | `NOT_FOUND` | Item not found |
| 500 | `INTERNAL_SERVER_ERROR` | `reviews.db` failure |

---

#### EP-04 — `POST /api/v1/items/{itemId}/reviews`

| Property | Value |
|---|---|
| Auth | `ROLE_BUYER` — JWT required |
| Controller method | `BuyerItemController.submitReview(String itemId, CreateReviewRequest, Authentication)` |
| DBs | `reviews.db` (write), `products.db` (existence check) |

**Path params:**

| Param | Type | Description |
|---|---|---|
| `itemId` | string | Item to review |

**Request headers:** `Authorization: Bearer <jwt>`, `Content-Type: application/json`

**Request body:**

| Field | Type | Required | Constraints |
|---|---|---|---|
| `rating` | int | yes | `@Min(1) @Max(5)` |
| `comment` | string | no | `@Size(max=2000)` |

```json
{
  "rating": 5,
  "comment": "Producto increíble. La pantalla es espectacular y la batería dura todo el día."
}
```

**Success — 201:**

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

**Error responses:**

| Status | `error` | Condition |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Rating out of 1–5 range or comment too long |
| 401 | `UNAUTHORIZED` | Missing, invalid, or expired JWT |
| 404 | `NOT_FOUND` | Item not found or deleted |
| 500 | `INTERNAL_SERVER_ERROR` | `reviews.db` write failure |

---

#### EP-05 — `POST /api/v1/seller/items`

| Property | Value |
|---|---|
| Auth | `ROLE_SELLER` — JWT required |
| Controller method | `SellerItemController.createItem(CreateItemRequest, Authentication)` |
| DBs | `products.db` (write), `pricing.db` (write) |

**Request headers:** `Authorization: Bearer <jwt>`, `Content-Type: application/json`

**Request body — `CreateItemRequest`:**

| Field | Type | Required | Constraints |
|---|---|---|---|
| `title` | string | yes | `@NotBlank @Size(min=10, max=255)` |
| `category` | string | yes | `@NotBlank` |
| `condition` | string | yes | enum: `NEW`, `USED`, `REFURBISHED` |
| `stock` | int | yes | `@Min(0)` |
| `attributes` | array | no | each item: `name` + `value` strings |
| `images` | array | no | each item: `url` string + `isPrimary` boolean |
| `pricing.originalPrice` | decimal | yes | `@DecimalMin("0.01")` |
| `pricing.salePrice` | decimal | yes | `@DecimalMin("0.01")`, ≤ `originalPrice` |
| `pricing.currency` | string | yes | `@NotBlank` e.g. `ARS` |
| `pricing.installments.quantity` | int | no | `@Min(1)` |
| `pricing.installments.hasInterest` | boolean | no | — |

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
    "installments": { "quantity": 6, "hasInterest": false }
  }
}
```

**Success — 201:**

Response header: `Location: /api/v1/items/MLI-750925655`

```json
{
  "itemId": "MLI-750925655",
  "title": "Auriculares Inalámbricos Sony WH-1000XM5 Negro",
  "status": "ACTIVE",
  "createdAt": "2025-03-09T10:05:00Z"
}
```

**Error responses:**

| Status | `error` | Condition |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Bean validation failure on any field |
| 401 | `UNAUTHORIZED` | Missing, invalid, or expired JWT |
| 403 | `FORBIDDEN` | JWT role is not `SELLER` |
| 500 | `INTERNAL_SERVER_ERROR` | DB write failure |

---

#### EP-06 — `GET /api/v1/seller/items`

| Property | Value |
|---|---|
| Auth | `ROLE_SELLER` — JWT required |
| Controller method | `SellerItemController.listItems(Pageable, String status, Authentication)` |
| DBs | `products.db` (read), `pricing.db` (read via projection) |

**Request headers:** `Authorization: Bearer <jwt>`

**Query params:**

| Param | Type | Default | Max | Description |
|---|---|---|---|---|
| `page` | int | 0 | — | Zero-based page index |
| `size` | int | 20 | 100 | Page size |
| `status` | string | — | — | Optional filter: `ACTIVE`, `PAUSED` |

**Success — 200:**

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

**Error responses:**

| Status | `error` | Condition |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Invalid pagination params |
| 401 | `UNAUTHORIZED` | Missing or invalid JWT |
| 403 | `FORBIDDEN` | JWT role is not `SELLER` |

---

#### EP-07 — `GET /api/v1/seller/items/{itemId}`

| Property | Value |
|---|---|
| Auth | `ROLE_SELLER` + ownership |
| Controller method | `SellerItemController.getItem(String itemId, Authentication)` |
| DBs | `products.db` (read), `pricing.db` (read) |

**Path params:** `itemId` — item identifier

**Request headers:** `Authorization: Bearer <jwt>`

**Success — 200:**

```json
{
  "itemId": "MLI-750925654",
  "sellerId": "SLR-001",
  "title": "Smartphone Samsung Galaxy S24 Ultra 256GB Negro",
  "status": "ACTIVE",
  "category": "SMARTPHONES",
  "condition": "NEW",
  "stock": 42,
  "attributes": [{ "name": "RAM", "value": "12 GB" }],
  "images": [{ "id": "IMG-001", "url": "https://cdn.example.com/MLI-750925654-1.jpg", "isPrimary": true }],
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

**Error responses:**

| Status | `error` | Condition |
|---|---|---|
| 401 | `UNAUTHORIZED` | Missing or invalid JWT |
| 403 | `FORBIDDEN` | Item belongs to a different seller |
| 404 | `NOT_FOUND` | Item not found or `status = DELETED` |

---

#### EP-08 — `PUT /api/v1/seller/items/{itemId}`

| Property | Value |
|---|---|
| Auth | `ROLE_SELLER` + ownership |
| Controller method | `SellerItemController.updateItem(String itemId, UpdateItemRequest, Authentication)` |
| DBs | `products.db` (write), `pricing.db` (write) |
| Cache eviction | `@CacheEvict("item-detail")` key=`itemId` |

**Path params:** `itemId` — item identifier

**Request headers:** `Authorization: Bearer <jwt>`, `Content-Type: application/json`

**Request body — `UpdateItemRequest`:**

Same field rules as `CreateItemRequest`. All top-level fields are required for a full replacement.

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
    "installments": { "quantity": 18, "hasInterest": false }
  }
}
```

**Success — 200:** Same schema as `GET /api/v1/seller/items/{itemId}` with updated values.

**Error responses:**

| Status | `error` | Condition |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Bean validation failure |
| 401 | `UNAUTHORIZED` | Missing or invalid JWT |
| 403 | `FORBIDDEN` | Ownership violation |
| 404 | `NOT_FOUND` | Item not found or deleted |
| 409 | `CONFLICT` | Concurrent modification detected |

---

#### EP-09 — `PATCH /api/v1/seller/items/{itemId}/stock`

| Property | Value |
|---|---|
| Auth | `ROLE_SELLER` + ownership |
| Controller method | `SellerItemController.updateStock(String itemId, UpdateStockRequest, Authentication)` |
| DBs | `products.db` (write) |
| Cache eviction | `@CacheEvict("item-detail")` key=`itemId` |

**Path params:** `itemId` — item identifier

**Request body:**

| Field | Type | Required | Constraints |
|---|---|---|---|
| `stock` | int | yes | `@Min(0)` |

```json
{ "stock": 0 }
```

**Success — 200:**

```json
{
  "itemId": "MLI-750925654",
  "stock": 0,
  "status": "PAUSED"
}
```

Status transitions applied by `ProductService`:
- `stock = 0` → `status = PAUSED`
- `stock > 0` and previous status was `PAUSED` → `status = ACTIVE`

**Error responses:**

| Status | `error` | Condition |
|---|---|---|
| 400 | `VALIDATION_ERROR` | `stock` < 0 |
| 401 | `UNAUTHORIZED` | Missing or invalid JWT |
| 403 | `FORBIDDEN` | Ownership violation |
| 404 | `NOT_FOUND` | Item not found or deleted |

---

#### EP-10 — `DELETE /api/v1/seller/items/{itemId}`

| Property | Value |
|---|---|
| Auth | `ROLE_SELLER` + ownership |
| Controller method | `SellerItemController.deleteItem(String itemId, Authentication)` |
| DBs | `products.db` (write — soft delete) |
| Cache eviction | `@CacheEvict("item-detail")` key=`itemId` |

**Path params:** `itemId` — item identifier

**Request headers:** `Authorization: Bearer <jwt>`

**Success — 204 No Content** (empty body)

Sets `status = DELETED`, `deleted_at = NOW()` on the `products` row. Record is not removed.

**Error responses:**

| Status | `error` | Condition |
|---|---|---|
| 401 | `UNAUTHORIZED` | Missing or invalid JWT |
| 403 | `FORBIDDEN` | Ownership violation |
| 404 | `NOT_FOUND` | Item not found or already deleted |

---

## 3. Database Schema

> All databases use SQLite 3 with WAL journal mode. Each database file is owned exclusively
> by its corresponding Spring Data JPA `EntityManagerFactory`. Cross-database joins are
> performed in the application layer (not at the SQL level) by `ItemAggregatorService`.

### 3.1 `products.db`

#### Table: `products`

```sql
CREATE TABLE products (
    id            INTEGER      PRIMARY KEY AUTOINCREMENT,
    item_id       TEXT         NOT NULL UNIQUE,               -- e.g. MLI-750925654
    seller_id     TEXT         NOT NULL,                      -- FK by convention to sellers.db
    title         TEXT         NOT NULL,
    category      TEXT         NOT NULL,
    condition     TEXT         NOT NULL CHECK (condition IN ('NEW','USED','REFURBISHED')),
    status        TEXT         NOT NULL DEFAULT 'ACTIVE'
                               CHECK (status IN ('ACTIVE','PAUSED','DELETED')),
    stock         INTEGER      NOT NULL DEFAULT 0 CHECK (stock >= 0),
    created_at    TEXT         NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
    updated_at    TEXT         NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
    deleted_at    TEXT         NULL
);

CREATE INDEX idx_products_item_id    ON products(item_id);
CREATE INDEX idx_products_seller_id  ON products(seller_id);
CREATE INDEX idx_products_status     ON products(status);
CREATE INDEX idx_products_cat_status ON products(category, status);
```

#### Table: `product_attributes`

```sql
CREATE TABLE product_attributes (
    id         INTEGER  PRIMARY KEY AUTOINCREMENT,
    item_id    TEXT     NOT NULL REFERENCES products(item_id) ON DELETE CASCADE,
    name       TEXT     NOT NULL,
    value      TEXT     NOT NULL
);

CREATE INDEX idx_attrs_item_id ON product_attributes(item_id);
```

#### Table: `product_images`

```sql
CREATE TABLE product_images (
    id          INTEGER  PRIMARY KEY AUTOINCREMENT,
    image_id    TEXT     NOT NULL UNIQUE,                     -- e.g. IMG-001
    item_id     TEXT     NOT NULL REFERENCES products(item_id) ON DELETE CASCADE,
    url         TEXT     NOT NULL,
    is_primary  INTEGER  NOT NULL DEFAULT 0 CHECK (is_primary IN (0,1)),
    sort_order  INTEGER  NOT NULL DEFAULT 0
);

CREATE INDEX idx_images_item_id ON product_images(item_id);
```

---

### 3.2 `pricing.db`

#### Table: `pricing`

```sql
CREATE TABLE pricing (
    id                   INTEGER  PRIMARY KEY AUTOINCREMENT,
    item_id              TEXT     NOT NULL UNIQUE,            -- references products.item_id
    original_price       REAL     NOT NULL CHECK (original_price > 0),
    sale_price           REAL     NOT NULL CHECK (sale_price > 0),
    currency             TEXT     NOT NULL DEFAULT 'ARS',
    discount_percentage  REAL     NOT NULL DEFAULT 0
                                  CHECK (discount_percentage >= 0 AND discount_percentage <= 100),
    updated_at           TEXT     NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now'))
);

CREATE INDEX idx_pricing_item_id ON pricing(item_id);
```

#### Table: `installments`

```sql
CREATE TABLE installments (
    id           INTEGER  PRIMARY KEY AUTOINCREMENT,
    item_id      TEXT     NOT NULL REFERENCES pricing(item_id) ON DELETE CASCADE,
    quantity     INTEGER  NOT NULL CHECK (quantity >= 1),
    amount       REAL     NOT NULL CHECK (amount > 0),       -- sale_price / quantity
    has_interest INTEGER  NOT NULL DEFAULT 0 CHECK (has_interest IN (0,1))
);

CREATE INDEX idx_installments_item_id ON installments(item_id);
```

---

### 3.3 `sellers.db`

#### Table: `sellers`

```sql
CREATE TABLE sellers (
    id                      INTEGER  PRIMARY KEY AUTOINCREMENT,
    seller_id               TEXT     NOT NULL UNIQUE,         -- e.g. SLR-001
    email                   TEXT     NOT NULL UNIQUE,
    password_hash           TEXT     NOT NULL,               -- BCrypt hash
    display_name            TEXT     NOT NULL,
    reputation_level        TEXT     NOT NULL DEFAULT 'NEW'
                                     CHECK (reputation_level IN ('NEW','BRONZE','SILVER','GOLD','PLATINUM')),
    positive_rating_percent REAL     NOT NULL DEFAULT 0.0
                                     CHECK (positive_rating_percent >= 0 AND positive_rating_percent <= 100),
    total_sales             INTEGER  NOT NULL DEFAULT 0 CHECK (total_sales >= 0),
    created_at              TEXT     NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
    updated_at              TEXT     NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now'))
);

CREATE INDEX idx_sellers_seller_id ON sellers(seller_id);
CREATE INDEX idx_sellers_email     ON sellers(email);
```

---

### 3.4 `shipping.db`

#### Table: `shipping_options`

```sql
CREATE TABLE shipping_options (
    id                      INTEGER  PRIMARY KEY AUTOINCREMENT,
    item_id                 TEXT     NOT NULL UNIQUE,         -- references products.item_id
    is_free                 INTEGER  NOT NULL DEFAULT 0 CHECK (is_free IN (0,1)),
    estimated_delivery_days INTEGER  NOT NULL DEFAULT 3 CHECK (estimated_delivery_days >= 0)
);

CREATE INDEX idx_shipping_item_id ON shipping_options(item_id);
```

#### Table: `shipping_methods`

```sql
CREATE TABLE shipping_methods (
    id           INTEGER  PRIMARY KEY AUTOINCREMENT,
    method_id    TEXT     NOT NULL UNIQUE,                    -- e.g. SHP-STD
    item_id      TEXT     NOT NULL REFERENCES shipping_options(item_id) ON DELETE CASCADE,
    name         TEXT     NOT NULL,
    cost         REAL     NOT NULL DEFAULT 0.0 CHECK (cost >= 0)
);

CREATE INDEX idx_methods_item_id ON shipping_methods(item_id);
```

---

### 3.5 `reviews.db`

#### Table: `reviews`

```sql
CREATE TABLE reviews (
    id           INTEGER  PRIMARY KEY AUTOINCREMENT,
    review_id    TEXT     NOT NULL UNIQUE,                    -- e.g. RVW-00441
    item_id      TEXT     NOT NULL,                          -- references products.item_id
    rating       INTEGER  NOT NULL CHECK (rating >= 1 AND rating <= 5),
    comment      TEXT     NULL,
    buyer_alias  TEXT     NOT NULL,
    created_at   TEXT     NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now'))
);

CREATE INDEX idx_reviews_item_id     ON reviews(item_id);
CREATE INDEX idx_reviews_item_rating ON reviews(item_id, rating);
CREATE INDEX idx_reviews_created_at  ON reviews(item_id, created_at DESC);
```

---

### 3.6 Cross-Database Entity Relationship Diagram

All relationships across databases are logical only — enforced at the application layer,
not as SQL foreign key constraints between files.

```
  products.db                  pricing.db
  ┌─────────────────────┐      ┌─────────────────────────┐
  │      products       │      │        pricing          │
  │─────────────────────│      │─────────────────────────│
  │ item_id  (PK/UQ)   │─────►│ item_id  (UQ)           │
  │ seller_id           │      │ original_price           │
  │ title               │      │ sale_price               │
  │ category            │      │ currency                 │
  │ condition           │      │ discount_percentage      │
  │ status              │      └────────────┬────────────┘
  │ stock               │                   │ 1:1
  │ created_at          │      ┌────────────▼────────────┐
  │ updated_at          │      │      installments       │
  │ deleted_at          │      │─────────────────────────│
  └──────────┬──────────┘      │ item_id  (FK)           │
             │ 1:N             │ quantity                 │
  ┌──────────▼──────────┐      │ amount                  │
  │  product_attributes │      │ has_interest            │
  │─────────────────────│      └─────────────────────────┘
  │ item_id  (FK)       │
  │ name                │
  │ value               │
  └─────────────────────┘
             │ 1:N
  ┌──────────▼──────────┐
  │   product_images    │
  │─────────────────────│
  │ image_id  (UQ)      │
  │ item_id  (FK)       │
  │ url                 │
  │ is_primary          │
  │ sort_order          │
  └─────────────────────┘

  sellers.db                   shipping.db
  ┌─────────────────────┐      ┌─────────────────────────┐
  │       sellers       │      │    shipping_options     │
  │─────────────────────│      │─────────────────────────│
  │ seller_id  (PK/UQ) │◄─────│ item_id  (UQ)           │
  │ email  (UQ)         │ app  │ is_free                 │
  │ password_hash       │layer │ estimated_delivery_days │
  │ display_name        │      └────────────┬────────────┘
  │ reputation_level    │                   │ 1:N
  │ positive_rating_pct │      ┌────────────▼────────────┐
  │ total_sales         │      │    shipping_methods     │
  └─────────────────────┘      │─────────────────────────│
                               │ method_id  (UQ)         │
  reviews.db                   │ item_id  (FK)           │
  ┌─────────────────────┐      │ name                    │
  │       reviews       │      │ cost                    │
  │─────────────────────│      └─────────────────────────┘
  │ review_id  (PK/UQ) │
  │ item_id    ─────────┼──────── (logical ref → products.item_id)
  │ rating              │
  │ comment             │
  │ buyer_alias         │
  │ created_at          │
  └─────────────────────┘

  Cross-DB references (application-layer enforced):
  ─────────────────────────────────────────────────
  products.item_id  ──► pricing.item_id        (1:1)
  products.item_id  ──► shipping_options.item_id (1:1)
  products.item_id  ──► reviews.item_id         (1:N)
  products.seller_id ──► sellers.seller_id      (N:1)
```

---

## 4. Design Decisions

### 4.1 One SQLite File Per Domain (Not a Single Database)

**Decision:** Each of the five domains (products, pricing, sellers, shipping, reviews) has its
own `.db` file with its own Spring Data JPA `EntityManagerFactory` and `TransactionManager`.

**Rationale:**

- **Domain isolation.** Each domain's schema can evolve independently. Adding a column to
  `pricing.db` does not require a migration on `products.db` and carries no risk of touching
  unrelated tables.

- **Independent failure surface.** A corrupt or locked `shipping.db` does not affect the
  ability to read from `products.db`. This is what enables the partial aggregation strategy
  described in §4.2.

- **Mirrors a microservice boundary.** In a real MercadoLibre-scale system, each domain would
  be its own service with its own database. One file per domain preserves that conceptual
  boundary inside a single JAR, making a future split-out straightforward.

- **Transaction scoping.** SQLite file locks are per-file. Write transactions in `pricing.db`
  do not contend with concurrent reads in `products.db`.

**Trade-off accepted:** Cross-domain joins must happen in Java, not SQL. The `ItemAggregatorService`
is the designated place for this join logic. N+1 query patterns are prevented by keeping
aggregation at the application tier and using `CompletableFuture.allOf()` for fan-out.

---

### 4.2 Aggregation Strategy — Parallel Fan-Out via `CompletableFuture.allOf()`

**Decision:** The buyer item detail endpoint (`GET /api/v1/items/{itemId}`) fires all five
domain service calls concurrently using `CompletableFuture.supplyAsync()` on a shared
executor, joined with `CompletableFuture.allOf()`.

**Rationale:**

- **Latency.** With five sequential SQLite reads the total latency is `sum(t1..t5)`. With
  parallel fan-out the latency is `max(t1..t5)`. Since SQLite reads are fast but not zero,
  the difference is meaningful on slower hardware.

- **Resilience boundary.** Wrapping non-critical futures with `.exceptionally()` isolates
  failures from shipping and reviews without cancelling the product and pricing reads.

**Critical vs. non-critical classification:**

| Domain | Classification | Reason |
|---|---|---|
| `products.db` | Critical | No item ID, no page — cannot render anything |
| `pricing.db` | Critical | Price is the primary buying signal |
| `sellers.db` | Non-critical | Seller info is supplementary; page still renders without it |
| `shipping.db` | Non-critical | Delivery estimates are informational |
| `reviews.db` | Non-critical | Review summary is secondary content |

**Failure behaviour for non-critical domains:**
1. Exception is caught by `.exceptionally()` on the individual future.
2. A warning string is appended to the `List<String> warnings` accumulator.
3. The corresponding field in `ItemDetailResponse` is set to `null`.
4. `CompletableFuture.allOf()` still completes normally.
5. HTTP 200 is returned with the partial payload.

**Sequential alternative considered and rejected:** A sequential strategy is simpler to
implement but doubles or triples response time. Given that this is a BFF (latency-sensitive),
parallel fan-out is the correct trade-off.

---

### 4.3 Caching Strategy

**Decision:** Spring Cache with Caffeine in-memory cache is used. Two named caches are defined.

| Cache Name | Endpoint | Key | TTL | Eviction Trigger |
|---|---|---|---|---|
| `item-detail` | `GET /api/v1/items/{itemId}` | `itemId` | 300 seconds | Any seller mutation on that `itemId` |
| `item-reviews` | `GET /api/v1/items/{itemId}/reviews` | `itemId + "-" + page + "-" + size` | 120 seconds | New review submission |

**Rationale for TTL values:**

- `item-detail` (5 min): Product detail pages are read-heavy and change infrequently. A 5-minute
  stale window is acceptable for buyer-facing content and provides meaningful DB offload.

- `item-reviews` (2 min): Reviews accumulate more frequently than product data, so a shorter
  TTL keeps the list reasonably fresh without hammering `reviews.db` on every request.

**Eviction on mutation:** `@CacheEvict` annotations on all seller write methods ensure that
a seller who updates their listing sees fresh data immediately after the next GET, rather
than receiving a stale cached response.

**Cache scope:** In-process only. Caffeine is a local cache. Multiple JVM instances would have
independent caches. This is acceptable because the functional spec specifies a single deployable
JAR — horizontal scaling is out of scope.

---

### 4.4 Error Handling When a Database Is Unavailable

**Decision:** Two-tier error handling strategy based on domain criticality.

**Tier 1 — Critical domains (`products.db`, `pricing.db`):**

1. `@Retryable(maxAttempts=3, backoff=@Backoff(delay=200))` on `ProductService.findById()`
   and `PricingService.findByItemId()`.
2. After three failed attempts, the exception propagates out of `CompletableFuture.allOf()`.
3. `GlobalExceptionHandler` catches it and returns HTTP 500 with a standard `ErrorResponse`.
4. No partial response is returned — an item page without a product or price is meaningless.

**Tier 2 — Non-critical domains (`sellers.db`, `shipping.db`, `reviews.db`):**

1. Each `supplyAsync` call is chained with `.exceptionally(ex -> { warnings.add(...); return null; })`.
2. The exception is logged at WARN level with the domain name and original message.
3. A Resilience4j `CircuitBreaker` wraps the call: after 5 failures in a 10s window, the
   circuit opens and subsequent calls fail immediately (no DB connection attempt) for 30s.
4. The circuit breaker's fallback also returns `null` and appends a warning.
5. HTTP 200 is returned with the available data and the `warnings` array populated.

**Logging convention:**

```
WARN [ItemAggregatorService] Non-critical domain 'shipping' failed for item MLI-750925654: <exception message>
```

---

## 5. Dependencies & Libraries

### 5.1 Runtime Dependencies

| Library | Group / Artifact | Version | Purpose |
|---|---|---|---|
| Java | — | 17 LTS (minimum) | Language runtime; records, sealed classes, pattern matching |
| Spring Boot | `org.springframework.boot:spring-boot-starter-web` | 3.2.x | HTTP server (embedded Tomcat), MVC, auto-configuration |
| Spring Data JPA | `org.springframework.boot:spring-boot-starter-data-jpa` | 3.2.x | Repository abstraction, `Pageable`, `@Query` |
| Hibernate ORM | (transitive via Spring Data JPA) | 6.4.x | JPA provider; `@Where`, `@BatchSize` |
| Xerial SQLite JDBC | `org.xerial:sqlite-jdbc` | 3.45.x | SQLite JDBC driver |
| Hibernate SQLite Dialect | `org.hibernate.orm:hibernate-community-dialects` | 6.4.x | `SQLiteDialect` for Hibernate 6 |
| Spring Security | `org.springframework.boot:spring-boot-starter-security` | 3.2.x | Filter chain, `@PreAuthorize`, role enforcement |
| JJWT API | `io.jsonwebtoken:jjwt-api` | 0.12.x | JWT contract interfaces |
| JJWT Impl | `io.jsonwebtoken:jjwt-impl` | 0.12.x | HS256 signing and parsing (runtime scope) |
| JJWT Jackson | `io.jsonwebtoken:jjwt-jackson` | 0.12.x | JSON serialization for JWT (runtime scope) |
| Spring Cache | `org.springframework.boot:spring-boot-starter-cache` | 3.2.x | `@Cacheable`, `@CacheEvict` abstraction |
| Caffeine | `com.github.ben-manes.caffeine:caffeine` | 3.1.x | In-memory cache implementation (TTL, max size) |
| MapStruct | `org.mapstruct:mapstruct` | 1.5.x | Compile-time entity ↔ DTO mapping |
| Jakarta Validation | `org.springframework.boot:spring-boot-starter-validation` | 3.2.x | `@Valid`, `@NotBlank`, `@Min`, `@Max`, `@Size` |
| Resilience4j | `io.github.resilience4j:resilience4j-spring-boot3` | 2.2.x | Circuit breaker for non-critical DB calls |
| Spring Retry | `org.springframework.retry:spring-retry` | 2.0.x | `@Retryable` for critical domain services |
| SpringDoc OpenAPI | `org.springdoc:springdoc-openapi-starter-webmvc-ui` | 2.3.x | Swagger UI at `/swagger-ui.html` |
| BCrypt | (transitive via Spring Security) | — | Password hashing for seller authentication |

### 5.2 Build / Annotation Processors

| Library | Group / Artifact | Version | Scope |
|---|---|---|---|
| MapStruct Processor | `org.mapstruct:mapstruct-processor` | 1.5.x | `annotationProcessor` — generates mapper implementations at compile time |
| Lombok (optional) | `org.projectlombok:lombok` | 1.18.x | `annotationProcessor` — only if Java records are insufficient for some entity boilerplate |

### 5.3 Test Dependencies

| Library | Group / Artifact | Version | Purpose |
|---|---|---|---|
| Spring Boot Test | `org.springframework.boot:spring-boot-starter-test` | 3.2.x | `MockMvc`, `@SpringBootTest`, context loading |
| JUnit 5 | (transitive via Spring Boot Test) | 5.10.x | `@Test`, `@ParameterizedTest`, `@BeforeEach` |
| Mockito | (transitive via Spring Boot Test) | 5.x | `@Mock`, `@InjectMocks`, `when/then` |
| Mockito BDD | `org.mockito:mockito-core` | 5.x | `given/willReturn` BDD-style stubbing |
| Spring Security Test | `org.springframework.security:spring-security-test` | 6.2.x | `@WithMockUser`, `SecurityMockMvcRequestPostProcessors` |
| SQLite JDBC (test) | `org.xerial:sqlite-jdbc` | 3.45.x | In-process SQLite file per test (no Testcontainers needed) |
| AssertJ | (transitive via Spring Boot Test) | 3.25.x | Fluent assertions |

> **Note on Testcontainers:** Because SQLite is an embedded file-based database, Testcontainers
> is not required for integration tests. Each integration test creates a temporary `.db` file
> via `@TempDir` and a dedicated `DataSource` bean, then deletes it after the test run.

### 5.4 Build Tool Configuration

**Maven (recommended):**

```xml
<properties>
    <java.version>17</java.version>
    <mapstruct.version>1.5.5.Final</mapstruct.version>
    <jjwt.version>0.12.5</jjwt.version>
    <sqlite.version>3.45.3.0</sqlite.version>
    <springdoc.version>2.3.0</springdoc.version>
    <resilience4j.version>2.2.0</resilience4j.version>
</properties>
```

**Compiler plugin — required for MapStruct + Lombok co-existence:**

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <source>17</source>
        <target>17</target>
        <annotationProcessorPaths>
            <path>
                <groupId>org.mapstruct</groupId>
                <artifactId>mapstruct-processor</artifactId>
                <version>${mapstruct.version}</version>
            </path>
        </annotationProcessorPaths>
    </configuration>
</plugin>
```

### 5.5 `application.yml` DataSource Configuration Skeleton

```yaml
spring:
  datasource:
    product:
      url: jdbc:sqlite:./data/products.db
      driver-class-name: org.sqlite.JDBC
    pricing:
      url: jdbc:sqlite:./data/pricing.db
      driver-class-name: org.sqlite.JDBC
    seller:
      url: jdbc:sqlite:./data/sellers.db
      driver-class-name: org.sqlite.JDBC
    shipping:
      url: jdbc:sqlite:./data/shipping.db
      driver-class-name: org.sqlite.JDBC
    review:
      url: jdbc:sqlite:./data/reviews.db
      driver-class-name: org.sqlite.JDBC
  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
  cache:
    type: caffeine
    caffeine:
      spec: maximumSize=1000,expireAfterWrite=300s

server:
  compression:
    enabled: true
    mime-types: application/json
    min-response-size: 1024

jwt:
  secret: ${JWT_SECRET}           # minimum 256-bit key — from environment variable
  expiry-days: 90

resilience4j:
  circuitbreaker:
    instances:
      shipping-db:
        slidingWindowSize: 5
        failureRateThreshold: 60
        waitDurationInOpenState: 30s
      reviews-db:
        slidingWindowSize: 5
        failureRateThreshold: 60
        waitDurationInOpenState: 30s
```

---

*End of Technical Specification*
