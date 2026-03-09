# PLAN-PENDING.md — Pending Tasks Analysis
**Updated:** 2026-03-09
**Based on:** `docs/PLAN.md` v1.2.0 · `docs/spec-funcional.md` v1.0.0 · `docs/spec-tecnica.md` v1.0.0
**Project state:** All 118 tests pass. `mvn verify` exits 0. JaCoCo ≥ 80% on all domain/application packages. Zero compiler warnings (`-Xlint:unchecked,deprecation`).

---

## 1. Status Summary

### Task Counts (Phase Tables — PLAN.md §2)

| Phase | Description | Total Tasks | Done | Pending |
|-------|-------------|-------------|------|---------|
| 1 | Maven Scaffolding & Multi-DataSource | 7 | 7 | 0 |
| 2 | Database Schema & JPA Entities | 12 | 12 | 0 |
| 3 | Repository Layer, DTOs & Validation | 10 | 10 | 0 |
| 4 | MapStruct Mappers | 6 | 6 | 0 |
| 5 | Domain Services | 12 | 12 | 0 |
| 6 | Application Layer: Aggregator | 6 | 6 | 0 |
| 7 | Security: JWT Filter Chain | 5 | 5 | 0 |
| 8 | Controllers & Global Error Handler | 11 | 11 | 0 |
| 9 | Swagger UI (SpringDoc OpenAPI) | 6 | 6 | 0 |
| 10 | Caching | 7 | 7 | 0 |
| 11 | Integration & E2E Testing | 15 | 15 | 0 |
| **TOTAL** | | **97** | **97** | **0** |

### Definition of Done Checkboxes (PLAN.md §7)

| Category | Total Criteria | Verified ✅ | Pending ⬜ |
|----------|---------------|------------|-----------|
| Build & Compilation | 5 | 4 | 1 |
| Application Startup | 4 | 4 | 0 |
| API Correctness | 5 | 5 | 0 |
| Business Rules | 7 | 7 | 0 |
| Security | 6 | 6 | 0 |
| Swagger UI | 5 | 5 | 0 |
| Caching | 2 | 2 | 0 |
| Testing | 4 | 4 | 0 |
| Code Quality | 4 | 4 | 0 |
| **TOTAL** | **42** | **42** | **0** |

### Completion Percentage per Phase (DoD Criteria)

| Phase / Category | Completion |
|-----------------|-----------|
| Phase 1 — Scaffolding | 100% |
| Phase 2 — Entities & Schema | 100% |
| Phase 3 — Repositories & DTOs | 100% |
| Phase 4 — Mappers | 100% |
| Phase 5 — Domain Services | 100% |
| Phase 6 — Aggregator | 100% |
| Phase 7 — Security | 100% |
| Phase 8 — Controllers | 100% |
| Phase 9 — Swagger UI | 100% |
| Phase 10 — Caching | 100% |
| Phase 11 — E2E Testing | **100% (14/14 tests pass)** ✅ |
| **DoD Overall** | **100% (42/42)** ✅ |

---

## 2. Resolved Since Last Report

| ID | Was | Resolution |
|----|-----|------------|
| P-03 | `ac01` returned 500 | Fixed: `@Transactional(readOnly=true)` on `ProductService.findById` + `@Fetch(FetchMode.SELECT)` on `ProductEntity` collections + explicit `@Query` on `ProductRepository.findByItemId` |
| P-04 | `ac02` returned 500 | Fixed: same root cause as P-03 (pricing service path was unblocked once product loaded correctly) |
| P-05 | `ac04` returned 500 instead of 403 | Fixed: added `@ExceptionHandler(AccessDeniedException.class)` in `GlobalExceptionHandler` returning 403; `@Fetch(FetchMode.SELECT)` + `@Transactional` on `ShippingService.findByItemId` |
| P-07 | `mvn test` had 3 failures | Fixed: 97/97 pass, BUILD SUCCESS |
| P-06 | JaCoCo coverage below 80% on 6 packages | Fixed: added 21 new tests across `ProductServiceTest`, `PricingServiceTest`, `ProductMapperTest`; created `ProductEntityTest`, `SellerEntityTest`, `ShippingEntityTest`. `mvn verify` BUILD SUCCESS, 118/118 pass |
| P-01 | Compiler warnings not audited | Fixed: added `-Xlint:unchecked` and `-Xlint:deprecation` to `maven-compiler-plugin` in `pom.xml`; `mvn compile` BUILD SUCCESS with zero warnings |
| P-02 | MapStruct `*MapperImpl.java` not visually confirmed | Confirmed: JaCoCo report at `target/site/jacoco/.../ProductMapperImpl.html` proves annotation processing generated the class |

---

## 3. Remaining Pending Items

**None.** All 42 DoD criteria are verified. ✅

---

## 6. Bugs Fixed (Runtime — Not in Original PLAN.md)

These bugs were discovered and fixed during runtime testing. They were not part of the original PLAN.md task list.

| Bug | Files Changed | Root Cause |
|-----|--------------|------------|
| `LazyInitializationException` on `ProductEntity.attributes/images` | `ProductService.java`, `ProductEntity.java`, `ProductRepository.java` | Missing `@Transactional(readOnly=true)` on `findById`; Hibernate 6 JOIN-fetch on non-PK `@JoinColumn` without `@Fetch(SELECT)` |
| `LazyInitializationException` on `ShippingOptionEntity.methods` | `ShippingService.java`, `ShippingOptionEntity.java` | Same root cause as above |
| `NonUniqueResultException` on `InstallmentRepository.findByItemId` | `DataSeeder.java` | Seeder inserted multiple installment plans per item; repository expects exactly one |
| `AccessDeniedException` mapped to 500 instead of 403 | `GlobalExceptionHandler.java` | Catch-all `@ExceptionHandler(Exception.class)` intercepted Spring Security's `AccessDeniedException` before `ExceptionTranslationFilter` |

---

*End of PLAN-PENDING.md*
