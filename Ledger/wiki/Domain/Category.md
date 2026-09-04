---
type: entity
status: draft
updated: 2026-09-02
tags: [domain, category]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Category.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/AppUserController.kt
  - src/test/kotlin/org/forestware/expenseledger/graphql/DefaultCategoriesTest.kt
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

## Invariants

- One [[Transaction]] → exactly one Category (defaulting to "None").
- `name` unique per user.
- Deleting a category: `deleteCategory` does a bare `deleteById`
  (`CategoryController.kt:39`); effect on transactions that reference it is
  untested. Open question.

## Relationships

- [[App User]] `1 ──< owns >──* ` Category.
- [[Transaction]] `* ──> 1` Category.
