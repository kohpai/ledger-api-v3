---
type: entity
status: draft
updated: 2026-10-24
tags: [domain, tenant, app-user]
sources:
  - src/main/kotlin/org/forestware/expenseledger/application/AppUser.kt
  - src/main/kotlin/org/forestware/expenseledger/application/CreateAppUserFilter.kt
  - src/main/kotlin/org/forestware/expenseledger/config/SecurityConfig.kt
  - src/main/kotlin/org/forestware/expenseledger/application/RlsAspect.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/AppUserController.kt
  - src/main/resources/db/migration/V2__enable_rls.sql
  - src/test/kotlin/org/forestware/expenseledger/graphql/DefaultAccountsTest.kt
---

# App User

## Definition

The tenant. Everything in the ledger — every [[Account]], [[Category]],
[[Transaction]] — belongs to exactly one App User, and users never see each
other's data. See [[Tenant Isolation]].

## Classification

Entity and its own aggregate root. It does not contain the ledger:
[[Account]], [[Category]] and [[Transaction]] are separate roots that carry
its `user_id`. Lives in `application/`, not `domain/` — it is the boundary between
the authenticated identity and the domain, more infrastructure than model.

## State

| Attribute | Type | Notes |
|---|---|---|
| `id` | `Long?` | DB identity. Used as `app.current_user_id` in RLS. |
| `providerUserId` | `String` | The OIDC `sub` claim. Unique. |
| `isInitialized` | `Boolean` | False until `initializeUser` seeds the default [[Category]] and [[Account]] sets. |

## Lifecycle

1. **Auto-provision.** `CreateAppUserFilter` creates an `AppUser` row for the
   JWT `sub` if none exists — no explicit sign-up mutation. It is registered
   *after* `AuthorizationFilter` in the authenticated `SecurityFilterChain`, so
   it runs only once a request is known to be JWT-authenticated. `/actuator/**`
   is skipped (`shouldNotFilter`), and the kubelet liveness/readiness probes
   hit a separate `permitAll` chain that omits the filter entirely
   (`SecurityConfig.kt`).
2. **Initialize.** `initializeUser(currency: Currency! = THB)` seeds the
   seven default categories and the default `Cash` and `Bank` accounts in
   `currency` ([[Account#Default accounts]]), and flips `isInitialized` to
   true. Idempotent — returns `true` immediately if already initialized,
   ignoring `currency` (`AppUserController.kt`).
3. Until initialized, transactions that need the default "Other" category fail
   with `CATEGORY_DEFAULTS_NOT_FOUND` (see [[Category]]).

## Behavior in requests

- `RlsAspect` runs before every `@Transactional` method and issues
  `SET LOCAL app.current_user_id = <id>` so Postgres RLS policies scope all
  subsequent queries. If no `AppUser` is found for the subject, it silently
  does nothing (`RlsAspect.kt:25`).
- `getSubjectFromAuthUser()` throws `IllegalStateException` if the principal
  is not a JWT or has no `sub`. Called from `CreateAppUserFilter` this is an
  unreachable guard for real traffic — the post-`AuthorizationFilter`
  placement guarantees a JWT, and a throw there would be a genuine server
  invariant violation (surfaces as 500, since the filter sits after
  `ExceptionTranslationFilter`). `RlsAspect` still calls it on the
  `@Transactional` boundary, where the same guarantee holds.

## Invariants

- `providerUserId` is unique (`app_user.provider_user_id ... UNIQUE`).
- **A1** — a user sees and changes only their own data ([[Invariants]]).
- A user's `id` is the isolation key for [[Tenant Isolation]] — it must be set
  as `app.current_user_id` for any domain query to return rows.

## Relationships

- App User `1 ──< owns >──* ` [[Account]], [[Category]], [[Transaction]].
  Ownership is composition: deleting a user deletes all their data
  (decided 2026-10-12, not implemented — [[Model vs Code]] G5).

## Open questions

- Deleting a user: decided to delete all their data; no path exists yet.
  Mechanism (DB `ON DELETE CASCADE` vs an explicit erasure operation) is
  open.
- The silent no-op in `RlsAspect` when the user is missing — deliberate
  (first request races the filter?) or a latent bug? Worth confirming. As of
  2026-09-06 the filter provably runs before any `@Transactional` controller
  (post-`AuthorizationFilter`, pre-`DispatcherServlet`), so the
  race / dead-branch reading is firmer — see [[Tenant Isolation]] I3.
