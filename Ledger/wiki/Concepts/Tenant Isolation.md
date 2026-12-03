---
type: concept
status: draft
updated: 2026-12-04
tags: [concept, security, multi-tenancy, rls]
sources:
  - src/main/resources/db/migration/V2__enable_rls.sql
  - src/main/resources/db/migration/V3__set_user_id_before_insert.sql
  - src/main/resources/db/migration/V11__add_balance_check.sql
  - src/main/kotlin/org/forestware/expenseledger/application/RlsAspect.kt
  - src/main/kotlin/org/forestware/expenseledger/application/CreateAppUserFilter.kt
  - src/main/kotlin/org/forestware/expenseledger/config/SecurityConfig.kt
  - src/test/kotlin/org/forestware/expenseledger/graphql/AccountAccessControlTest.kt
  - conversation 2026-10-24 (nullable single-row queries)
---

# Tenant Isolation

Every [[App User]] sees only their own [[Account]]s, [[Balance Check]]s,
[[Category]]s, and [[Transaction]]s. The isolation is enforced by **Postgres Row-Level
Security**, not by application query filters. No repository method has a
`user_id` parameter.

## Mechanism

1. **Identity → AppUser.** `CreateAppUserFilter` (a servlet filter) ensures an
   `app_user` row exists for the JWT `sub`. It is registered after
   `AuthorizationFilter` in the authenticated `SecurityFilterChain`, so it only
   runs for requests already proven JWT-authenticated; the kubelet
   liveness/readiness probes use a separate `permitAll` chain that omits it,
   and `/actuator/**` is skipped via `shouldNotFilter` (`SecurityConfig.kt`).
2. **Session variable.** `RlsAspect` (`@Before` any `@Transactional` method,
   `HIGHEST_PRECEDENCE + 1`) runs
   `SET LOCAL app.current_user_id = <appUser.id>`.
   - `SET LOCAL` scopes the value to the current DB transaction.
   - If no `AppUser` is found for the subject, the aspect **does nothing**
     (`RlsAspect.kt:25`) — see open questions.
3. **Read policies** (`V2__enable_rls.sql`; `balance_check` in
   `V11__add_balance_check.sql`). Each of `account`, `category`,
   `transaction`, `balance_check` has RLS `ENABLE`d and `FORCE`d, with a
   `USING` policy:
   `user_id = current_setting('app.current_user_id')::BIGINT`.
   `FORCE` means even the table owner is subject to it.
4. **Write default** (`V3__set_user_id_before_insert.sql`). A `BEFORE INSERT`
   trigger `set_user_id_from_session()` fills `user_id` from
   `app.current_user_id` when the inserted row leaves it null. So the domain
   objects never carry `user_id` and the app never sets it.

## Consequences for the model

- The domain classes ([[Account]], [[Balance Check]], [[Transaction]],
  [[Category]]) have **no
  `user_id` field** and no owner navigation. Ownership is a DB concern.
- "Not found" and "belongs to another user" are **indistinguishable** to the
  application. A cross-user `account(id)`, `category(id)` or
  `transaction(id)` query returns `null`, like an unknown ID (asserted in
  `*AccessControlTest`). A mutation on such an ID is `RESOURCE_NOT_FOUND`.
- **Query plans.** The policy adds `user_id = …` to every scan, and
  Postgres applies a user condition ahead of it only when that condition
  is leakproof. The balance sums ([[Balance Check#Balance]]) cover
  `user_id` in their indexes (V14) and keep their time bound a bare
  comparison, so both stay index-only.
- Anything bypassing a `@Transactional` boundary would run without
  `app.current_user_id` set and RLS would reject (or `current_setting` would
  error). All controller methods are `@Transactional`.

## Rationale

Threading `user_id` through every repository call is error-prone — one
missing `WHERE` leaks data — and it puts a tenancy concern into the domain.
With RLS the database refuses instead. Application-level filtering
(Hibernate `@Filter`, specifications) still relies on discipline;
schema- or DB-per-tenant is overkill for a personal ledger. The cost is a
hard dependency on Postgres and on every DB path going through a
`@Transactional` boundary.

**Queries answer `null`, mutations error** (author's decision,
2026-10-24). Looking up an ID that isn't there is a normal answer to a
question, so the single-row queries are nullable. A mutation can't do
what was asked, so it fails with `RESOURCE_NOT_FOUND`. Mutations that
create always return their result (`Transfer!` like `Expense!`).

## Test infrastructure

Tests run against a real Postgres (Testcontainers) as a **non-superuser**
role `expense_ledger` (`V0.1__create_app_user.sql`), because superusers
bypass RLS unless `FORCE`d — the non-superuser role makes the isolation real
in tests.

## Open questions

- **Silent no-op when AppUser missing** — recommendation (2026-09-02): make
  it **fail fast**. The policies call `current_setting('app.current_user_id')`
  *without* `missing_ok`, so if `RlsAspect` skips the `SET LOCAL` the next
  query on an RLS table throws a raw Postgres error (`unrecognized
  configuration parameter` / `invalid input syntax for type bigint: ""`),
  surfacing as a 500 — not a clean empty result. `CreateAppUserFilter` runs
  (and commits) before any `@Transactional` controller method, so the `?:
  return` branch is effectively dead. Replace with `?: throw
  IllegalStateException(...)` after confirming no `@Transactional` path runs
  pre-provisioning. Optionally also switch policies to `current_setting(...,
  true)` for empty-instead-of-error, but that hides misconfig — prefer
  fail-fast. [[Model vs Code]] I3.
  *Update 2026-09-06:* `CreateAppUserFilter` now runs after
  `AuthorizationFilter` (and probes are split into their own chain), so
  provisioning demonstrably precedes any `@Transactional` controller — the `?:
  return` branch is dead for real requests. The fail-fast change to
  `RlsAspect` itself is still pending.
- RLS policy on `transaction` is named `expense_isolation` — cosmetic, but
  misleading since it covers all transaction types.
