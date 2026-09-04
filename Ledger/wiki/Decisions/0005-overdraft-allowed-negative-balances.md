---
type: decision
decision: 5
outcome: accepted
status: draft
updated: 2026-09-02
tags: [decision, account, balance, open]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/Account.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/AccountTest.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/ExpenseTest.kt
---

# 0005 — Overdraft allowed (balances may go negative)

**Outcome:** accepted (explicitly tested, so deliberate — but rationale not
written down).

## Context

`Account.withdraw(amount)` subtracts from the balance. A user might record an
[[Expense]] larger than the current balance (data entered out of order, a
credit-like account, a genuine overdraft).

## Decision

`withdraw` does **not** check for sufficient funds. It performs the currency
check and then `_balance -= amount`, which may produce a negative [[Money]].
No exception.

Tests lock this in:
- `AccountTest.withdraw_insufficientBalance_negativeBalance` expects
  `Money(-50, USD)`.
- `ExpenseTest.commit_uncommittedExpense_accountBalanceDecreased` expects
  `Money(-50, JPY)`.

## Consequences

- The ledger records reality even when it goes negative; no "insufficient
  funds" failure mode to handle in the GraphQL layer.
- No per-account overdraft limit exists — the balance is unbounded below.
- Reporting must be prepared for negative balances.

## Question for the human

Is unbounded overdraft the intent, or should there be:
- a hard floor at zero for some account kinds, or
- a configurable overdraft limit per [[Account]]?

Listed as a deliberate absence in [[Invariants#Rules that are deliberately
absent]].
