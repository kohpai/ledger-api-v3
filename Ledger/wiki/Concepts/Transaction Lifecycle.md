---
type: concept
status: draft
updated: 2026-10-24
tags: [concept, transaction, lifecycle]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/TransactionController.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/TransactionRepositories.kt
---

# Transaction Lifecycle

How a [[Transaction]] comes into being, touches [[Account]] balances, and
goes away.

```mermaid
stateDiagram-v2
    [*] --> Pending : create
    [*] --> Committed : load
    Pending --> Pending : set …
    Pending --> Committed : commit()
    Committed --> Edited : set field (snapshot taken)
    Committed --> Committed : recategorize() / set description, occurredAt
    Edited --> Edited : set …
    Edited --> Committed : commit()
    Edited --> Pending : reverse()
    Committed --> Pending : reverse()
    Pending --> [*] : delete
```

`Pending` and `Edited` exist only in memory: every stored transaction is
committed.

- **Construction moves no money.** Each subclass `init` validates
  (T2–T5 in [[Invariants]]). The client then calls `commit()`.
- **`commit()`** first runs `requireValid()`, the rules that span fields
  (T2–T5). Then, if the transaction was edited, it reverses the
  snapshot's movement and applies the new one (L5). It does nothing when
  already committed (L7).
- **Setters** of the money fields (`amount`, the accounts `from` / `to`, `Transfer.convertedAmount`) check only what one
  value can: `amount` and `convertedAmount` must be positive. The first
  edit of a committed transaction clones it into `snapshot`, the version
  the balances still reflect. The clone keeps the old account references,
  so committing after an account change reverses the old account and
  applies to the new one. Balances move only on `commit()`.
- **`recategorize(category)`** and the `description` / `occurredAt`
  setters are not edits: they move no money, so they take no snapshot
  and leave a committed transaction committed. Covered by
  `*Test.recategorize_committed*`.
- **`reverse()`** undoes whatever is in the balances: the current version
  if committed, otherwise the snapshot. It does nothing when nothing is
  applied (L7). It is used right before deleting.
- **Loading** a row runs `@PostLoad`, which marks it committed.
  `committed` and `snapshot` are `@Transient`.
- **`occurredAt`** is a constructor argument (default `Instant.now()`)
  and settable. It has no balance effect, so setting it is not an edit
  and `commit()` after it does nothing.
  Covered by `*Test.create_backdated*` and `*Test.commit_backdated*`.

> [!warning] Model vs code
> The model's `commit()` pseudo-code has no `requireValid()` step; the code
> validates cross-field rules there before moving balances. Tracked in
> [[Model vs Code]] (N14).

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
`commit()` and `save`. Each takes an optional `occurredAt` (ISO-8601 with
offset, e.g. `2026-01-02T10:04:05+07:00`); omitted means now. All of this runs inside one `@Transactional`
boundary, so a failed check rolls back the DB write too.

`deleteTransaction(id)`:

```kotlin
tx.reverse()                       // restore balances
transactionRepository.delete(tx)   // remove the row
return id
```

No record of the reversal survives (see Rationale).

`patchExpense` / `patchIncome` / `patchTransfer(id, …)` lock the row, then
its current accounts and any requested ones (W1). Each sets the given
fields and calls `tx.commit()`. `id` stays the same. Each takes the
account IDs its type has: `fromAccountId` ([[Expense]], [[Transfer]]),
`toAccountId` ([[Income]], [[Transfer]]). Only `patchTransfer` takes
`convertedAmount`. Each returns its own type
(`TransactionController.kt:58`).

The row is loaded through a per-type repository
(`TransactionTypeRepository<T>`, `TransactionRepositories.kt:15`), so an ID of
another type is `RESOURCE_NOT_FOUND`.

Arguments: omitted = unchanged. Explicit `null` on `categoryId` resets to
the "Other" [[Category]]; on `description` it clears it. `null` on `amount` /
`convertedAmount` / `occurredAt` / an account ID means unchanged — none can
be cleared. Moving to an account of another currency needs a matching
`amount` (or `convertedAmount` for a transfer's `to`) in the same patch.

Domain exceptions map to `BAD_REQUEST` codes: `CURRENCY_MISMATCH`,
`NON_POSITIVE_AMOUNT`, `SUB_MINOR_UNIT_AMOUNT`, `INVALID_TRANSACTION` (other
`TransactionException`s). A malformed `occurredAt` (or filter date) is
`BAD_REQUEST` / `INVALID_DATE_TIME`, raised while parsing, before any
change. Not found / not owned is `RESOURCE_NOT_FOUND` (RLS hides other
users' rows).

## Notes

- `commit()` / `reverse()` are **domain** operations. They are separate
  from the `@Transactional` DB boundary around them.

## Rationale

- **Delete leaves no trace.** This is a personal ledger. An audit trail is
  not worth its cost yet, and a mistaken entry should just disappear once
  reversed. Revisit if users need reversal history or accounting rules
  appear. The options then are a soft delete (`deletedAt`, excluded from
  balances) or a linked reversing entry.
- **Settable fields, not one `amend(...)` call.** An `amend` call made
  every caller pass every field and took a `convertedAmount` that two of
  the three types cannot use.
- **Cross-field rules run on `commit()`, not in setters.** Accounts are
  settable, so currency rules span two settable fields: moving an expense
  to a EUR account and setting a EUR amount fails in either setter order
  if each setter checks. A failed `commit()` throws before any balance
  moves; the controller's `@Transactional` rolls back the edited row.
- **Explicit `commit()`.** Construction has no side effects, so building or
  deserializing an entity (e.g. Jackson in tests) never moves balances.
- **`committed` is not persisted.** A stored row has always moved its money,
  so `@PostLoad` can set it.
- **One patch mutation per type.** Each type has its own fields
  (`convertedAmount` exists only on [[Transfer]]), so the schema rejects
  a field that doesn't apply, and the controller needs no type checks.
  They are named `patch*`, not `update*`, because omitted fields stay
  unchanged: a partial update, not a replacement.
- **Edit in place, not delete + re-create.** Re-creating would change `id`,
  and as two client calls it isn't atomic: a failed create after the
  delete loses the transaction. This covers account changes too.
- **`occurredAt`** names when the money moved, not when it was entered,
  so it can be back-dated on create and on patch. No bound: a future
  instant is accepted too (author's decision, 2026-10-18).
- **Why `reverse()` at all:** balances are stored on [[Account]], not
  derived from transactions. Deriving them would drop `commit` / `reverse`
  and account locking, at a read-performance cost.
