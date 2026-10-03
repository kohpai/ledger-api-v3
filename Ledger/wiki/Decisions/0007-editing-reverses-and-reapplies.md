---
type: decision
decision: 7
outcome: proposed
status: draft
updated: 2026-10-04
tags: [decision, transaction, lifecycle, concurrency]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/TransactionController.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/Repositories.kt
  - conversation 2026-09-25 (ledger-app frontend request)
---

# 0007 — Editing a transaction reverses and re-applies it

**Outcome:** proposed 2026-09-25 — implemented on request of the ledger-app
frontend (parity with v2's `update_transaction`); awaiting the author's
confirmation.

> [!warning] Shelved 2026-10-04
> The implementation was shelved to land
> [[0008-transactions-apply-on-record]] first. Redo it on that model:
> `undo()` → `reverse()`, `committedAt` → `occurredAt`, `rollBack` →
> `deleteTransaction`, and drop L4 (there is no uncommitted state).

## Context

v2 lets a user edit a transaction's amount, category and description; it
reverses the old amount and applies the new one. v3 had no edit path — only
create and [[0003-rollback-deletes-the-transaction|roll back]]. v3 also had
no concurrency control: every balance change was an unlocked JPA
read-modify-write, so concurrent mutations on one [[Account]] could lose
updates.

## Decision

- **Domain:** each subclass gets `amend(...)`. It validates the new values
  first (A1/A2, currency C3–C8), then `reapply { … }` = `undo()` → assign →
  `execute()`. Balances shift by exactly the difference. Only a committed
  transaction can be amended (L4). `id`, `committedAt`, type and accounts
  never change.
- **Editable:** `amount`, `category`, `description`, and `convertedAmount`
  on a [[Transfer]] (same rules as creating one).
- **API:** `updateTransaction(id, amount, convertedAmount, categoryId,
  description): Transaction!`. Omitted argument = unchanged. Explicit
  `null` on `categoryId` = reset to the "None" [[Category]]; on
  `description` = clear. `null` on `amount` / `convertedAmount` = unchanged
  (neither can be cleared).
- **Concurrency:** pessimistic row locks (`SELECT … FOR UPDATE`).
  `updateTransaction` and `rollBack` lock the transaction row, then refresh
  its accounts with a lock in `id` order. `withdraw` / `deposit` /
  `transfer` lock their accounts, also in `id` order, so no cycle can form.
- **Errors:** domain exceptions now map to `BAD_REQUEST` codes —
  `CURRENCY_MISMATCH`, `NON_POSITIVE_AMOUNT`, `INVALID_TRANSACTION` (other
  `TransactionException`s, e.g. `TransferException`). Not found / not owned
  stays `NOT_FOUND` / `RESOURCE_NOT_FOUND` (RLS hides others' rows).

## Consequences

- New invariants L4, L5, W1 in [[Invariants]].
- No schema change: no `updatedAt`, no version column.
- Currency / transfer errors on the create mutations changed from a generic
  `INTERNAL_ERROR` to the `BAD_REQUEST` codes above.
- `TransactionConcurrencyTest` fails without the locks (lost update) and
  passes with them.

## Alternatives considered

- **Optimistic locking (`@Version`)** — needs a migration on `account` and
  `transaction` and client retry on conflict; locks are simpler for a
  single-user-per-tenant ledger with low contention.
- **Lock only in `updateTransaction`** — insufficient: an unlocked
  concurrent `withdraw` can still overwrite the corrected balance.
- **Delete + re-create** — changes `id` and `committedAt`; rejected.
