---
type: entity
status: draft
updated: 2026-10-18
tags: [domain, transaction, income]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Income.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/IncomeTest.kt
---

# Income

## Definition

A [[Transaction]] where money enters a single [[Account]] from outside the
ledger — salary, a refund, a gift. Discriminator value `INCOME`.

## State

Inherits `amount`, `category`, `occurredAt` from [[Transaction]]. Adds:

| Attribute | Type | Notes |
|---|---|---|
| `to` | [[Account]] | The account credited. Column `to_account_id`. Settable. |

## Behavior

| Operation | Effect |
|---|---|
| `commitImpl()` | `to.deposit(amount)` |
| `withoutAccount(account)` | `null` if `to == account` (deleted with it), else itself |
| `reverseImpl()` | `to.withdraw(amount)` |

Both run only through `commit()` / `reverse()` — see [[Transaction Lifecycle]].

## Invariants

- **Currency check.** `amount.currency` must equal
  `to.balance.currency`, else `CurrencyMismatchException`. Checked at
  construction and on `commit()` (`Income.kt:29`).
- **No conversion.** DB constraint `chk_income_no_conversion` forbids
  `converted_amount` / `converted_currency` on an `INCOME` row.

## GraphQL surface

Mutation `deposit(toAccountId, amount, categoryId, description)` →
`Income` (`TransactionController.kt:165`). Constructs the `Income`,
commits and persists it.

Mutation `patchIncome(id, toAccountId, amount, categoryId, description,
occurredAt)` → `Income`
(`TransactionController.kt:73`). See [[Transaction Lifecycle]].

## Relationships

- `Income * ──> 1` [[Account]] (`to`).
- Is-a [[Transaction]].
