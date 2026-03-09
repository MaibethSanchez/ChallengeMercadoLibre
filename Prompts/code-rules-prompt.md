# code-rules.md — Prompt to Generate CLAUDE.md for Java Projects

Use the following prompt with Claude to generate a ready-to-use `CLAUDE.md` rules file
for a modern Java 17+ project.

---

## PROMPT

Generate a concise, technical `CLAUDE.md` rules file in English for a modern Java project (Java 17+).
The rules must be organized in the following sections.
Format each rule as a short imperative statement followed by a one-line rationale in a comment.

Example format:
```
- Use primitive types, not wrapper objects. // Reduces boxing overhead and avoids NullPointerExceptions
```

---

### 1. Code Style & Types

- Enforce use of primitive types (`int`, `long`, `boolean`) over wrapper objects (`Integer`, `Long`, `Boolean`) unless nullability is required
- Enforce strict typing: no raw types, no unchecked casts, explicit return types on all methods
- Prefer `final` variables; avoid reassignment unless necessary
- Use `record` for immutable data transfer objects and value holders
- Use `sealed` classes for restricted, closed hierarchies
- Avoid enums for behavior; use polymorphism or strategy pattern instead

---

### 2. Async & Error Handling

- Use `CompletableFuture` or virtual threads (Project Loom / Java 21) over raw `Thread` or blocking calls
- Every async operation must handle `.exceptionally()` or be wrapped in try/catch
- Never swallow exceptions silently; always log or rethrow with context using custom exceptions
- Use `CompletableFuture.allOf()` for concurrent independent async operations
- Define a custom exception hierarchy per domain module (e.g., `UserNotFoundException extends DomainException`)

---

### 3. Methods & Logic

- Max method length: 30 lines; extract private helpers if exceeded
- Single responsibility: one method does one thing
- Prefer pure methods; avoid side effects unless strictly necessary
- No magic numbers or strings; use named constants or enums
- Avoid `null` returns from public methods; use `Optional<T>` instead

---

### 4. Folder Architecture

Enforce this Maven/Gradle standard structure:

```
src/
├── main/java/com/company/app/
│   ├── application/       # Use cases, application services
│   ├── domain/            # Entities, value objects, domain services, ports (interfaces)
│   ├── infrastructure/    # DB repositories, external APIs, messaging adapters
│   ├── presentation/      # REST controllers, DTOs, request/response mappers
│   └── config/            # Spring config, beans, environment setup
└── test/java/com/company/app/
    ├── application/       # Unit tests for use cases
    ├── domain/            # Unit tests for domain logic
    ├── infrastructure/    # Integration tests
    └── presentation/      # Controller/API tests
```

Rules:
- Each module must be self-contained with its own domain, application, infrastructure, and presentation layers
- `domain/` must have zero dependencies on Spring or any framework
- `infrastructure/` implements interfaces defined in `domain/` (Dependency Inversion Principle)

---

### 5. Naming Conventions

- Files/Classes: `PascalCase`
- Methods/Variables: `camelCase`
- Constants: `SCREAMING_SNAKE_CASE`
- Packages: `lowercase` with no underscores
- Boolean variables: prefix with `is`, `has`, `should`, or `can`
- Interfaces: no `I` prefix; use descriptive names (`UserRepository`, not `IUserRepository`)
- DTOs: suffix with `Request`, `Response`, or `Dto` (e.g., `CreateUserRequest`, `UserResponse`)
- Use cases / services: suffix with `UseCase` or `Service` (e.g., `CreateUserUseCase`)

---

### 6. Imports & Dependencies

- No wildcard imports (`import java.util.*` is forbidden)
- Group imports: 1) Java built-ins, 2) third-party libraries, 3) internal modules
- Depend on abstractions (interfaces/ports), not concrete implementations
- Use constructor injection only; never use field injection (`@Autowired` on fields is forbidden)
- No cross-module direct dependencies; modules communicate via interfaces or events

---

### 7. Testing

- Every class in `application/` and `domain/` must have unit tests
- Test file naming: `[ClassName]Test.java` mirrored under `test/`
- Use Arrange-Act-Assert (AAA) pattern in every test
- Mock only external dependencies (I/O, DB, APIs) using Mockito
- Use JUnit 5 exclusively; prefer `@ParameterizedTest` for multiple input scenarios
- Integration tests must use `@SpringBootTest` and a dedicated test database (H2 or Testcontainers)
- Minimum coverage: 80% on `application/` and `domain/` layers

---

### 8. Security & Performance

- Never hardcode secrets; use environment variables or a secrets manager (e.g., AWS Secrets Manager, Vault)
- Validate and sanitize all external inputs using Bean Validation (`@Valid`, `@NotNull`, `@Size`, etc.)
- Avoid `O(n²)` loops on large datasets; prefer `HashMap`/`HashSet` for lookups
- No `System.out.println` in production code; use SLF4J with a structured logger (`log.info(...)`)
- Use `Optional` to handle nullable returns; never return raw `null` from public methods
- Prefer pagination (`Pageable`) over fetching unbounded collections from the database
- Sanitize all user-generated content before persisting or returning in responses

---

## OUTPUT INSTRUCTIONS

- Output must be a single ready-to-use `CLAUDE.md` file
- Each rule must be a short imperative sentence (e.g., "Use constructor injection only.")
- Each rule must include a one-line rationale as a comment (e.g., `// Makes dependencies explicit and testable`)
- Use Markdown headers for each section
- Do not include explanations outside the file content itself
