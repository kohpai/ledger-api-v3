---
type: concept
status: draft
updated: 2026-10-05
tags: [concept, transaction, lifecycle]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/TransactionController.kt
---

# Transaction Lifecycle

How a [[Transaction]] comes into being, touches [[Account]] balances, and
goes away. See [[0009-explicit-commit-with-settable-fields]].

```
            construct           commit()            reverse() + delete
  (nothing) ────────> PENDING ──────────> COMMITTED ───────────────────> (nothing)
                         ^                  │   ^
                         │      set field   │   │ commit()
                         │                  v   │
                         └──── reverse() ── EDITED (snapshot held)
```

- **Construction moves no money.** Each subclass `init` validates
  (C3–C8 in [[Invariants]]). The client then calls `commit()`.
- **`commit()`** applies the movement. If the transaction was edited, it
  first reverses the snapshot's movement (L5). It does nothing when
  already committed (L7).
- **Setters** (`amount`, `category`, `description`,
  `Transfer.convertedAmount`) validate the value first. The first edit of
  a committed transaction clones it into `snapshot`, the version the
  balances still reflect. Balances move only on `commit()`.
- **`reverse()`** undoes whatever is in the balances: the current version
  if committed, otherwise the snapshot. It does nothing when nothing is
  applied (L7). It is used right before deleting.
- **Loading** a row runs `@PostLoad`, which marks it committed.
  `committed` and `snapshot` are `@Transient`.
- **`occurredAt`** is set on construction (`Instant.now()`) and never
  changes.

## Per-subclass effect

| | `commitImpl()` | `reverseImpl()` |
|---|---|---|
| [[Expense]] | `from.withdraw(amount)` | `from.deposit(amount)` |
| [[Income]] | `to.deposit(amount)` | `to.withdraw(amount)` |
| [[Transfer]] | `from.withdraw(amount)`, `to.deposit(convertedAmount ?: amount)` | `to.withdraw(convertedAmount ?: amount)`, `from.deposit(amount)` |

Both are `protected`. Only `commit()` / `reverse()` call them. Covered by
`*Test.commit_*` and `*Test.reverse_*`, including the cross-currency case.

## How the GraphQL layer drives it

`withdraw` / `deposit` / `transfer` each load accounts, construct,
`commit()` and `save`. All of this runs inside one `@Transactional`
boundary, so a failed check rolls back the DB write too.

`deleteTransaction(id)`:

```kotlin
tx.reverse()                       // restore balances
transactionRepository.delete(tx)   // remove the row
return id
```

No record of the reversal survives —
[[0003-rollback-deletes-the-transaction]].

`updateTransaction(id, …)` locks the accounts and then the row (W1). It
sets each given field and calls `tx.commit()`. `id` and `occurredAt` stay
the same. `convertedAmount` is set through a temporary `as? Transfer` cast
until the mutation is split per type. See
[[0007-editing-reverses-and-reapplies]].

## Notes

- `commit()` / `reverse()` are **domain** operations. They are separate
  from the `@Transactional` DB boundary around them.
