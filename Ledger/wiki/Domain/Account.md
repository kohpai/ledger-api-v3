---
type: entity
status: draft
updated: 2026-10-05
tags: [domain, account, aggregate-root]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/Account.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/AccountTest.kt
  - src/main/resources/db/migration/V1__init.sql
---

# Account

## Definition

A named pot of money belonging to one [[App User]], denominated in a single
[[Currency]]. Money enters an account through [[Income]] or the receiving side
of a [[Transfer]], and leaves through [[Expense]] or the sending side of a
[[Transfer]].

## Classification

Entity, and the aggregate root for balance changes. Its identity is the
generated `id`. Two accounts are equal when `id`, `name`, and balance all
match (`Account.equals`, `Account.kt:61`).

> [!warning] Model vs code — open (low priority)
> `equals` is overridden (on `id` + `name` + `_balance`) but `hashCode` is
> not, so the `equals`/`hashCode` contract is broken. For a JPA entity the
> fix is *not* `Objects.hash(id, ...)` — `id` is null before persist and
> changes on save. Entity pattern: `hashCode` from a stable natural key
> (`name` is immutable and unique per user). Low real risk today — no
> `Set<Account>` mappings exist. [[Model vs Code]] D2b.

## State

| Attribute | Type | Notes |
|---|---|---|
| `id` | `Long?` | DB identity, null until persisted |
| `name` | `String` | Unique per user — `UNIQUE (name, user_id)` in `V1__init.sql` |
| `balance` | [[Money]] | Exposed read-only; backed by private `_balance` |

The `balance` column is `NUMERIC(19, 4)`; the currency is stored as text
alongside it (embedded [[Money]]).

`user_id` exists in the table but not on the Kotlin class — it is set by a DB
trigger and enforced by RLS. See [[Tenant Isolation]].

## Behavior

| Operation | Guarantee |
|---|---|
| `deposit(amount: Money)` | Adds `amount` to the balance. Throws `CurrencyMismatchException` if `amount.currency` differs from the account's currency. |
| `withdraw(amount: Money)` | Subtracts `amount`. Same currency check. **Does not** check for sufficient funds — the balance can go negative. |

Both operations mutate in place. Callers are the [[Transaction]] subclasses
during `commit()` / `reverse()`, never GraphQL controllers directly.

## Invariants

- An account's currency never changes after creation. (No operation exposes
  it; enforced by construction.)
- Every deposit/withdraw must match the account's currency. See
  [[Invariants#Currency consistency]].
- Balance may be negative (overdraft). The ledger records reality even when
  it goes below zero — expenses entered out of order, credit-like accounts,
  genuine overdrafts — so the API has no "insufficient funds" failure.
  Reporting must handle negative balances. Locked in by
  `AccountTest.withdraw_insufficientBalance_negativeBalance`.

## Relationships

- [[App User]] `1 ──< owns >──* ` Account.
- Account `1 ──< is source/target of >──* ` [[Transaction]] (via `from` / `to`
  on [[Expense]], [[Income]], [[Transfer]]).
- Account holds one [[Money]] as its balance.

## Open questions

- Should `withdraw` enforce a floor (zero, or a per-account overdraft limit)?
  Currently unbounded.
- Deleting an account with transactions referencing it: `deleteAccount` in
  `AccountController.kt:51` does a bare `deleteById`. FK from `transaction`
  is `ON DELETE` default (no action) — behavior under referenced rows is
  untested.
- No concept of account "type" (cash, bank, credit). Out of scope for now.
