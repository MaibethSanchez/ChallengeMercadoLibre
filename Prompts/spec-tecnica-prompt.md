Based on /docs/spec-funcional.md, generate a complete technical specification
and save it to /docs/spec-tecnica.md.
The document must include:

1. **System Architecture**
   - ASCII/text diagram of the BFF layers (HTTP handler → Spring Service → JPA Repository → SQLite)
   - Request lifecycle for both buyer (GET) and seller (CRUD) flows in Spring Boot

2. **REST API Specification**
   - For each endpoint: method, path, path/query params, request body,
     success response, error responses, and auth requirement (public vs JWT)
   - Include the Spring Controller class and method name for each endpoint

3. **Database Schema**
   - One section per SQLite DB (products, pricing, sellers, shipping, reviews)
   - Tables with column names, Java types, JPA annotations, constraints, and indexes
   - ERD in ASCII showing relationships across DBs

4. **Design Decisions**
   - Why SQLite per domain instead of a single DB
   - Aggregation strategy using `CompletableFuture.allOf()` (parallel) vs sequential
   - Caching approach with Spring Cache + Caffeine and TTL per endpoint
   - Error handling strategy when a DB is unavailable using `@RestControllerAdvice`

5. **Dependencies & Libraries**
   - Runtime: Java 17+, Spring Boot 3.x, Xerial SQLite JDBC (`sqlite-jdbc`),
     JJWT, Caffeine, MapStruct, Jakarta Bean Validation
   - Dev: JUnit 5, Mockito, MockMvc, Testcontainers, SpringDoc OpenAPI 3
   - Include version constraints where relevant (Maven/Gradle coordinates)

Use the functional spec as the single source of truth.
Do not add features not described there.
Output only the markdown file content, no explanations outside the document.
