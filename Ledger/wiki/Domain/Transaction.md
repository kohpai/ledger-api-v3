---
type: entity
status: draft
updated: 2026-12-04
tags: [domain, transaction, aggregate-root]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/TransactionException.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/TransactionTest.kt
  - src/main/resources/db/migration/V1__init.sql
  - commit 272ca47 / conversation 2026-10-19
  - conversation 2026-12-04 (properties over setter methods)
---

# Transaction

## Definition

A single movement of money. Committing it applies it to [[Account]]
balances; deleting it reverses it first. Abstract — every real transaction is an
[[Expense]], an [[Income]], or a [[Transfer]].

## Classification

Abstract entity; aggregate root for a money movement. Identity is the
generated `id`.

Persisted with **single-table inheritance** — one `transaction` table, a
`type` discriminator column (`EXPENSE` / `INCOME` / `TRANSFER`).
Subclass-only columns (`from_account_id`, `to_account_id`,
`converted_amount`, `converted_currency`) are nullable and guarded by
per-type `chk_*` CHECK constraints.

**Why single-table:** the `transactions` query returns one mixed,
paginated list, filterable by `type`. The first schema had three tables
(`expense`, `income`, `transfer`, table-per-class) sharing one id
sequence; that query then needs a `UNION` across them, so the author
switched to one table. The cost is columns that are meaningless for some
rows, so integrity rests on the CHECKs. `AccountRepository
.lockByTransactionId` also relies on this layout. Joined inheritance
(joins on every read) was not chosen. Dropping inheritance for a `kind`
field would lose the per-type `commitImpl()` / `reverseImpl()`
polymorphism.

## State

| Attribute | Type | Notes |
|---|---|---|
| `id` | `Long?` | DB identity |
| `amount` | [[Money]] | The primary amount. For a cross-currency [[Transfer]] this is the *source* amount. Settable. |
| `category` | [[Category]] | Defaults to `DefaultCategories.OTHER`. Settable; moves no money, so no snapshot. |
| `description` | `String?` | Free text, optional, no length limit. Column `description TEXT` (`V4`). Settable; moves no money, so no snapshot. |
| `committed` | `Boolean` | `@Transient`. Balances reflect the current values. `@PostLoad` sets it. |
| `snapshot` | `Transaction?` | `@Transient`. The committed version, from the first edit until `commit()`. |
| `dtype` | `String?` | Read-only mirror of the `type` discriminator. |
| `occurredAt` | `Instant` | When the money moved. Constructor argument, defaults to `Instant.now()`; any instant, past or future. Settable (back-dating); moves no money, so no snapshot. Column `occurred_at NOT NULL` (`V5`). |

`user_id` is on the table (trigger-set, RLS-enforced) but not the class. See
[[Tenant Isolation]].

> [!note] Differs from the original model (M1)
> The author's class diagram had `isCommitted: Boolean` and
> `committedAt: Instant`. Here `committed` is an in-memory flag only: a
> loaded row has always moved its money, so persisting it adds nothing.
> The date is `occurredAt`. See [[Model vs Code]].

## Behavior

The lifecycle is the heart of this entity — full detail in
[[Transaction Lifecycle]].

> [!warning] Model vs code
> `withoutAccount(account)` and rule L8 (deleting an [[Account]]) are not
> in Transaction.drawio. [[Model vs Code]] N15.

> [!warning] Model vs code
> The author's lifecycle treats a category or description change as an
> edit that takes a snapshot; the code doesn't. [[Model vs Code]] N19.

| Operation | Effect |
|---|---|
| constructor | Validate. Moves no money. |
| setters | Check what one value can (positive amounts). The first edit of a money field (amount, accounts, `convertedAmount`) on a committed transaction snapshots it; `category`, `description` and `occurredAt` don't, so a committed transaction stays committed. |
| `commit()` | `requireValid()`, reverse the snapshot (if any), apply the movement. Idempotent. |
| `reverse()` | Undo what the balances reflect. Idempotent. Called right before deletion. |
| `commitImpl()` / `reverseImpl()` *(protected, abstract)* | Subclass applies / undoes its movement. |
| `withoutAccount(account)` *(abstract)* | What remains once `account` is deleted: itself, a replacement on the account it keeps, or `null`. This one hands its applied movement over to a replacement (`handOverTo`), so it is committed when this one is (L8). Used by [[Account#Deletion]]. |
| `requireValid()` *(protected, abstract)* | Subclass cross-field rules (T2–T5); used by `init` and `commit()`. |

`TransactionException` is the base; `TransferException` extends it for
[[Transfer]]-specific construction errors and `NonPositiveAmountException`
for rules T7/T5.

## Invariants

- **Commit once.** `commit()` / `reverse()` are idempotent (L7); a loaded
  transaction is committed.
- **Currency match.** `amount.currency` equals the relevant [[Account]]
  currency, checked in `init` and `commit()`.
- **Positive amounts.** `amount > 0` on create and set (T7, T5).
- See [[Invariants]] for the consolidated list.

## Relationships

- [[App User]] `1 ──< owns >──* ` Transaction.
- Transaction `* ──> 1` [[Category]].
- Subclasses reference [[Account]] via `from` / `to`, both settable.

## Rationale

- **Properties, not setter methods** (author's decision, 2026-12-04),
  across the model. Changing one attribute is a property assignment,
  even when a rule guards it: the custom setter holds the rule
  (`amount` positive, an [[Account]] or [[Category]] name trimmed and
  non-blank, "Other" fixed). A named method is kept for a domain action
  that does more than assign one value: `commit()`, `reverse()`,
  `withoutAccount()`, `Account.deposit` / `withdraw` / `correctBalance`.
  A Kotlin setter is already a method: a rejected `recategorize()` only
  assigned, and the rules of `rename()` / `retype()` fit in the setter.
  Constructors bypass setters, so a guarded property applies its rule in
  its initializer too.

## Open questions

- **"Complex transactions"** from the old roadmap — multi-leg movements — have
  no model yet. New subclass? Composite aggregate? Undecided.
- `commit()` / `reverse()` change [[Account]] balances, so one operation
  spans up to three aggregates. State it as a model rule, or leave it to
  W1's locking? See [[Open Questions#Concurrency]].
- `occurred_at` keeps its DB default of `CURRENT_TIMESTAMP`, but the domain
  always sets it explicitly on construction. The default only matters if a row
  is inserted outside the domain path.
