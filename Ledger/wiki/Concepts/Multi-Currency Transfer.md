---
type: concept
status: draft
updated: 2026-10-04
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
| same | non-null | `TransferException` (invariant **C7**) |
| different | `null` | `TransferException` (invariant **C8**) |
| different | non-null, wrong currency | `CurrencyMismatchException` (invariant **C6**) |
| different | non-null, `== to` currency | OK — `to` receives `convertedAmount` |

Plus always: `amount.currency == from.balance.currency` or
`CurrencyMismatchException` (**C5**).

## Why store `convertedAmount`

The conversion rate is **caller-supplied**, not derived — the model has no
rate source (see [[Currency]]). Persisting `convertedAmount` is what makes
deletion correct: `reverse()` credits `from` back its `amount` and debits `to`
the exact `convertedAmount` that was originally applied. Without the stored
value, deleting a cross-currency transfer could not reconstruct the receiving-side
figure. Proven by
`TransferTest.reverse_recordedTransferCrossCurrency_accountsRestored`.

## Example

`from` = 100 USD, `to` = 0 THB, transfer `amount` = 10 USD,
`convertedAmount` = 350 THB.

- After construction: `from` = 90 USD, `to` = 350 THB.
- After `reverse()`: `from` = 100 USD, `to` = 0 THB.

## Open questions

- No validation that `convertedAmount` is economically sane (no rate bounds,
  no non-negativity). A typo of `35000` THB is accepted.
- Same-currency transfer with `from == to` is not rejected — nets to zero.
  See [[Transfer]] open questions.
