---
type: entity
status: draft
updated: 2026-10-18
tags: [domain, category]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Category.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/AppUserController.kt
  - src/test/kotlin/org/forestware/expenseledger/graphql/DefaultCategoriesTest.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/CategoryController.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/CategoryTest.kt
  - src/test/kotlin/org/forestware/expenseledger/graphql/CategoryControllerTest.kt
  - conversation 2026-10-18 (deleteCategory reassigns)
---

# Category

## Definition

A user-defined label attached to a [[Transaction]] for later grouping and
reporting ("Food", "Transport", ...). Every [[Transaction]] has exactly one.

## Classification

Entity. Identity is the generated `id`. `name` is unique per user
(`UNIQUE (name, user_id)` in `V1__init.sql`).

## State

| Attribute | Type | Notes |
|---|---|---|
| `id` | `Long?` | DB identity |
| `name` | `String` | Unique per [[App User]] |

## Default categories

`DefaultCategories` (an `object` in `Category.kt:20`) defines the starter set
seeded when a user calls `initializeUser`:

`Food`, `Transport`, `Groceries`, `Bills`, `Entertainment`, `Salary`, `None`.

- **`DefaultCategories.NONE`** is the sentinel used as the default `category`
  for every [[Transaction]] constructed without one.
- `initializeUser` persists all seven rows for the user
  (`AppUserController.kt:26`).
- When a transaction is created with no `categoryId`, the GraphQL layer looks
  up the persisted `"None"` row **by name**; if the user was never
  initialized, this throws `DefaultCategoryNotFoundException`
  (`INTERNAL_ERROR` / `CATEGORY_DEFAULTS_NOT_FOUND`) — see
  `UninitializedUserTest`.

> [!warning] Model vs code
> The domain default `DefaultCategories.NONE` is a transient `Category` with a
> `null` id, but the runtime needs the *persisted* per-user "None" row. The
> model and the persistence path meet only by string match on `"None"`.
> Tracked in [[Model vs Code]].

## Behavior

| Operation | Effect |
|---|---|
| `requireDeletable()` | Throws `UndeletableCategoryException` for "None" (matched by name). |

> [!warning] Model vs code
> `requireDeletable()` and rule C1 are not in Transaction.drawio's
> Category box. [[Model vs Code]] N16.

### Deletion

`deleteCategory(id): ID!` moves every [[Transaction]] in the category to
the user's "None" category, then deletes it, in one DB transaction. The
transactions keep their `id`, amount, accounts, description and
`occurredAt`; no balance moves (C1). Deleting "None" is a `BAD_REQUEST`
with code `CATEGORY_UNDELETABLE`. The move is one JPQL bulk update
(`TransactionRepository.recategorize`), so it needs no account locks.

## Invariants

- One [[Transaction]] → exactly one Category (defaulting to "None").
- `name` unique per user.
- Deleting a category never deletes a transaction or changes a balance,
  and "None" can't be deleted (C1).

## Rationale

- **Reassign only.** A category is a label and moves no money, so deleting
  one must not delete transactions (author's decision, 2026-10-18).
- **Always to "None", signature unchanged.** "None" is already the
  default for a transaction created without a category.
- **"None" is protected in the domain**, not just hidden by the app:
  without it, creating an uncategorised transaction fails with
  `CATEGORY_DEFAULTS_NOT_FOUND`.

## Open questions

- **Picking the target category** (possible future feature): an optional
  argument naming the category to move transactions to, defaulting to
  "None". Not built (author's decision, 2026-10-18).

## Relationships

- [[App User]] `1 ──< owns >──* ` Category.
- [[Transaction]] `* ──> 1` Category.
