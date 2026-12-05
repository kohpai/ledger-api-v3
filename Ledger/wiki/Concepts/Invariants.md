---
type: concept
status: draft
updated: 2026-12-06
tags: [concept, invariants, rules]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/
  - src/main/resources/db/migration/V1__init.sql
---

# Invariants

Consolidated list of rules the model guarantees. Each links to where it is
enforced and to the page that owns it. TDD means most of these have a named
test — cited where known.

Numbers follow the author's model (`raw/domain-models/*.drawio`): `M` for
[[Money]], `T` for the Transaction diagram, `A` for [[App User]]. `B*`,
`L*` and `C*` are wiki-only: the model states the lifecycle rules through
its pseudo-code instead of numbering them.

## Currency consistency

The model never lets two different [[Currency]] values interact implicitly.

| # | Rule | Enforced at | Test |
|---|---|---|---|
| M1 | `Money + Money` and `Money - Money` require equal currencies | `Money.kt:31` / `:41` | `MoneyTest.plus_differentCurrencies_exceptionThrown` |
| T2 | `Expense.amount.currency == from.currency` | `Expense.kt:29` | `TransactionTest.createExpense_differentCurrencies_exceptionThrown` |
| T3 | `Income.amount.currency == to.currency` | `Income.kt:29` | `TransactionTest.createIncome_differentCurrencies_exceptionThrown` |
| T4 | `Transfer.amount.currency == from.currency` | `Transfer.kt:54` | `TransactionTest.createTransfer_differentCurrenciesFromAccount_exceptionThrown` |
| T4 | Cross-currency `Transfer`: `convertedAmount.currency == to.currency` | `Transfer.kt:69` | `TransactionTest.createTransfer_differentCurrenciesToAccount_exceptionThrown` |
| B1 | A [[Balance Check]]'s `balance` is in its account's currency | `BalanceCheck.kt:42` | `BalanceCheckTest.create_differentCurrency_exceptionThrown`, `AccountControllerTest.patchAccount_balanceInOtherCurrency_returnsCurrencyMismatch` |

