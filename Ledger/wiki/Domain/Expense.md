---
type: entity
status: draft
updated: 2026-12-04
tags: [domain, transaction, expense]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Expense.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/ExpenseTest.kt
---

# Expense

## Definition

A [[Transaction]] where money leaves a single [[Account]] and exits the
ledger — a purchase, a bill, a fee. Discriminator value `EXPENSE`.

## State

Inherits `amount`, `category`, `occurredAt` from [[Transaction]]. Adds:

| Attribute | Type | Notes |
|---|---|---|
| `from` | [[Account]] | The account debited. Column `from_account_id`. Settable. |

## Behavior

| Operation | Effect |
|---|---|
| `withoutAccount(account)` | `null` if `from == account` (deleted with it), else itself |

It subtracts `amount` from `from`'s balance, which is derived — see
[[Balance Check#Balance]].

## Invariants

- **Currency check.** `amount.currency` must equal `from.currency`, else
  `CurrencyMismatchException`. Checked by `requireValid()`, at
  construction and after a patch (`Expense.kt:29`).
- **No conversion.** DB constraint `chk_expense_no_conversion` forbids
  `converted_amount` / `converted_currency` on an `EXPENSE` row.
- Withdrawing more than the balance is allowed — the account goes negative
  (`TransactionControllerTest.withdraw_moreThanBalance_balanceNegative`).
  See [[Account]].

## GraphQL surface

Mutation `withdraw(fromAccountId, amount, categoryId, description)` →
`Expense` (`TransactionController.kt:159`). Constructs and persists the
`Expense`.

Mutation `patchExpense(id, fromAccountId, amount, categoryId, description,
occurredAt)` → `Expense`
(`TransactionController.kt:66`). See [[Transaction Lifecycle]].

## Relationships

- `Expense * ──> 1` [[Account]] (`from`).
- Is-a [[Transaction]].
