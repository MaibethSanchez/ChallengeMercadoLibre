Review all specs in /docs/ and generate a detailed implementation plan.
After analysis, save the plan to /docs/PLAN.md with the following structure:

1. **Project Overview** — one-paragraph summary of what is being built

2. **Phases & Milestones**
   - Break work into sequential phases (e.g. Maven setup, Spring Boot core, REST API, CRUD, Spring Security + JWT, testing)
   - Each phase must include: goal, tasks list, and estimated effort (hours or days)

3. **Task Breakdown**
   - For each task: description, dependencies on other tasks, and acceptance criteria
   - Include the Spring layer involved (Controller, Service, Repository, Entity)

4. **File & Folder Structure** — proposed Maven project layout following DDD layers:
   - `config/` — DataSource configs, Security, Cache
   - `domain/` — entity, repository, service, dto per domain
   - `application/` — aggregator services
   - `presentation/` — controllers
   - `security/` — JwtFilter, JwtUtil, SecurityConfig
   - `shared/` — exception handlers, response wrappers

5. **Implementation Order** — prioritized sequence explaining why each phase
   comes before the next

6. **Risks & Mitigations** — at least 3 technical risks with mitigation strategies
   - Include Java/Spring-specific risks (e.g. multi-DataSource JPA config, SQLite WAL concurrency, JWT filter chain ordering)

7. **Definition of Done** — checklist to consider the project complete

Rules:
- Base the plan strictly on /docs/spec-funcional.md and /docs/spec-tecnica.md
- Do not invent features not present in the specs
- Save the final output exclusively to /docs/PLAN.md
