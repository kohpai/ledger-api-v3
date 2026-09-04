---
type: concept
status: draft
updated: 2026-09-02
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
| C8 | Cross-currency transfer **must** carry `convertedAmount` | `TransactionTest.createTransfer_differentCurrenciesButConvertedAmountNotProvided_exceptionThrown` |

Owner: [[Multi-Currency Transfer]].

## Transaction lifecycle

| # | Rule | Enforced at | Test |
|---|---|---|---|
| L1 | A transaction cannot be committed twice | `Transaction.kt:67` | `ExpenseTest.commit_committedExpense_exceptionThrown` (+ Income, Transfer) |
| L2 | A transaction cannot be rolled back before it is committed | `Transaction.kt:74` | `ExpenseTest.rollBack_uncommittedExpense_exceptionThrown` (+ Income, Transfer) |
| L3 | `rollBack()` exactly reverses `commit()`'s balance effect | subclass `undo()` | `*Test.rollBack_committed*_accountBalanceRestored` |

Owner: [[Transaction Lifecycle]].

## Tenant isolation

| # | Rule | Enforced at |
|---|---|---|
| T1 | A query returns only rows owned by the current [[App User]] | Postgres RLS policies, `V2__enable_rls.sql` |
| T2 | Inserted rows get `user_id` from the session automatically | DB trigger `set_user_id_from_session`, `V3` |
| T3 | `app.current_user_id` is set before every `@Transactional` method | `RlsAspect` |

Owner: [[Tenant Isolation]]. Tests: `AccountAccessControlTest`,
`CategoryAccessControlTest`.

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

- **No sufficient-funds check.** Overdraft is allowed —
  [[0005-overdraft-allowed-negative-balances]].
  Test: `AccountTest.withdraw_insufficientBalance_negativeBalance`.

## Planned — decided, not yet enforced

These rules are agreed (see the linked decisions) but the code does not check
them yet. Track implementation in the ADR checklists.

| # | Rule | Where it will live | Decision |
|---|---|---|---|
| A1 | A [[Transaction]] `amount` must be **strictly `> 0`** | `Transaction.init` | [[0006-transaction-amounts-must-be-positive]] |
| A2 | `Transfer.convertedAmount`, when present, must be **`> 0`** | `Transfer.init` | [[0006-transaction-amounts-must-be-positive]] |
| S1 | A [[Transfer]] must have `from != to` (no self-transfer) | `Transfer.init` | gap G2 in [[Model vs Code]] |

Note: the positivity rule is on **transaction amounts**, not on [[Money]] —
`Money` must still permit negative values because [[Account]] balances can go
negative ([[0005-overdraft-allowed-negative-balances]]).
