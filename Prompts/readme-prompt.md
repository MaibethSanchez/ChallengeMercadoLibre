Review all files in /docs/ and the full project source under /src/ and generate
a complete README.md saved to the project root.

The README must include:

## 1. Project Overview
- What the API does and who it is for (buyer vs seller)
- Technology stack: Java 17+, Spring Boot 3.x, SQLite, Spring Security + JWT,
  Caffeine Cache, MapStruct, SpringDoc OpenAPI 3

## 2. API Design
- Explain the BFF (Backend for Frontend) pattern and why it was chosen
- Describe the two consumer modes: buyer (read-only aggregation) and seller (full CRUD)
- Explain the domain separation across 5 SQLite databases
  (products, pricing, sellers, shipping, reviews)
- Describe the aggregation strategy using `CompletableFuture.allOf()` for parallel reads
- Explain the partial response pattern when a non-critical DB is unavailable

## 3. Main Endpoints
Provide a table with the following columns:
| Method | Path | Auth | Description |

Cover all buyer and seller endpoints including:
- `GET  /api/v1/items/{itemId}` — aggregated product detail (public)
- `GET  /api/v1/items` — search/list items (public)
- `GET  /api/v1/items/{itemId}/reviews` — paginated reviews (public)
- `POST /api/v1/auth/login` — obtain JWT token
- `POST /api/v1/seller/items` — create listing (JWT)
- `GET  /api/v1/seller/items/{itemId}` — get own listing (JWT)
- `PUT  /api/v1/seller/items/{itemId}` — full update (JWT)
- `PATCH /api/v1/seller/items/{itemId}/price` — update price (JWT)
- `PATCH /api/v1/seller/items/{itemId}/stock` — update stock (JWT)
- `DELETE /api/v1/seller/items/{itemId}` — delete listing (JWT)

Link to the full Swagger UI at: `http://localhost:8080/swagger-ui.html`

## 4. Setup Instructions
Provide step-by-step instructions for:

### Prerequisites
- Java 17+
- Maven 3.8+ or Gradle 8+

### Clone & Build
```bash
git clone <repo-url>
cd <project-folder>
./mvnw clean install
```

### Run the Application
```bash
./mvnw spring-boot:run
```

### Run with Seed Data
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=seed
```

### Run Tests
```bash
./mvnw test
```

### Environment Variables
List all required environment variables with description and example values:
- `JWT_SECRET` — HS256 signing key
- `JWT_EXPIRATION_MS` — token expiry in milliseconds (default: 86400000)
- `DB_BASE_PATH` — base directory for SQLite files (default: `./data`)

## 5. Project Structure
Include the folder layout with a one-line description per package:
```
src/main/java/com/company/bff/
├── config/        # DataSource, Security, Cache configuration
├── domain/        # JPA Entities, Repositories, Services, DTOs per domain
├── application/   # ItemAggregatorService (orchestrates domain services)
├── presentation/  # REST Controllers (buyer and seller)
├── security/      # JwtFilter, JwtUtil, SecurityConfig
└── shared/        # GlobalExceptionHandler, ApiResponse, ErrorResponse
```

## 6. Key Architectural Decisions
Explain the rationale behind each decision:
- **One SQLite DB per domain** — domain isolation, independent schema evolution
- **CompletableFuture.allOf() for aggregation** — parallel reads reduce latency
- **Partial response pattern** — buyer page loads even if shipping/reviews DB is down
- **Constructor injection only** — explicit dependencies, easier unit testing
- **@Profile("seed") for DataSeeder** — seed data never runs in production
- **MapStruct for DTO mapping** — compile-time mapping, no reflection overhead
- **Caffeine cache with TTL** — reduces SQLite read load on high-traffic buyer endpoints
- **Soft delete (status = DELETED)** — preserves data integrity and audit trail

## Constraints
- Base content strictly on /docs/spec-funcional.md, /docs/spec-tecnica.md, and /docs/PLAN.md
- Do not invent features not present in the specs
- All code snippets must be valid for Java 17+ and Spring Boot 3.x
- Save the final output exclusively to /README.md
