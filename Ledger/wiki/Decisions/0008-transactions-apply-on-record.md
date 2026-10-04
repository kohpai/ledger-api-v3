---
type: decision
decision: 8
outcome: proposed
status: draft
updated: 2026-10-05
tags: [decision, transaction, lifecycle]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/TransactionController.kt
  - src/main/resources/db/migration/V5__rename_committed_at_to_occurred_at.sql
  - conversation 2026-10-04
---

# 0008 — A transaction applies on record; no commit/rollback lifecycle

**Outcome:** proposed 2026-10-04 — implemented at the author's request.

> [!note] Superseded in part 2026-10-05
> "Record = apply" is replaced by an explicit, idempotent `commit()` —
> [[0009-explicit-commit-with-settable-fields]]. `occurredAt` and
> `deleteTransaction` still hold.

## Context

[[Transaction]] had a two-state lifecycle: UNCOMMITTED ⇄ COMMITTED, tracked
by a nullable `committedAt`, with `commit()` / `rollBack()` and guards L1/L2
(and L4 in the shelved edit work). In practice:

- every create mutation built a transaction and called `commit()` straight
  away, so an uncommitted transaction was never persisted;
- `rollBack` cleared `committedAt` and then deleted the row
  ([[0003-rollback-deletes-the-transaction]]), so the UNCOMMITTED state lived
  for a few lines in memory only;
- the guards protected states only unit tests could reach;
- `committedAt` doubled as the transaction's date for filtering, so a
  transaction was always dated at entry time;
- "commit" / "roll back" clashed with DB-transaction vocabulary.

Balances are stored on [[Account]], so the apply/reverse pair itself is
still needed.

## Decision

- **Record = apply.** Each subclass `init` validates, then ends with
  `execute()` (now `protected`). Constructing a transaction *is* recording
  it: an unapplied transaction cannot be obtained, and a loaded one has been
  applied by definition. Hibernate loads rows through the kotlin-jpa no-arg
  constructor, which does not run `init`, so loading never re-applies.
- **`reverse()`** (was `undo()`) is the one public balance operation left.
  It is used only immediately before deleting the row.
- **No lifecycle state.** `commit()`, `rollBack()`, `markCommitted()`,
  `markRolledBack()` and their `TransactionException` guards are gone.
- **`occurredAt: Instant`** (non-null, defaults to `Instant.now()`) replaces
  `committedAt`. Column renamed `committed_at` → `occurred_at`, `NOT NULL`
  (`V5`). It names *when the money moved*, not when it was entered, leaving
  room for back-dating (not exposed via the API yet).
- **API:** `rollBack(transactionId): Transaction!` →
  `deleteTransaction(id): ID!`, matching `deleteAccount` / `deleteCategory`.
  Field `committedAt: String` → `occurredAt: String!`; the `committedAt`
  sort key → `occurredAt`.

## Consequences

- **Breaking GraphQL change** for clients (mutation name, argument name,
  return type, field name, sort key).
- Invariants L1, L2, L4 removed; L3 restated as "`reverse()` exactly undoes
  construction"; new L6 "every transaction has applied its movement". See
  [[Invariants]].
- Model-vs-code M1 (`isCommitted`) is moot.
- [[0003-rollback-deletes-the-transaction]] still holds — the operation is
  now named delete, which is what it does.
- [[0007-editing-reverses-and-reapplies]] was redone on top of this
  (2026-10-04): `amend` = validate → `reverse()` → assign → `execute()`,
  with no "committed only" guard.
- Nothing stops `reverse()` being called twice on one in-memory object; the
  controller deletes immediately after, so it is not guarded.

## Alternatives considered

- **`X.record(...)` factory + private constructors** — tried first, to keep
  construction side-effect-free. Replaced by `init` for simplicity
  (author, 2026-10-04). Trade-off accepted: Jackson
  (`jackson-module-kotlin`) calls the primary constructor, so tests that
  deserialize GraphQL responses into entities (`entity<Expense>()` in
  `GraphQlRoutines`) mutate the deserialized accounts. No test reads those
  balances; read them from `getAccount` instead.
- **Keep the lifecycle** — only pays off with drafts / scheduled
  transactions or a soft-delete audit trail. Revisit then.
- **Derive balances from transactions** — removes `execute`/`reverse` and
  account locking entirely, at a read-performance cost. Out of scope.
