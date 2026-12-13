---
type: concept
status: draft
updated: 2026-12-13
tags: [concept, transfer, currency, multi-currency]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transfer.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/TransferTest.kt
---

# Multi-Currency Transfer

How a [[Transfer]] handles two [[Account]]s that may not share a [[Currency]].

## The rule in one sentence

`amount` is always what leaves `from` (in `from`'s currency); `convertedAmount`
is what arrives at `to` (in `to`'s currency) and is present **iff** the two
accounts differ in currency.

## Decision table

| `from` ccy vs `to` ccy | `convertedAmount` | Result |
|---|---|---|
| same | `null` | OK — `to` receives `amount` |
| same | non-null | `TransferException` (invariant **T5**) |
| different | `null` | `TransferException` (invariant **T6**) |
| different | non-null, wrong currency | `CurrencyMismatchException` (invariant **T10**, wiki-only: [[Model vs Code]] N28) |
| different | non-null, `== to` currency | OK — `to` receives `convertedAmount` |

Plus always: `amount.currency == from.currency` or
`CurrencyMismatchException` (**T8**).

## Why store `convertedAmount`

The conversion rate is **caller-supplied**, not derived — the model has no
rate source (see [[Currency]]). Balances are derived from transactions
([[Balance Check#Balance]]), so `to`'s balance counts the stored
`convertedAmount` and `from`'s counts `amount`. Without the stored value
the receiving side's balance could not be computed at all. Deleting the
transfer drops both figures together (test
`TransactionControllerTest.deleteTransaction_existingTransferCrossCurrency_restoresBalances`).

## Example

`from` = 100 USD, `to` = 0 THB, transfer `amount` = 10 USD,
`convertedAmount` = 350 THB.

- Once recorded: `from` = 90 USD, `to` = 350 THB.
- Once deleted: `from` = 100 USD, `to` = 0 THB.

## Open questions

- No validation that `convertedAmount` is economically sane (no rate bounds,
  no non-negativity). A typo of `35000` THB is accepted.
