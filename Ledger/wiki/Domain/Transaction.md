---
type: entity
status: draft
updated: 2026-09-02
tags: [domain, transaction, aggregate-root]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/TransactionException.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/TransactionTest.kt
  - src/main/resources/db/migration/V1__init.sql
---

# Transaction

## Definition

A single movement of money, recorded so it can be applied to [[Account]]
balances and later reversed. Abstract — every real transaction is an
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
| `dtype` | `String?` | Read-only mirror of the `type` discriminator. |
| `committedAt` | `Instant?` | `null` until `commit()`; set back to `null` by `rollBack()`. Backed by private `_committedAt`. |

`user_id` is on the table (trigger-set, RLS-enforced) but not the class. See
[[Tenant Isolation]].

> [!note] Differs from the original model (M1)
> The author's class diagram had **two** fields — `isCommitted: Boolean` and
> `committedAt: Instant`. The code collapses them into the single nullable
> `_committedAt` (`null` ⇔ not committed). Same information. A derived
> `val isCommitted get() = committedAt != null` would restore the readable
> name cheaply if wanted. See [[Model vs Code]].

## Behavior

The lifecycle is the heart of this entity — full detail in
[[Transaction Lifecycle]].

| Operation | Effect |
|---|---|
| `execute()` *(abstract)* | Subclass applies the movement to balances. |
| `undo()` *(abstract)* | Subclass reverses `execute()`. |
| `commit()` | `execute()` then stamp `committedAt = Instant.now()`. Throws `TransactionException` if already committed. |
| `rollBack()` | `undo()` then clear `committedAt`. Throws `TransactionException` if not yet committed. |

`TransactionException` is the base; `TransferException` extends it for
[[Transfer]]-specific construction errors.

## Invariants

- **Commit-once.** A transaction with a non-null `committedAt` cannot be
  committed again (`Transaction.kt:67`).
- **No rollback before commit.** `rollBack()` on an uncommitted transaction
  throws (`Transaction.kt:74`).
- **Currency match on construction.** Every subclass checks in its `init`
  block that `amount.currency` equals the relevant [[Account]] currency.
- See [[Invariants]] for the consolidated list.

## Relationships

- [[App User]] `1 ──< owns >──* ` Transaction.
- Transaction `* ──> 1` [[Category]].
- Subclasses reference [[Account]] via `from` / `to`.

## Open questions

- **Rolled-back transactions do not survive** — the GraphQL `rollBack`
  resolver `save`s then `delete`s the row (`TransactionController.kt:43`).
  **Decided (2026-09-02): intentional** — [[0003-rollback-deletes-the-transaction]].
- **"Complex transactions"** from the old roadmap — multi-leg movements — have
  no model yet. New subclass? Composite aggregate? Undecided.
- **Non-positive `amount`** — **decided (2026-09-02):** reject `amount <= 0` in
  `Transaction.init`. Implementation pending —
  [[0006-transaction-amounts-must-be-positive]] (invariant A1).
- `committed_at` has a DB default of `CURRENT_TIMESTAMP`, but the domain
  always sets it explicitly on `commit()`. The default only matters if a row
  is inserted outside the domain path.
