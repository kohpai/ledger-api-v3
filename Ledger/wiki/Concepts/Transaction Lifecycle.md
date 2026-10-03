---
type: concept
status: draft
updated: 2026-10-04
tags: [concept, transaction, lifecycle]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/TransactionController.kt
---

# Transaction Lifecycle

How a [[Transaction]] comes into being, touches [[Account]] balances, and
goes away. Since [[0008-transactions-apply-on-record]] there is no
committed/uncommitted state: a transaction that exists has moved money.

```
          construct                       reverse() + delete
  (nothing) ─────────>  RECORDED (row) ─────────────────────> (nothing)
                        occurredAt set
```

- **Construction records it.** Each subclass `init` validates currency
  invariants (C3–C8 in [[Invariants]]), then calls `execute()` (applies the
  movement). Invariant **L6**: there is no way to obtain an unapplied
  transaction. Hibernate's no-arg constructor skips `init`, so loading a row
  does not re-apply it.
- **`reverse()`** undoes `execute()` exactly — invariant **L3**. Only used
  right before the row is deleted.
- **`occurredAt`** is set on construction (`Instant.now()`) and never
  changes.

## Per-subclass effect

| | `execute()` (end of `init`) | `reverse()` |
|---|---|---|
| [[Expense]] | `from.withdraw(amount)` | `from.deposit(amount)` |
| [[Income]] | `to.deposit(amount)` | `to.withdraw(amount)` |
| [[Transfer]] | `from.withdraw(amount)`, `to.deposit(convertedAmount ?: amount)` | `to.withdraw(convertedAmount ?: amount)`, `from.deposit(amount)` |

Proven by `*Test.create_*` and
`*Test.reverse_recorded*_accountBalanceRestored`, including the
cross-currency case.

## How the GraphQL layer drives it

`withdraw` / `deposit` / `transfer` each: load accounts → construct →
`save`. All inside one `@Transactional` boundary, so a failed check rolls
back the DB write too.

`deleteTransaction(id)`:

```kotlin
tx.reverse()                       // restore balances
transactionRepository.delete(tx)   // remove the row
return id
```

No record of the reversal survives —
[[0003-rollback-deletes-the-transaction]].

`updateTransaction(id, …)` locks its accounts, then the row (W1), then
calls `tx.amend(...)` — declared on [[Transaction]], so the controller needs
no type dispatch: validate → `reverse()` → assign → `execute()`.
Balances shift by exactly the difference (L5); `id` and `occurredAt` stay.
See [[0007-editing-reverses-and-reapplies]].

## Notes

- Recording / `reverse` are **domain** operations, distinct from the
  `@Transactional` DB boundary that wraps them — the old names `commit` /
  `rollBack` clashed with it. See [[Ubiquitous Language]].
- `reverse()` is not guarded against being called twice on one object; the
  controller deletes immediately after.
- Anything that calls the constructor applies the movement — including
  Jackson deserializing an entity in tests. See
  [[0008-transactions-apply-on-record]].
