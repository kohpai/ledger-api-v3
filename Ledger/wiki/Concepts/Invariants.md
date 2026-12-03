---
type: concept
status: draft
updated: 2026-12-04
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
[[Money]], `T` for the Transaction diagram, `A` for [[App User]]. `W1`,
`L*` and `C*` are wiki-only: the model states the lifecycle rules through
its pseudo-code instead of numbering them.

## Currency consistency

The model never lets two different [[Currency]] values interact implicitly.

| # | Rule | Enforced at | Test |
|---|---|---|---|
| M1 | `Money + Money` and `Money - Money` require equal currencies | `Money.kt:31` / `:41` | `MoneyTest.plus_differentCurrencies_exceptionThrown` |
| T1 | `Account.deposit` / `withdraw` require the amount's currency to equal the account's | `Account.kt:38` / `:48` | `AccountTest.deposit_differentCurrency_exceptionThrown` |
| T2 | `Expense.amount.currency == from.balance.currency` | `Expense.kt:29` | `TransactionTest.createExpense_differentCurrencies_exceptionThrown` |
| T3 | `Income.amount.currency == to.balance.currency` | `Income.kt:29` | `TransactionTest.createIncome_differentCurrencies_exceptionThrown` |
| T4 | `Transfer.amount.currency == from.balance.currency` | `Transfer.kt:59` | `TransactionTest.createTransfer_differentCurrenciesFromAccount_exceptionThrown` |
| T4 | Cross-currency `Transfer`: `convertedAmount.currency == to.balance.currency` | `Transfer.kt:94` | `TransactionTest.createTransfer_differentCurrenciesToAccount_exceptionThrown` |

T2–T6 are checked by each subclass's `requireValid()`, at construction and
on `commit()`, not in setters: a patch can change an amount and an account
together (`*Test.commit_differentCurrency_*`). Violations throw
`CurrencyMismatchException` (or `TransferException` for T5 and T6 below). Owner pages: [[Money]], [[Account]], [[Multi-Currency Transfer]].

## Transfer well-formedness

| # | Rule | Test |
|---|---|---|
| T5 | Same-currency transfer must **not** carry `convertedAmount` | `TransactionTest.createTransfer_sameCurrenciesButWithConvertedAmount_exceptionThrown` |
| T5 | Cross-currency transfer **must** carry `convertedAmount` | `TransactionTest.createTransfer_differentCurrenciesNoConvertedAmount_exceptionThrown`, `TransferTest.commit_nullConvertedAmountOnCrossCurrency_*` |
| T6 | `from != to`: no self-transfer, on create or patch | `TransactionTest.createTransfer_sameAccount_exceptionThrown`, `TransferTest.commit_toSameAccountAsFrom_*`, `TransactionControllerTest.transfer_sameAccount_*`, `TransactionControllerTest.patchTransfer_toAccountIdSameAsFrom_*` |

Owner: [[Multi-Currency Transfer]].

## Transaction lifecycle

| # | Rule | Enforced at | Test |
|---|---|---|---|
| L3 | `reverse()` exactly undoes what the balances reflect (the committed version) | `Transaction.reverse()` + subclass `reverseImpl()` | `*Test.reverse_committed*`, `*Test.reverse_edited*` |
| L5 | Editing then `commit()` shifts balances by exactly the difference, moving them off an old account and onto a new one if the account changed; `id` and type are unchanged; a non-positive amount throws in the setter, a cross-field violation throws in `commit()`, and neither moves any balance | setters + `snapshot` + `requireValid()` in `Transaction` | `*Test.commit_edited*`, `*Test.commit_moved*`, `*Test.commit_backdated*`, `*Test.commit_differentCurrency_*`, `*Test.set*_exceptionThrownAndUnchanged` |
| L7 | `commit()` and `reverse()` are idempotent; a loaded transaction is committed | `committed` flag, `@PostLoad` | `*Test.commit_committed*`, `*Test.reverse_reversed*` |
| L8 | Deleting an [[Account]] leaves every other account's balance unchanged and still the sum of its history: a transfer becomes one-sided on the account it keeps, in that account's currency, and reversing it restores that account | `withoutAccount` + `handOverTo`, `AccountDeletion` | `*Test.withoutAccount_*`, `TransferTest.reverse_without*`, `AccountControllerTest.deleteAccount_*`, `AccountControllerTest.deleteTransaction_rewrittenTransfer_otherAccountRestored` |

Owner: [[Transaction Lifecycle]].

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

| # | Rule | Enforced at | Test |
|---|---|---|---|
| W1 | Concurrent balance-changing mutations never lose an update | `SELECT … FOR UPDATE`: create locks its accounts (id order); patch/delete lock the transaction row, then its accounts and any it moves to (id order) — `TransactionController`, `AccountRepository.lockByTransactionId`; `deleteAccount` locks the rows touching the account (id order), the account, then the rows again — `AccountDeletion`, `TransactionRepository.lockByAccountId`; `patchAccount` locks the account — `AccountRepository.findLockedById` | `TransactionConcurrencyTest` |

Accounts are locked in `id` order everywhere, and only patch/delete lock a
transaction row, always before any account, so no lock cycle can form. The
row goes first because a patch can move it to another account: reading its
accounts before locking it could miss the one a concurrent patch just moved
it to (`patchExpense_concurrentAccountMoves_noLostUpdates` fails that way).
The accounts are loaded (by the native query) before the transaction
entity, so it resolves to the locked, fresh instances. Every balance-changing mutation must lock — an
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
| C1 | Deleting a [[Category]] moves its transactions to "Other" and changes nothing else about them (no balance moves); "Other" itself can't be deleted | `Category.requireDeletable`, `CategoryController.deleteCategory`, the `Transaction.category` setter | `CategoryTest.requireDeletable_*`, `*Test.setCategory_committed*`, `CategoryControllerTest.deleteCategory_with*_*MovedToOther`, `CategoryControllerTest.deleteCategory_other_returnsCategoryProtected` |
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
  Test: `AccountTest.withdraw_insufficientBalance_negativeBalance`.

## Planned — decided, not yet enforced

These rules are agreed but the code does not check them yet.

| # | Rule | Where it will live | Decision |
|---|---|---|---|
| — | Deleting an [[App User]] deletes all their data | undecided | Decided 2026-10-12; gap G5 in [[Model vs Code]]. Not numbered in the model yet. |

