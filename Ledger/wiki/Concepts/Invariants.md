---
type: concept
status: draft
updated: 2026-10-11
tags: [concept, invariants, rules]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/
  - src/main/resources/db/migration/V1__init.sql
---

# Invariants

Consolidated list of rules the model guarantees. Each links to where it is
enforced and to the page that owns it. TDD means most of these have a named
test — cited where known.

## Currency consistency

The model never lets two different [[Currency]] values interact implicitly.

| # | Rule | Enforced at | Test |
|---|---|---|---|
| C1 | `Money + Money` and `Money - Money` require equal currencies | `Money.kt:31` / `:41` | `MoneyTest.plus_differentCurrencies_exceptionThrown` |
| C2 | `Account.deposit` / `withdraw` require the amount's currency to equal the account's | `Account.kt:38` / `:48` | `AccountTest.deposit_differentCurrency_exceptionThrown` |
| C3 | `Expense.amount.currency == from.balance.currency` | `Expense.kt:20` | `TransactionTest.createExpense_differentCurrencies_exceptionThrown` |
| C4 | `Income.amount.currency == to.balance.currency` | `Income.kt:20` | `TransactionTest.createIncome_differentCurrencies_exceptionThrown` |
| C5 | `Transfer.amount.currency == from.balance.currency` | `Transfer.kt:40` | `TransactionTest.createTransfer_differentCurrenciesFromAccount_exceptionThrown` |
| C6 | Cross-currency `Transfer`: `convertedAmount.currency == to.balance.currency` | `Transfer.kt:65` | `TransactionTest.createTransfer_differentCurrenciesToAccount_exceptionThrown` |

Violations throw `CurrencyMismatchException` (or `TransferException` for C7/C8
below). Owner pages: [[Money]], [[Account]], [[Multi-Currency Transfer]].

## Transfer well-formedness

| # | Rule | Test |
|---|---|---|
| C7 | Same-currency transfer must **not** carry `convertedAmount` | `TransactionTest.createTransfer_sameCurrenciesButWithConvertedAmount_exceptionThrown` |
| C8 | Cross-currency transfer **must** carry `convertedAmount` | `TransactionTest.createTransfer_differentCurrenciesNoConvertedAmount_exceptionThrown` |

Owner: [[Multi-Currency Transfer]].

## Transaction lifecycle

| # | Rule | Enforced at | Test |
|---|---|---|---|
| L3 | `reverse()` exactly undoes what the balances reflect (the committed version) | `Transaction.reverse()` + subclass `reverseImpl()` | `*Test.reverse_committed*`, `*Test.reverse_edited*` |
| L5 | Editing then `commit()` shifts balances by exactly the difference; `id`, `occurredAt`, type and accounts are unchanged; an invalid value throws in the setter and changes nothing | setters + `snapshot` in `Transaction` | `*Test.commit_edited*`, `*Test.set*_exceptionThrownAndUnchanged` |
| L7 | `commit()` and `reverse()` are idempotent; a loaded transaction is committed | `committed` flag, `@PostLoad` | `*Test.commit_committed*`, `*Test.reverse_reversed*` |

Owner: [[Transaction Lifecycle]].

## Amounts

| # | Rule | Enforced at | Test |
|---|---|---|---|
| A1 | A [[Transaction]] `amount` must be **strictly `> 0`** (create and set) | `requirePositive` in `Transaction.kt` | `TransactionTest.create*_nonPositiveAmount_exceptionThrown`, `*Test.setAmount_nonPositiveAmount_*` |
| A2 | `Transfer.convertedAmount`, when present, must be **`> 0`** | `Transfer.requireValidConvertedAmount` | `TransactionTest.createTransfer_nonPositiveConvertedAmount_exceptionThrown`, `TransferTest.setConvertedAmount_nonPositive_*` |

The rule is on **transaction amounts**, not on [[Money]]: balances can go
negative (overdraft, see [[Account]]), so `Money` stays sign-agnostic. It
lives in the domain rather than the GraphQL controllers so every caller is
covered.

## Concurrency

| # | Rule | Enforced at | Test |
|---|---|---|---|
| W1 | Concurrent balance-changing mutations never lose an update | `SELECT … FOR UPDATE` on accounts (id order), then for update/delete the transaction row — `TransactionController`, `AccountRepository.lockByTransactionId` | `TransactionConcurrencyTest` |

Accounts are locked in `id` order everywhere, so no lock cycle can form.
Accounts load before the transaction row, so the transaction resolves to the
locked, fresh instances. Every balance-changing mutation must lock — an
unlocked `withdraw` could overwrite a corrected balance. Pessimistic locks
over `@Version`: no migration, no client retries, and contention is low with
one user per tenant. The lock query is native SQL on `from_account_id` /
`to_account_id`, so it depends on single-table inheritance; in exchange the
domain carries no persistence-only "which accounts" method.

Locking is explicit: each controller mutation calls the lock queries itself,
so W1 holds only as long as every mutation remembers to. Making it implicit
is on [[Open Questions]].

## Tenant isolation

| # | Rule | Enforced at |
|---|---|---|
| T1 | A query returns only rows owned by the current [[App User]] | Postgres RLS policies, `V2__enable_rls.sql` |
| T2 | Inserted rows get `user_id` from the session automatically | DB trigger `set_user_id_from_session`, `V3` |
| T3 | `app.current_user_id` is set before every `@Transactional` method | `RlsAspect` |

Owner: [[Tenant Isolation]]. Tests: `AccountAccessControlTest`,
`CategoryAccessControlTest`,
`TransactionAccessControlTest`.

## Uniqueness (DB-level)

- `account (name, user_id)` unique.
- `category (name, user_id)` unique.
- `app_user.provider_user_id` unique.

## Structural (DB CHECK constraints, `V1__init.sql`)

- `EXPENSE` rows: `from_account_id NOT NULL`, no conversion columns.
- `INCOME` rows: `to_account_id NOT NULL`, no conversion columns.
- `TRANSFER` rows: both `from_account_id` and `to_account_id` NOT NULL.
- `type IN ('EXPENSE','INCOME','TRANSFER')`.

## Rules that are *deliberately absent*

- **No sufficient-funds check.** Overdraft is allowed — see [[Account]].
  Test: `AccountTest.withdraw_insufficientBalance_negativeBalance`.

## Planned — decided, not yet enforced

These rules are agreed but the code does not check them yet.

| # | Rule | Where it will live | Decision |
|---|---|---|---|
| S1 | A [[Transfer]] must have `from != to` (no self-transfer) | `Transfer.init` | gap G2 in [[Model vs Code]] |

