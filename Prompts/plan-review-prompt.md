Review /docs/PLAN.md and perform a critical analysis. Check for:

1. **Circular dependencies** — tasks that depend on each other in a cycle
   - Pay special attention to Spring Bean circular injection between Services and Repositories

2. **Missing steps** — setup, Flyway/Liquibase migrations, Spring Security filter chain,
   `@RestControllerAdvice` global error handling, MapStruct mapper generation,
   or JUnit 5 / MockMvc testing steps that are implied by the specs but absent from the plan

3. **Unaddressed risks** — edge cases from the specs not covered in the risks section
   (e.g. SQLite WAL concurrency under parallel JPA DataSources, JWT expiration and refresh,
   partial aggregation failures in `CompletableFuture.allOf()`, Caffeine cache invalidation)

4. **Sequencing issues** — phases or tasks ordered in a way that would block progress
   - e.g. Spring Security config defined after Controllers, multi-DataSource setup after Repositories

5. **Gaps vs specs** — anything described in /docs/spec-funcional.md or
   /docs/spec-tecnica.md that has no corresponding task in the plan

For each issue found, apply the fix directly to the plan.
If no issues are found in a category, explicitly state "No issues found."
Save the revised plan back to /docs/PLAN.md.
Do not rewrite sections that have no issues.
