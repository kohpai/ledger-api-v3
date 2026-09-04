---
type: concept
status: draft
updated: 2026-09-02
tags: [concept, transaction, lifecycle]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/TransactionController.kt
---

# Transaction Lifecycle

How a [[Transaction]] moves through its states and touches [[Account]]
balances.

## States

```
        construct                 commit()                rollBack()
  (nothing)  ────────>  UNCOMMITTED  ────────>  COMMITTED  ────────>  UNCOMMITTED
                        committedAt          committedAt =          committedAt
                          = null              Instant.now()          = null
```

- **Construction** validates currency invariants (C3–C8 in [[Invariants]]) but
  does **not** touch balances.
- **`commit()`** = `execute()` (subclass applies the movement) then
  `markCommitted()` (stamp `committedAt`). Throws `TransactionException` if
  `committedAt` is already set — invariant **L1**.
- **`rollBack()`** = `undo()` (subclass reverses the movement) then
  `markRolledBack()` (clear `committedAt`). Throws `TransactionException` if
  `committedAt` is null — invariant **L2**.

## Per-subclass effect

| | `execute()` | `undo()` |
|---|---|---|
| [[Expense]] | `from.withdraw(amount)` | `from.deposit(amount)` |
| [[Income]] | `to.deposit(amount)` | `to.withdraw(amount)` |
| [[Transfer]] | `from.withdraw(amount)`, `to.deposit(convertedAmount ?: amount)` | `to.withdraw(convertedAmount ?: amount)`, `from.deposit(amount)` |

`undo()` is the exact inverse, so **L3** holds: roll back returns every
balance to its pre-commit value (proven by `*Test.rollBack_committed*_
accountBalanceRestored`, including the cross-currency case).

## How the GraphQL layer drives it

`withdraw` / `deposit` / `transfer` each: load accounts → build the
transaction (currency checks fire here) → `commit()` → `save`. All inside one
`@Transactional` boundary, so a failed check rolls back the DB write too.

`rollBack(transactionId)`:

```kotlin
tx.rollBack()                       // reverse balances, clear committedAt
val saved = repo.save(tx)           // flush the balance changes
repo.delete(saved)                  // then remove the transaction row
return saved                        // returned object has committedAt == null
```

> [!note] Persisted model stops short of the state machine — by design
> The entity's state machine says a rolled-back transaction is simply
> UNCOMMITTED again. The GraphQL layer instead **deletes the row**, so there
> is no persisted record that a reversal happened. This is intentional (a
> personal ledger that does not need an audit trail yet) — see
> [[0003-rollback-deletes-the-transaction]]. The in-memory `rollBack()` still
> transitions to UNCOMMITTED; the deletion happens after, in the controller.

## Notes

- `commit()` / `rollBack()` are **domain** operations on the entity, distinct
  from the `@Transactional` DB boundary that wraps them. See the name-clash
  note in [[Ubiquitous Language]].
- Nothing enforces that `execute()` was actually called before `save()` — it
  is the controller's responsibility to `commit()`. A transaction persisted
  without commit would have `committedAt == null` and un-applied balances.
