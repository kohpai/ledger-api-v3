---
type: entity
status: draft
updated: 2026-10-04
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
| `to` | [[Account]] | The account credited. Column `to_account_id`. |

## Behavior

| Operation | Effect |
|---|---|
| `execute()` | `to.deposit(amount)` |
| `reverse()` | `to.withdraw(amount)` |

`execute()` runs once, at the end of `init` — see [[Transaction Lifecycle]].

## Invariants

- **Construction currency check.** `amount.currency` must equal
  `to.balance.currency`, else `CurrencyMismatchException` (`Income.kt:20`).
- **No conversion.** DB constraint `chk_income_no_conversion` forbids
  `converted_amount` / `converted_currency` on an `INCOME` row.

## GraphQL surface

Mutation `deposit(toAccountId, amount, categoryId)` → `Income`
(`TransactionController.kt:102`). Constructs the `Income` (which applies it),
persists.

## Relationships

- `Income * ──> 1` [[Account]] (`to`).
- Is-a [[Transaction]].
