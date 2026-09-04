---
type: entity
status: draft
updated: 2026-09-02
tags: [domain, tenant, app-user]
sources:
  - src/main/kotlin/org/forestware/expenseledger/application/AppUser.kt
  - src/main/kotlin/org/forestware/expenseledger/application/CreateAppUserFilter.kt
  - src/main/kotlin/org/forestware/expenseledger/application/RlsAspect.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/AppUserController.kt
  - src/main/resources/db/migration/V2__enable_rls.sql
---

# App User

## Definition

The tenant. Everything in the ledger — every [[Account]], [[Category]],
[[Transaction]] — belongs to exactly one App User, and users never see each
other's data. See [[Tenant Isolation]].

## Classification

Entity. Lives in `application/`, not `domain/` — it is the boundary between
the authenticated identity and the domain, more infrastructure than model.

## State

| Attribute | Type | Notes |
|---|---|---|
| `id` | `Long?` | DB identity. Used as `app.current_user_id` in RLS. |
| `providerUserId` | `String` | The OIDC `sub` claim. Unique. |
| `isInitialized` | `Boolean` | False until `initializeUser` seeds the default [[Category]] set. |

## Lifecycle

1. **Auto-provision.** On any authenticated request, `CreateAppUserFilter`
   creates an `AppUser` row for the JWT `sub` if none exists. No explicit
   sign-up mutation.
2. **Initialize.** The `initializeUser` mutation seeds the seven default
   categories and flips `isInitialized` to true. Idempotent — returns `true`
   immediately if already initialized (`AppUserController.kt:22`).
3. Until initialized, transactions that need the default "None" category fail
   with `CATEGORY_DEFAULTS_NOT_FOUND` (see [[Category]]).

## Behavior in requests

- `RlsAspect` runs before every `@Transactional` method and issues
  `SET LOCAL app.current_user_id = <id>` so Postgres RLS policies scope all
  subsequent queries. If no `AppUser` is found for the subject, it silently
  does nothing (`RlsAspect.kt:25`).
- `getSubjectFromAuthUser()` throws `IllegalStateException` if the principal
  is not a JWT or has no `sub`.

## Invariants

- `providerUserId` is unique (`app_user.provider_user_id ... UNIQUE`).
- A user's `id` is the isolation key for [[Tenant Isolation]] — it must be set
  as `app.current_user_id` for any domain query to return rows.

## Relationships

- App User `1 ──< owns >──* ` [[Account]], [[Category]], [[Transaction]].

## Open questions

- Is App User the **aggregate root** over the whole ledger, or just a tenant
  tag? Code treats accounts and transactions as independent roots sharing a
  DB-enforced `user_id`. The model has no explicit ownership navigation.
- Deleting a user / GDPR erasure: no path exists.
- The silent no-op in `RlsAspect` when the user is missing — deliberate
  (first request races the filter?) or a latent bug? Worth confirming.
