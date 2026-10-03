---
type: entity
status: draft
updated: 2026-10-04
tags: [domain, transaction, aggregate-root]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/TransactionException.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/TransactionTest.kt
  - src/main/resources/db/migration/V1__init.sql
---

# Transaction

## Definition

A single movement of money. Recording it applies it to [[Account]]
balances; deleting it reverses it first. Abstract — every real transaction is an
[[Expense]], an [[Income]], or a [[Transfer]].

## Classification

Abstract entity; aggregate root for a money movement. Identity is the
generated `id`.

Persisted with **single-table inheritance** — one `transaction` table, a
`type` discriminator column (`EXPENSE` / `INCOME` / `TRANSFER`). See
[[0001-single-table-inheritance-for-transactions]].

## State

| Attribute | Type | Notes |
|---|---|---|
| `id` | `Long?` | DB identity |
| `amount` | [[Money]] | The primary amount. For a cross-currency [[Transfer]] this is the *source* amount. |
| `category` | [[Category]] | Defaults to `DefaultCategories.NONE`. |
| `description` | `String?` | Free text, optional, no length limit. Column `description TEXT` (`V4`). |
| `dtype` | `String?` | Read-only mirror of the `type` discriminator. |
| `occurredAt` | `Instant` | When the money moved. Set on construction (`Instant.now()`), never changes. Column `occurred_at NOT NULL` (`V5`). |

`user_id` is on the table (trigger-set, RLS-enforced) but not the class. See
[[Tenant Isolation]].

> [!note] Differs from the original model (M1)
> The author's class diagram had `isCommitted: Boolean` and
> `committedAt: Instant`. Since [[0008-transactions-apply-on-record]] there
> is no committed state at all — only `occurredAt`. See [[Model vs Code]].

## Behavior

The lifecycle is the heart of this entity — full detail in
[[Transaction Lifecycle]].

| Operation | Effect |
|---|---|
| constructor | Validate, then `execute()` at the end of the subclass `init`. |
| `execute()` *(protected, abstract)* | Subclass applies the movement to balances. Not run when Hibernate loads a row. |
| `reverse()` *(abstract)* | Subclass undoes `execute()`. Called right before deletion. |
| `amend(amount, category, description, convertedAmount)` *(abstract)* | Validate, `reverse()`, set new values, `execute()`. `null` `convertedAmount` = keep; non-[[Transfer]] subclasses reject a non-null one. See [[0007-editing-reverses-and-reapplies]]. |

`TransactionException` is the base; `TransferException` extends it for
[[Transfer]]-specific construction errors and `NonPositiveAmountException`
for rule A1/A2.

## Invariants

- **Always applied.** Every transaction object has applied its movement —
  `execute()` at the end of every subclass `init` (L6).
- **Currency match on construction.** Every subclass checks in its `init`
  block that `amount.currency` equals the relevant [[Account]] currency.
- **Positive amounts.** `amount > 0` on create and amend (A1/A2).
- See [[Invariants]] for the consolidated list.

## Relationships

- [[App User]] `1 ──< owns >──* ` Transaction.
- Transaction `* ──> 1` [[Category]].
- Subclasses reference [[Account]] via `from` / `to`.

## Open questions

- **Deleted transactions do not survive** — `deleteTransaction` reverses
  then deletes the row.
  **Decided (2026-09-02): intentional** — [[0003-rollback-deletes-the-transaction]].
- **"Complex transactions"** from the old roadmap — multi-leg movements — have
  no model yet. New subclass? Composite aggregate? Undecided.
- **Non-positive `amount`** — **decided (2026-09-02):** reject `amount <= 0` in
  `Transaction.init`. Implementation pending —
  [[0006-transaction-amounts-must-be-positive]] (invariant A1).
- `occurred_at` keeps its DB default of `CURRENT_TIMESTAMP`, but the domain
  always sets it explicitly on construction. The default only matters if a row
  is inserted outside the domain path.
