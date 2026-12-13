---
type: entity
status: draft
updated: 2026-12-13
tags: [domain, transaction, aggregate-root]
sources:
  - src/main/resources/db/migration/V15__require_transaction_category.sql
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/TransactionException.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/TransactionTest.kt
  - src/main/resources/db/migration/V1__init.sql
  - commit 272ca47 / conversation 2026-10-19
  - conversation 2026-12-04 (properties over setter methods)
  - conversation 2026-12-04 (derived balances with balance checks)
---

# Transaction

## Definition

A single movement of money at a time (`occurredAt`). It writes no
balance: an [[Account]]'s balance is derived from its [[Balance Check]]s
and its transactions. Abstract — every real transaction is an
[[Expense]], an [[Income]], or a [[Transfer]].

## Classification

Abstract entity; aggregate root for a money movement. Identity is the
generated `id`.

Persisted with **single-table inheritance** — one `transaction` table, a
`type` discriminator column (`EXPENSE` / `INCOME` / `TRANSFER`).
Subclass-only columns (`from_account_id`, `to_account_id`,
`converted_amount`, `converted_currency`) are nullable and guarded by
per-type `chk_*` CHECK constraints.

**Why single-table:** the `transactions` query returns one mixed,
paginated list, filterable by `type`. The first schema had three tables
(`expense`, `income`, `transfer`, table-per-class) sharing one id
sequence; that query then needs a `UNION` across them, so the author
switched to one table. The cost is columns that are meaningless for some
rows, so integrity rests on the CHECKs. The balance queries
(`BalanceCheckRepository`) and `TransactionRepository.findByAccountId`
also rely on this layout: one rule over `from_account_id` /
`to_account_id` covers every type. Joined inheritance (joins on every
read) was not chosen. Dropping inheritance for a `kind` field would lose
the per-type `requireValid()` / `withoutAccount()` polymorphism.

## State

| Attribute | Type | Notes |
|---|---|---|
| `id` | `Long?` | DB identity |
| `amount` | [[Money]] | The primary amount. For a cross-currency [[Transfer]] this is the *source* amount. Settable. |
| `category` | [[Category]] | Defaults to `DefaultCategories.OTHER`. Settable. Column `category_id NOT NULL` (`V15`). |
| `description` | `String?` | Free text, optional, no length limit. Column `description TEXT` (`V4`). Settable. |
| `dtype` | `String?` | Read-only mirror of the `type` discriminator. |
| `occurredAt` | `Instant` | When the money moved. Constructor argument, defaults to `Instant.now()`; any instant, past or future. Settable (back-dating). Column `occurred_at NOT NULL` (`V5`). Decides which [[Balance Check]] a transaction falls before or after. |

`user_id` is on the table (trigger-set, RLS-enforced) but not the class. See
[[Tenant Isolation]].

> [!note] Differs from the original model (M1)
> The author's class diagram had `isCommitted: Boolean` and
> `committedAt: Instant`. There is no committed state now: a saved row
> counts in balances by being there. The date is `occurredAt`. See
> [[Model vs Code]].

## Behavior

The lifecycle is the heart of this entity — full detail in
[[Transaction Lifecycle]].

> [!warning] Model vs code
> The drawio draws Transaction ◆ Category as composition; a transaction
> only references its category, and outlives it in "Other".
> [[Model vs Code]] N27.

> [!warning] Model vs code
> `raw/domain-models.md` still commits, reverses and snapshots a
> transaction; the drawio no longer does, and the code never does, since
> balances are derived.
> [[Model vs Code]] N24.

| Operation | Effect |
|---|---|
| constructor | Validate. |
| setters | Check what one value can (positive amounts). |
| `withoutAccount(account)` *(abstract)* | What remains once `account` is deleted: itself, a replacement on the account it keeps, or `null`. The replacement moves the kept account's balance as this one did (L8). Used by [[Account#Deletion]]. |
| `requireValid()` *(abstract)* | Subclass cross-field rules (T2–T8, T10); run by `init` and at the end of every patch. |

`TransactionException` is the base; `TransferException` extends it for
[[Transfer]]-specific construction errors and `NonPositiveAmountException`
for rules T1/T7.

## Invariants

- **Currency match.** `amount.currency` equals the relevant [[Account]]
  currency, checked in `init` and `requireValid()`.
- **Positive amounts.** `amount > 0` on create and set (T1, T7).
- See [[Invariants]] for the consolidated list.

## Relationships

- [[App User]] `1 ──< owns >──* ` Transaction.
- Transaction `* ──> 1` [[Category]].
- Subclasses reference [[Account]] via `from` / `to`, both settable.

## Rationale

- **Properties, not setter methods** (author's decision, 2026-12-04),
  across the model. Changing one attribute is a property assignment,
  even when a rule guards it: the custom setter holds the rule
  (`amount` positive, an [[Account]] or [[Category]] name trimmed and
  non-blank, "Other" fixed). A named method is kept for a domain action
  that does more than assign one value, e.g. `withoutAccount()`.
  A Kotlin setter is already a method: a rejected `recategorize()` only
  assigned, and the rules of `rename()` / `retype()` fit in the setter.
  Constructors bypass setters, so a guarded property applies its rule in
  its initializer too.

## Open questions

- **"Complex transactions"** from the old roadmap — multi-leg movements — have
  no model yet. New subclass? Composite aggregate? Undecided.
- `occurred_at` keeps its DB default of `CURRENT_TIMESTAMP`, but the domain
  always sets it explicitly on construction. The default only matters if a row
  is inserted outside the domain path.
