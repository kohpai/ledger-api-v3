---
type: entity
status: draft
updated: 2026-10-18
tags: [domain, account, aggregate-root]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/Account.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/AccountTest.kt
  - src/main/resources/db/migration/V1__init.sql
  - src/main/kotlin/org/forestware/expenseledger/graphql/AccountController.kt
  - src/test/kotlin/org/forestware/expenseledger/graphql/AccountControllerTest.kt
  - conversation 2026-10-18 (deleteAccount with history)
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

### Deletion

`deleteAccount(id)` is a hard delete, allowed even when transactions
reference the account. In one DB transaction, each transaction touching
the account is replaced by what `withoutAccount(account)` returns
([[Transaction]]):

- [[Expense]] / [[Income]] on it → deleted. No balance is reversed: the
  only balance involved is the one being deleted.
- [[Transfer]] with the other account R → rewritten in place as an
  [[Expense]] (R was `from`) or [[Income]] (R was `to`) on R, in R's
  currency (`convertedAmount` when R was a cross-currency `to`). It keeps
  its `id`, category, description and `occurredAt`. R's balance is
  unchanged, and its history still adds up to it (L8).
- A self-transfer on it (T6 still pending) → deleted.

It returns the deleted `id`. Locking: the rows that reference the
account, then the account, then those rows again to catch any created
while waiting (W1). `AccountController.deleteAccount`.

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

## Rationale

- **Hard delete, no archived flag.** An archived account would still hold
  its `UNIQUE (name, user_id)` slot.
- **Transfers are rewritten, not cascaded.** Deleting a transfer would
  either change R's balance (reverse) or leave R's history not adding up
  to its balance (no reverse). One-sided on R keeps both: the money really
  moved.
- **Rewritten in place, keeping `id`**, like patches (see
  [[Transaction Lifecycle#Rationale]]). Hibernate can't change an entity's
  class and the ID is `GENERATED ALWAYS`, so
  `TransactionReplacerImpl.replace` inserts the replacement as its own row,
  copies its columns onto the old row with native SQL, and deletes the
  temporary row (each rewrite uses up one sequence value). The "which side
  survives" rule stays in the domain (`Transfer.withoutAccount`).
- **Leaving the transactions without an account was rejected.** The FKs and
  CHECK constraints need an account on every [[Expense]] / [[Income]], and
  such a row would belong to no balance.

## Open questions

- Should `withdraw` enforce a floor (zero, or a per-account overdraft limit)?
  Currently unbounded.
- **Moving transactions on delete** (possible future feature): let the user
  pick an account X to receive the deleted account's expenses and incomes
  instead of deleting them, X's balance changing by their net effect. It
  would need X in the same currency. Not built (author's decision,
  2026-10-18).
- No concept of account "type" (cash, bank, credit). Out of scope for now.
