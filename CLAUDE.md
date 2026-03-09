# CLAUDE.md — Java Project Rules

## 1. Code Style & Types

- Use primitive types (`int`, `long`, `boolean`) over wrapper objects unless nullability is required. // Reduces boxing overhead and avoids NullPointerExceptions
- Forbid raw types and unchecked casts; declare explicit return types on all methods. // Ensures compile-time type safety and prevents ClassCastException at runtime
- Declare variables as `final` by default; only allow reassignment when strictly necessary. // Promotes immutability and makes data flow easier to reason about
- Use `record` for immutable data transfer objects and value holders. // Eliminates boilerplate (equals, hashCode, toString) and signals immutable intent
- Use `sealed` classes for restricted, closed hierarchies. // Enables exhaustive pattern matching and makes the type hierarchy explicit
- Avoid enums for behavior; use polymorphism or the strategy pattern instead. // Keeps enums as pure data and separates behavioral concerns into dedicated classes

## 2. Async & Error Handling

- Use `CompletableFuture` or virtual threads (Project Loom) over raw `Thread` or blocking calls. // Improves throughput and avoids blocking platform threads unnecessarily
- Every async operation must handle `.exceptionally()` or be wrapped in try/catch. // Prevents silent failures that are invisible in production logs
- Never swallow exceptions silently; always log or rethrow with context using custom exceptions. // Makes failure root causes traceable and diagnosable
- Use `CompletableFuture.allOf()` for concurrent independent async operations. // Maximizes parallelism and reduces total latency for independent tasks
- Define a custom exception hierarchy per domain module (e.g., `UserNotFoundException extends DomainException`). // Provides meaningful error semantics and enables precise error handling per layer

## 3. Methods & Logic

- Keep methods under 30 lines; extract private helpers if exceeded. // Keeps methods readable, testable, and focused on a single concern
- One method does one thing (Single Responsibility Principle). // Makes methods easier to test, reuse, and maintain independently
- Prefer pure methods; avoid side effects unless strictly necessary. // Reduces hidden coupling and makes behavior predictable and testable
- Replace magic numbers and strings with named constants or enums. // Improves readability and centralizes values that may need to change
- Return `Optional<T>` from public methods instead of `null`. // Forces callers to handle absence explicitly and eliminates NullPointerExceptions

## 4. Folder Architecture

Follow this Maven/Gradle standard structure:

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

- Keep each module self-contained with its own domain, application, infrastructure, and presentation layers. // Enables independent development, deployment, and testing of modules
- Keep `domain/` free of Spring or any framework dependency. // Preserves the purity of domain logic and enables framework-independent unit testing
- Implement interfaces defined in `domain/` inside `infrastructure/` (Dependency Inversion Principle). // Decouples business logic from I/O concerns and makes adapters swappable

## 5. Naming Conventions

- Name files and classes in `PascalCase`. // Follows Java language conventions and improves tooling compatibility
- Name methods and variables in `camelCase`. // Follows Java language conventions and ensures consistency across the codebase
- Name constants in `SCREAMING_SNAKE_CASE`. // Distinguishes constants from variables at a glance
- Name packages in lowercase with no underscores. // Follows Java package naming specification
- Prefix boolean variables with `is`, `has`, `should`, or `can`. // Signals boolean semantics and reads naturally in conditionals
- Name interfaces descriptively without an `I` prefix (e.g., `UserRepository`, not `IUserRepository`). // Avoids Hungarian notation and keeps names clean and intention-revealing
- Suffix DTOs with `Request`, `Response`, or `Dto` (e.g., `CreateUserRequest`, `UserResponse`). // Makes the role of each class immediately clear in the presentation layer
- Suffix use cases and services with `UseCase` or `Service` (e.g., `CreateUserUseCase`). // Clarifies the layer responsibility and improves searchability

## 6. Imports & Dependencies

- Forbid wildcard imports (`import java.util.*`). // Makes all dependencies explicit and prevents accidental name collisions
- Group imports in order: 1) Java built-ins, 2) third-party libraries, 3) internal modules. // Keeps import sections organized and readable
- Depend on abstractions (interfaces/ports), not concrete implementations. // Enables substitution, mocking in tests, and future implementation changes
- Use constructor injection only; never use field injection (`@Autowired` on fields is forbidden). // Makes dependencies explicit, final, and testable without a Spring context
- Forbid cross-module direct dependencies; modules communicate via interfaces or events. // Prevents tight coupling and preserves modular boundaries

## 7. Testing

- Write unit tests for every class in `application/` and `domain/`. // Ensures core business logic is verified independently of infrastructure
- Mirror test file names as `[ClassName]Test.java` under the `test/` directory. // Makes it trivial to locate tests for any given class
- Structure every test with Arrange-Act-Assert (AAA). // Improves readability and makes test intent immediately clear
- Mock only external dependencies (I/O, DB, APIs) using Mockito. // Keeps unit tests fast and isolated from infrastructure concerns
- Use JUnit 5 exclusively; prefer `@ParameterizedTest` for multiple input scenarios. // Reduces duplication and covers edge cases systematically
- Use `@SpringBootTest` with H2 or Testcontainers for integration tests. // Validates wiring and DB behavior in an environment close to production
- Maintain minimum 80% test coverage on `application/` and `domain/` layers. // Ensures critical business logic is protected against regressions

## 8. Security & Performance

- Never hardcode secrets; use environment variables or a secrets manager (e.g., AWS Secrets Manager, Vault). // Prevents credential leakage in version control and enables secure rotation
- Validate and sanitize all external inputs using Bean Validation (`@Valid`, `@NotNull`, `@Size`, etc.). // Blocks invalid or malicious data at the system boundary before it reaches business logic
- Avoid O(n²) loops on large datasets; prefer `HashMap`/`HashSet` for lookups. // Prevents performance degradation at scale
- Replace `System.out.println` with SLF4J structured logging (`log.info(...)`, `log.error(...)`). // Enables log level control, structured output, and integration with log aggregators
- Use `Optional` to handle nullable returns; never return raw `null` from public methods. // Forces explicit handling of absence and eliminates NullPointerExceptions in callers
- Use `Pageable` for database queries; never fetch unbounded collections. // Prevents memory exhaustion and slow queries on large tables
- Sanitize all user-generated content before persisting or returning it in responses. // Prevents XSS, injection attacks, and data integrity issues
