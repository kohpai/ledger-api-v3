---
type: entity
status: draft
updated: 2026-10-05
tags: [domain, transaction, aggregate-root]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/TransactionException.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/TransactionTest.kt
  - src/main/resources/db/migration/V1__init.sql
---

# Transaction

## Definition

A single movement of money. Committing it applies it to [[Account]]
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
| `amount` | [[Money]] | The primary amount. For a cross-currency [[Transfer]] this is the *source* amount. Settable. |
| `category` | [[Category]] | Defaults to `DefaultCategories.NONE`. Settable. |
| `description` | `String?` | Free text, optional, no length limit. Column `description TEXT` (`V4`). Settable. |
| `committed` | `Boolean` | `@Transient`. Balances reflect the current values. `@PostLoad` sets it. |
| `snapshot` | `Transaction?` | `@Transient`. The committed version, from the first edit until `commit()`. |
| `dtype` | `String?` | Read-only mirror of the `type` discriminator. |
| `occurredAt` | `Instant` | When the money moved. Set on construction (`Instant.now()`), never changes. Column `occurred_at NOT NULL` (`V5`). |

`user_id` is on the table (trigger-set, RLS-enforced) but not the class. See
[[Tenant Isolation]].

> [!note] Differs from the original model (M1)
> The author's class diagram had `isCommitted: Boolean` and
> `committedAt: Instant`. Since [[0009-explicit-commit-with-settable-fields]]
> there is an in-memory `committed` flag again, but it is not persisted.
> The date is `occurredAt`. See [[Model vs Code]].

## Behavior

The lifecycle is the heart of this entity — full detail in
[[Transaction Lifecycle]].

| Operation | Effect |
|---|---|
| constructor | Validate. Moves no money. |
| setters | Validate the value; the first edit of a committed transaction snapshots it. |
| `commit()` | Reverse the snapshot (if any), apply the movement. Idempotent. |
| `reverse()` | Undo what the balances reflect. Idempotent. Called right before deletion. |
| `commitImpl()` / `reverseImpl()` *(protected, abstract)* | Subclass applies / undoes its movement. |
| `requireValidAmount(amount)` *(protected, abstract)* | Subclass currency check (C3–C6); used by `init` and the `amount` setter. |

`TransactionException` is the base; `TransferException` extends it for
[[Transfer]]-specific construction errors and `NonPositiveAmountException`
for rule A1/A2.

## Invariants

- **Commit once.** `commit()` / `reverse()` are idempotent (L7); a loaded
  transaction is committed.
- **Currency match.** `amount.currency` equals the relevant [[Account]]
  currency, checked in `init` and the `amount` setter.
- **Positive amounts.** `amount > 0` on create and set (A1/A2).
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
