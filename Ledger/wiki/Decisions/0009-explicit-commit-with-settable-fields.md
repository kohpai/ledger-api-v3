---
type: decision
decision: 9
outcome: accepted
status: draft
updated: 2026-10-05
tags: [decision, transaction, lifecycle]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/TransactionController.kt
  - commit 2600889, commit d5e73f6
  - conversation 2026-10-05
---

# 0009 — Explicit, idempotent commit with settable fields

**Outcome:** accepted 2026-10-05, designed by the author. Supersedes the
"record = apply" part of [[0008-transactions-apply-on-record]] and the
`amend()` API of [[0007-editing-reverses-and-reapplies]].

## Context

Under 0008 construction applied the movement and edits went through one
`amend(amount, category, description, convertedAmount)` call. Each
subclass re-validated every argument, non-transfers rejected a
`convertedAmount` at runtime, and the next step (one update mutation per
type) wants plain per-field edits.

## Decision

- **Fields are settable.** `amount`, `category`, `description` and
  `Transfer.convertedAmount` have public setters. Each validates its own
  value (A1/A2, C3–C8) before changing anything. This works because the
  accounts are fixed, so no rule spans two settable fields. Settable
  accounts will come later.
- **`commit()` applies; `reverse()` undoes.** Constructing a transaction
  moves no money. Clients call `commit()` after creating or editing.
  Both operations are idempotent (L7).
- **Snapshot.** The first edit of a committed transaction clones it into
  a transient `snapshot`. `commit()` reverses the snapshot's movement,
  then applies the current one, so balances shift by the difference (L5).
  `reverse()` on an edited transaction undoes the snapshot, i.e. what is
  actually in the balances.
- **`committed` is not persisted.** Both `committed` and `snapshot` are
  `@Transient`. A `@PostLoad` hook marks loaded transactions committed:
  a stored row has always moved its money.
- **API.** The create mutations construct, `commit()` and save. Delete
  calls `reverse()`. `updateTransaction` sets the given fields and calls
  `commit()`. Until it is split per type, it casts to [[Transfer]] for
  `convertedAmount` and throws `TransactionException` otherwise.

## Consequences

- L6 ("no unapplied transaction exists") is retired. An unapplied
  transaction exists in memory between construction and `commit()`.
- Construction is free of side effects again, so Jackson deserializing an
  entity in tests no longer moves balances (the 0008 trade-off is gone).
- The `as? Transfer` in the controller breaks the no-`is`-checks rule.
  It is temporary and goes away when the mutation is split.

## Alternatives considered

- **Keep `amend()`.** Works, but every caller passes every field, and its
  `convertedAmount` parameter is meaningless for two of the three types.
- **Persist `committed`.** Rejected because loading a row already proves
  it was committed.
- **Validate in `commit()` instead of setters.** Only needed once rules
  span several settable fields, i.e. when accounts become settable.
