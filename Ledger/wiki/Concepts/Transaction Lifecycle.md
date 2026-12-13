---
type: concept
status: draft
updated: 2026-12-13
tags: [concept, transaction, lifecycle]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/TransactionController.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/TransactionRepositories.kt
  - conversation 2026-12-04 (derived balances with balance checks)
---

# Transaction Lifecycle

How a [[Transaction]] is recorded, patched and deleted, and how that shows
in [[Account]] balances.

A transaction writes nothing to its accounts. An account's balance is
derived on read from its latest [[Balance Check]] and the transactions
after it, so saving, patching or deleting a row is all it takes for every
balance to follow. There is no commit / reverse step and no in-memory
state beyond the fields.

- **Construction** validates (T1–T8 and T10 in [[Invariants]]) and moves nothing.
- **Setters** check what one value can: `amount` and `convertedAmount`
  must be positive.
- **`requireValid()`** checks the rules that span fields (T2–T8, T10). It runs
  at construction and at the end of every patch.
- **`occurredAt`** is a constructor argument (default `Instant.now()`)
  and settable. Dating a transaction before its account's latest check
  leaves `Account.balance` alone and changes that check's adjustment
  ([[Balance Check#Balance]]).

## How the GraphQL layer drives it

`withdraw` / `deposit` / `transfer` each find the accounts, construct and
`save`. Each takes an optional `occurredAt` (ISO-8601 with offset, e.g.
`2026-01-02T10:04:05+07:00`); omitted means now. All of this runs inside
one `@Transactional` boundary, so a failed check rolls back the DB write
too.

`deleteTransaction(id)` deletes the row (`TransactionController.kt:58`).
No record of it survives (see Rationale).

`patchExpense` / `patchIncome` / `patchTransfer(id, …)` find the row, set
the given fields and call `tx.requireValid()` (`TransactionController.kt:117`).
`id` stays the same. Each takes the account IDs its type has:
`fromAccountId` ([[Expense]], [[Transfer]]), `toAccountId` ([[Income]],
[[Transfer]]). Only `patchTransfer` takes `convertedAmount`. Each returns
its own type.

The row is loaded through a per-type repository
(`TransactionTypeRepository<T>`, `TransactionRepositories.kt:13`), so an ID
of another type is `RESOURCE_NOT_FOUND`.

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

**No locking.** Concurrent mutations never lose an update: each writes
only its own row, and balances are summed on read
(`TransactionConcurrencyTest`). Two patches of the same row race as any
two writes do; the later one wins.

## Rationale

- **Derived balances, so no commit / reverse** (author's decision,
  2026-12-04). See [[Balance Check#Rationale]]. Before, a transaction
  applied its movement to stored balances on `commit()` and undid it with
  `reverse()`, keeping a snapshot of the committed version across edits,
  and every mutation locked its accounts in id order.
- **Delete leaves no trace.** This is a personal ledger. An audit trail is
  not worth its cost yet, and a mistaken entry should just disappear.
  Revisit if users need deletion history or accounting rules appear. The
  options then are a soft delete (`deletedAt`, excluded from balances) or
  a linked reversing entry.
- **Settable fields, not one `amend(...)` call.** An `amend` call made
  every caller pass every field and took a `convertedAmount` that two of
  the three types cannot use.
- **Cross-field rules run in `requireValid()`, not in setters.** Accounts
  are settable, so currency rules span two settable fields: moving an
  expense to a EUR account and setting a EUR amount fails in either setter
  order if each setter checks. A failed `requireValid()` throws, and the
  controller's `@Transactional` rolls back the edited row.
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
