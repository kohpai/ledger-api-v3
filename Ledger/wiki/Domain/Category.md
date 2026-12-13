---
type: entity
status: draft
updated: 2026-12-13
tags: [domain, category]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Category.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/CategoryDeletion.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/CategoryRepository.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/AppUserController.kt
  - src/test/kotlin/org/forestware/expenseledger/graphql/DefaultCategoriesTest.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/CategoryController.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/CategoryTest.kt
  - src/test/kotlin/org/forestware/expenseledger/graphql/CategoryControllerTest.kt
  - conversation 2026-10-18 (deleteCategory reassigns)
  - conversation 2026-10-18 (patchCategory)
  - src/main/resources/db/migration/V6__add_category_type.sql
  - conversation 2026-10-23 (category type, ledger-app request)
  - src/main/resources/db/migration/V7__rename_none_category_to_other.sql
  - conversation 2026-10-24 (None renamed to Other)
  - src/main/resources/db/migration/V9__case_insensitive_names.sql
  - conversation 2026-10-24 (case-insensitive names)
  - src/main/kotlin/org/forestware/expenseledger/domain/Name.kt
  - src/main/resources/db/migration/V10__trim_names.sql
  - conversation 2026-10-24 (trimmed, non-blank names)
  - conversation 2026-12-04 (properties over setter methods)
---

# Category

## Definition

A user-defined label attached to a [[Transaction]] for later grouping and
reporting ("Food", "Transport", ...). Every [[Transaction]] has exactly one.

## Classification

Entity. Identity is the generated `id`. `name` is unique per user,
ignoring case (unique index on `(lower(name), user_id)`, V9).

## State

| Attribute | Type | Notes |
|---|---|---|
| `id` | `Long?` | DB identity |
| `name` | `String` | Trimmed and never blank, as for [[Account]]. Unique per [[App User]], ignoring case. Its setter throws `ProtectedCategoryException` for "Other" (C2) |
| `type` | `CategoryType` | `ANY`, `EXPENSE`, `INCOME` or `TRANSFER`: the transaction types it suits. Defaults to `ANY`. Its setter throws `ProtectedCategoryException` for "Other" (C3) |

## Default categories

`DefaultCategories` (an `object` in `Category.kt:20`) defines the starter set
seeded when a user calls `initializeUser`:

`Food`, `Transport`, `Groceries`, `Bills`, `Entertainment` (all `EXPENSE`),
`Salary` (`INCOME`), `Other` (`ANY`). Categories that existed before
`V6__add_category_type.sql` are all `ANY`.

- **`DefaultCategories.OTHER`** is the sentinel used as the default `category`
  for every [[Transaction]] constructed without one.
- `initializeUser` persists all seven rows for the user
  (`AppUserController.kt:26`).
- When a transaction is created with no `categoryId`,
  `CategoryRepository.findOther()` looks up the persisted `"Other"` row
  **by name**; if the user was never initialized, this throws
  `DefaultCategoryNotFoundException`
  (`INTERNAL_ERROR` / `CATEGORY_DEFAULTS_NOT_FOUND`) — see
  `UninitializedUserTest`.

> [!warning] Model vs code
> The domain default `DefaultCategories.OTHER` is a transient `Category` with a
> `null` id, but the runtime needs the *persisted* per-user "Other" row. The
> model and the persistence path meet only by string match on `"Other"`.
> Tracked in [[Model vs Code]].

## Behavior

| Operation | Effect |
|---|---|
| `requireDeletable()` | Throws `ProtectedCategoryException` for "Other" (matched by name). |

`name` and `type` are set directly; their setters hold C2 and C3 (see
[[Transaction#Rationale]] for properties over setter methods).

> [!warning] Model vs code
> `requireDeletable()`, `type` and rules C1–C3 are not in
> Transaction.drawio's Category box. [[Model vs Code]] N16.

### Patching

`patchCategory(id, name, type): Category!` renames and/or retypes the
category; an omitted argument leaves that field unchanged. Renaming or
retyping "Other" is a `BAD_REQUEST` with code `CATEGORY_PROTECTED`; a name
already in use is `NAME_TAKEN` (as on `createCategory`).
`createCategory(name, type = ANY)` treats an explicit `null` type as
`ANY`. Transactions reference the category by `id`, so they
follow the rename. No lock: no balance is involved.
`CategoryController.patchCategory`.

### Deletion

`deleteCategory(id): ID!` moves every [[Transaction]] in the category to
the user's "Other" category, then deletes it, in one DB transaction. The
transactions keep their `id`, amount, accounts, description and
`occurredAt`; no balance moves (C1). Deleting "Other" is a `BAD_REQUEST`
with code `CATEGORY_PROTECTED`. `CategoryController` loads the category
and hands it to the `CategoryDeletion` domain service's
`delete(Category)`, which locks the category's transactions in ID order
(`TransactionRepository.findLockedByCategoryOrderById`) and
sets each one's `category`. That moves no money, so no balance changes.

> [!warning] Model vs code
> The drawio draws `AccountDeletion` but no `CategoryDeletion`.
> [[Model vs Code]] N26.

## Invariants

- One [[Transaction]] → exactly one Category (defaulting to "Other").
- `name` trimmed, never blank, and unique per user ignoring case.
- Deleting a category never deletes a transaction or changes a balance,
  and "Other" can't be deleted (C1).
- "Other" can't be renamed (C2).
- "Other" is always `ANY` (C3).

## Rationale

- **Reassign only.** A category is a label and moves no money, so deleting
  one must not delete transactions (author's decision, 2026-10-18).
- **Always to "Other", signature unchanged.** "Other" is already the
  default for a transaction created without a category.
- **Named "Other"** (author's decision, 2026-10-24), not "Others": a
  catch-all category label, singular like the rest of the starter set.
  `V7__rename_none_category_to_other.sql` renamed each
  user's persisted row; a user's own "Other" meant the same, so its
  transactions moved to the sentinel and the row was dropped.
- **"Other" is protected in the domain**, not just hidden by the app:
  without it, creating an uncategorised transaction fails with
  `CATEGORY_DEFAULTS_NOT_FOUND`. Renaming it would do the same, since it
  is found by name. Delete and rename share one error code,
  `CATEGORY_PROTECTED`.

- **Type is a hint, not a rule** (author's decision, 2026-10-23). The
  app uses it to offer only the categories that suit the transaction being
  entered. The server never checks a transaction's type against its
  category's type, so retyping a category never invalidates existing
  transactions. Rejected: validating on create/patch, which would make
  every retype a migration of the category's transactions.
- **Names are unique ignoring case** (author's decision, 2026-10-24),
  as for [[Account]]. V9 merged categories that already clashed into one
  row — "Other" if it was in the group, else the oldest — moving their
  transactions, as V7 did; a category is a label, so merging loses
  nothing.
- **"Other" stays `ANY`**: transactions of every type land in it (no
  category given, or their category deleted).

## Open questions

- **Picking the target category** (possible future feature): an optional
  argument naming the category to move transactions to, defaulting to
  "Other". Not built (author's decision, 2026-10-18).

## Relationships

- [[App User]] `1 ──< owns >──* ` Category.
- [[Transaction]] `* ──> 1` Category.