T1 (`Account.deposit` / `withdraw` matched the account's currency) is gone
with stored balances; nothing adds money to an account any more.

T2–T6 are checked by each subclass's `requireValid()`, at construction and
at the end of every patch, not in setters: a patch can change an amount
and an account together (`*Test.requireValid_*`). Violations throw
`CurrencyMismatchException` (or `TransferException` for T5 and T6 below). Owner pages: [[Money]], [[Account]], [[Multi-Currency Transfer]].

## Transfer well-formedness

| # | Rule | Test |
|---|---|---|
| T5 | Same-currency transfer must **not** carry `convertedAmount` | `TransactionTest.createTransfer_sameCurrenciesButWithConvertedAmount_exceptionThrown` |
| T5 | Cross-currency transfer **must** carry `convertedAmount` | `TransactionTest.createTransfer_differentCurrenciesNoConvertedAmount_exceptionThrown`, `TransferTest.requireValid_nullConvertedAmountOnCrossCurrency_*` |
| T6 | `from != to`: no self-transfer, on create or patch | `TransactionTest.createTransfer_sameAccount_exceptionThrown`, `TransferTest.requireValid_toSameAccountAsFrom_*`, `TransactionControllerTest.transfer_sameAccount_*`, `TransactionControllerTest.patchTransfer_toAccountIdSameAsFrom_*` |

Owner: [[Multi-Currency Transfer]].

## Balances

| # | Rule | Enforced at | Test |
|---|---|---|---|
| B2 | Every [[Account]] has a [[Balance Check]]: its opening balance | `createAccount`, `initializeUser`, V12 for accounts that existed | `AccountControllerTest.balanceChecks_newAccount_openingCheckOnly`, `DefaultAccountsTest`, `OpenBalanceChecksMigrationTest` |
| B3 | `Account.balance` = the latest check + the flow of the transactions after it; a transaction at a check's time is in the check | `BalanceCheckRepository.findBalances`, behind `AccountBalances` | `TransactionControllerTest.*_beforeOpeningBalance*`, `*_atBalanceCheck_alreadyInTheCheck` |
| B4 | A check's `expected` = the previous check + the flow after it up to and including its `at`; `adjustment` = `balance − expected`; both null for the opening check and computed on read | `BalanceCheckRepository.findReconciled`, `ReconciledBalanceCheck` | `ReconciledBalanceCheckTest`, `AccountControllerTest.balanceChecks_*` |
| L8 | Deleting an [[Account]] leaves every other account's balance unchanged: a transfer becomes one-sided on the account it keeps, in that account's currency, and still counts there | `withoutAccount`, `AccountDeletion` | `*Test.withoutAccount_*`, `AccountControllerTest.deleteAccount_*`, `AccountControllerTest.deleteTransaction_rewrittenTransfer_otherAccountRestored` |

The flow: an [[Expense]] subtracts `amount` from `from`, an [[Income]] adds
`amount` to `to`, a [[Transfer]] does both, adding `convertedAmount ?:
amount` to `to`. Owner: [[Balance Check]]. B1 is under
[[#Currency consistency]].

L3, L5 and L7 (commit / reverse moved balances exactly once, and edits
by the difference) went with stored balances: no operation moves a
balance, so there is nothing to apply twice or undo.

## Amounts

| # | Rule | Enforced at | Test |
|---|---|---|---|
| M2 | A [[Money]] amount has at most its [[Currency]]'s `minorUnits` decimal places (trailing zeros ignored) | `Money` init | `MoneyTest.init_subMinorUnitAmount_exceptionThrown`, `MoneyTest.init_fractionalJpy_exceptionThrown`, `TransactionControllerTest.*_subMinorUnit*`, `AccountControllerTest.*_subMinorUnitBalance_*` |
| T7 | A [[Transaction]] `amount` must be **strictly `> 0`** (create and set) | `requirePositive` in `Transaction.kt` | `TransactionTest.create*_nonPositiveAmount_exceptionThrown`, `*Test.setAmount_nonPositiveAmount_*` |
| T5 | `Transfer.convertedAmount`, when present, must be **`> 0`** | `requirePositive` in the `convertedAmount` setter and `Transfer.requireValidConvertedAmount` | `TransactionTest.createTransfer_nonPositiveConvertedAmount_exceptionThrown`, `TransferTest.setConvertedAmount_nonPositive_*` |

M2 covers every [[Money]]: balances, amounts, converted amounts. It is
`BAD_REQUEST` / `SUB_MINOR_UNIT_AMOUNT`.

T7 and T5 are on **transaction amounts**, not on [[Money]]: balances can go
negative (overdraft, see [[Account]]), so `Money` stays sign-agnostic. It
lives in the domain rather than the GraphQL controllers so every caller is
covered.

## Concurrency

No rule needed. Concurrent mutations can't lose an update because none
writes a balance: each writes only its own row (a transaction, a
[[Balance Check]], an account's name), and balances are summed on read.
`TransactionConcurrencyTest` still checks this under parallel withdraws
and patches. The old W1 (lock accounts in id order on every
balance-changing mutation) went with stored balances on 2026-12-04.

## Tenant isolation

| # | Rule | Enforced at |
|---|---|---|
| A1 | A user sees and changes only their own data | Postgres RLS policies, `V2__enable_rls.sql` |

A1 rests on two mechanisms: inserted rows get `user_id` from the session
(DB trigger `set_user_id_from_session`, `V3`), and `app.current_user_id` is
set before every `@Transactional` method (`RlsAspect`).

Owner: [[Tenant Isolation]]. Tests: `AccountAccessControlTest`,
`CategoryAccessControlTest`,
`TransactionAccessControlTest`.

## Categories

| # | Rule | Enforced at | Test |
|---|---|---|---|
| C1 | Deleting a [[Category]] moves its transactions to "Other" and changes nothing else about them (no balance moves); "Other" itself can't be deleted | `Category.requireDeletable`, `CategoryController.deleteCategory`, the `Transaction.category` setter | `CategoryTest.requireDeletable_*`, `CategoryControllerTest.deleteCategory_with*_*MovedToOther`, `CategoryControllerTest.deleteCategory_other_returnsCategoryProtected` |
| C2 | "Other" can't be renamed | the `Category.name` setter | `CategoryTest.setName_other_exceptionThrown`, `CategoryControllerTest.patchCategory_other_returnsCategoryProtected` |
| C3 | "Other" is always `ANY` | the `Category.type` setter | `CategoryTest.setType_other_exceptionThrown`, `CategoryControllerTest.patchCategory_typeOfOther_returnsCategoryProtected` |

Owner: [[Category]].

## Names

| # | Rule | Enforced at | Test |
|---|---|---|---|
| — | An [[Account]] or [[Category]] name is trimmed and never blank | `String.toName()` (`Name.kt`), called by both constructors and `name` setters | `AccountTest.*Name*`, `CategoryTest.*Name*`, `*ControllerTest.*_blankName_returnsBlankName`, `*ControllerTest.*_paddedName_createsTrimmed` |

A blank name is `BAD_REQUEST` / `BLANK_NAME`. Unnumbered in the model
(see [[Model vs Code]] N21).

## Uniqueness (DB-level)

- `account (lower(name), user_id)` unique: names are unique per user
  ignoring case.
- `category (lower(name), user_id)` unique, likewise.

Both are unique indexes from `V9__case_insensitive_names.sql`.

Breaking either on create or patch is a `BAD_REQUEST` with code
`NAME_TAKEN`: `ControllerAdviser` maps any unique violation to it, since
these names are the only unique keys a client sets. Tests:
`*ControllerTest.createAccount_takenName_*`, `*.patchAccount_takenName_*`,
`*.createCategory_takenName_*`, `*.patchCategory_takenName_*`,
`*ControllerTest.*_nameDifferingInCase_returnsNameTaken`.
- `app_user.provider_user_id` unique.

## Structural (DB CHECK constraints, `V1__init.sql`)

- `EXPENSE` rows: `from_account_id NOT NULL`, no conversion columns.
- `INCOME` rows: `to_account_id NOT NULL`, no conversion columns.
- `TRANSFER` rows: both `from_account_id` and `to_account_id` NOT NULL.
- `type IN ('EXPENSE','INCOME','TRANSFER')`.

## Rules that are *deliberately absent*

- **T8 — no sufficient-funds check.** Overdraft is allowed — see [[Account]].
  Tests: `TransactionControllerTest.*_moreThanBalance_*`.

## Planned — decided, not yet enforced

These rules are agreed but the code does not check them yet.

| # | Rule | Where it will live | Decision |
|---|---|---|---|
| — | Deleting an [[App User]] deletes all their data | undecided | Decided 2026-10-12; gap G5 in [[Model vs Code]]. Not numbered in the model yet. |

