Review /docs/PLAN.md in detail and detect all pending tasks.

Analyze the plan and produce a report saved to /docs/PLAN-PENDING.md with the following structure:

1. **Pending Tasks Summary**
   - Total tasks in the plan
   - Total completed tasks
   - Total pending tasks
   - Completion percentage per phase

2. **Pending Tasks by Phase**
   For each phase, list every pending task with:
   - Task name and description
   - Spring layer involved (Controller, Service, Repository, Entity, Config, Security, Test)
   - Blocking dependencies (other tasks that must be completed first)
   - Estimated effort remaining (hours or days)
   - Priority: CRITICAL / HIGH / MEDIUM / LOW

3. **Critical Path**
   - Identify the sequence of pending tasks that, if delayed, would block the most other tasks
   - List them in order with their dependencies

4. **Blocked Tasks**
   - Tasks that cannot start because a dependency is not yet complete
   - For each blocked task: what is blocking it and when it can be unblocked

5. **Quick Wins**
   - Pending tasks with no blockers that can be started immediately
   - Sorted by estimated effort (shortest first)

6. **Risk Assessment of Pending Work**
   - Which pending tasks carry the highest technical risk in a Java/Spring Boot context
   - Specific risks per task: multi-DataSource JPA config, JWT filter chain,
     CompletableFuture aggregation, SQLite WAL concurrency, Caffeine cache setup,
     MapStruct mapper generation, MockMvc integration tests

Rules:
- Base the analysis strictly on /docs/PLAN.md, /docs/spec-funcional.md, and /docs/spec-tecnica.md
- Mark a task as complete only if it has explicit evidence of completion in the plan
- Do not invent tasks not present in the specs or the plan
- Save the final output exclusively to /docs/PLAN-PENDING.md
