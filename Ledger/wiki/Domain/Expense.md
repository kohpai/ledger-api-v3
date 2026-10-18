---
type: entity
status: draft
updated: 2026-10-18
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
| `commitImpl()` | `from.withdraw(amount)` |
| `withoutAccount(account)` | `null` if `from == account` (deleted with it), else itself |
| `reverseImpl()` | `from.deposit(amount)` |

Both run only through `commit()` / `reverse()` — see [[Transaction Lifecycle]].

## Invariants

- **Currency check.** `amount.currency` must equal
  `from.balance.currency`, else `CurrencyMismatchException`. Checked at
  construction and on `commit()` (`Expense.kt:29`).
- **No conversion.** DB constraint `chk_expense_no_conversion` forbids
  `converted_amount` / `converted_currency` on an `EXPENSE` row.
- Withdrawing more than the balance is allowed — the account goes negative
  (test `create_expense_accountBalanceDecreased` expects
  `Money(-50, JPY)`). See [[Account]].

## GraphQL surface

Mutation `withdraw(fromAccountId, amount, categoryId, description)` →
`Expense` (`TransactionController.kt:141`). Constructs the `Expense`,
commits and persists it.

Mutation `patchExpense(id, fromAccountId, amount, categoryId, description,
occurredAt)` → `Expense`
(`TransactionController.kt:58`). See [[Transaction Lifecycle]].

## Relationships

- `Expense * ──> 1` [[Account]] (`from`).
- Is-a [[Transaction]].
