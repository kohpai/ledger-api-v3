---
type: decision
decision: 2
outcome: accepted
status: draft
updated: 2026-09-02
tags: [decision, security, multi-tenancy, rls]
sources:
  - src/main/resources/db/migration/V2__enable_rls.sql
  - src/main/resources/db/migration/V3__set_user_id_before_insert.sql
  - src/main/kotlin/org/forestware/expenseledger/application/RlsAspect.kt
---

# 0002 — Row-Level Security for tenant isolation

**Outcome:** accepted (inferred from code; not recorded elsewhere).

## Context

Every [[App User]]'s data must be invisible to every other user. The
alternative of threading `user_id` through every repository call and every
query is error-prone: one forgotten `WHERE` clause is a data leak, and it
pollutes the domain model with a tenancy concern.

## Decision

Enforce isolation in Postgres with **Row-Level Security**:

- `ENABLE` + `FORCE` RLS on `account`, `category`, `transaction`.
- `USING (user_id = current_setting('app.current_user_id')::BIGINT)` policies.
- `RlsAspect` sets `app.current_user_id` (via `SET LOCAL`) before every
  `@Transactional` method.
- A `BEFORE INSERT` trigger stamps `user_id` from the session, so domain
  objects never carry it.

Full mechanism: [[Tenant Isolation]].

## Consequences

- Domain classes stay clean — no `user_id`, no owner navigation.
- Impossible to leak by forgetting a filter; the DB refuses.
- "Belongs to another user" collapses into `RESOURCE_NOT_FOUND`.
- Hard dependency on Postgres and on every DB-touching path going through a
  `@Transactional` boundary.
- Tests must run as a **non-superuser** role or `FORCE` is the only thing
  keeping RLS honest (`V0.1__create_app_user.sql`).
- Latent sharp edge: `RlsAspect` no-ops silently if the `AppUser` is missing
  ([[Model vs Code]] I3).

## Alternatives considered

- **Application-level filtering** (Hibernate `@Filter`, Spring Data
  specifications). Rejected — relies on developer discipline.
- **Schema-per-tenant / DB-per-tenant.** Overkill for a personal ledger;
  heavy migration and connection-pool cost.
