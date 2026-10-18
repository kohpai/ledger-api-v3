---
type: entity
status: draft
updated: 2026-10-19
tags: [domain, transaction, transfer, multi-currency]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transfer.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/TransferTest.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/transaction/TransactionTest.kt
---

# Transfer

## Definition

A [[Transaction]] that moves money from one [[Account]] to another. If the two
accounts hold different [[Currency]] values, the transfer also converts —
carrying an explicit `convertedAmount` for the receiving side. Discriminator
value `TRANSFER`.

## State

Inherits `amount`, `category`, `occurredAt` from [[Transaction]]. Adds:

| Attribute | Type | Notes |
|---|---|---|
| `from` | [[Account]] | Debited. Column `from_account_id`. Settable. |
| `to` | [[Account]] | Credited. Column `to_account_id`. Settable. |
| `convertedAmount` | [[Money]]? | The amount credited to `to`, in `to`'s currency. `null` for same-currency transfers; **required** for cross-currency. Columns `converted_amount` / `converted_currency`. |

`amount` is always in `from`'s currency.

## Behavior

| Operation | Effect |
|---|---|
| `commitImpl()` | `from.withdraw(amount)` then `to.deposit(convertedAmount ?: amount)` |
| `reverseImpl()` | `to.withdraw(convertedAmount ?: amount)` then `from.deposit(amount)` |
| `withoutAccount(account)` | Without `to`: an [[Expense]] of `amount` on `from`. Without `from`: an [[Income]] of `convertedAmount ?: amount` on `to`. Otherwise itself. The result keeps category, description, `occurredAt` and the applied movement (L8). |

Both run only through `commit()` / `reverse()` — see [[Transaction Lifecycle]].

## Invariants

Enforced by `requireValid()` at construction and on `commit()`
(`Transfer.kt:57`); the `convertedAmount` setter checks only that it is
positive. Full reasoning in
[[Multi-Currency Transfer]].

1. `from != to` (T6), else `TransferException`. A self-transfer would net
   to zero and only clutter the ledger.
2. `amount.currency == from.balance.currency`, else
   `CurrencyMismatchException`.
3. **Same currency (`from` and `to` match):** `convertedAmount` **must be
   null**, else `TransferException`.
4. **Different currency:** `convertedAmount` **must be non-null**
   (`TransferException` if missing) **and** its currency must equal
   `to.balance.currency` (`CurrencyMismatchException` if not).

## GraphQL surface

Mutation `transfer(fromAccountId, toAccountId, amount, convertedAmount,
categoryId, description)` → `Transfer` (`TransactionController.kt:189`).

Mutation `patchTransfer(id, fromAccountId, toAccountId, amount,
convertedAmount, categoryId, description, occurredAt)` → `Transfer`
(`TransactionController.kt:92`). See
[[Transaction Lifecycle]].

## Relationships

- `Transfer * ──> 1` [[Account]] as `from`, `* ──> 1` [[Account]] as `to`.
- Holds up to two [[Money]] values (`amount`, `convertedAmount`).
- Is-a [[Transaction]].

## Open questions

- **Pre-T6 rows.** T6 is enforced in the domain only, with no DB `CHECK`.
  A self-transfer saved before it still loads, but every patch to it fails
  T6 on `commit()`, and deleting its account rewrites it as an [[Income]]
  on the deleted account. Decided 2026-10-19: if any database holds such
  rows, a migration removes them; existing databases are not yet checked.
- The `convertedAmount` is still trusted input beyond sign — no sanity check
  that it is plausible relative to `amount` (no rate bounds). Open. See
  [[Currency]] open questions.
- Deleting a cross-currency transfer restores each account in its own
  currency (test `deleteTransaction_existingTransferCrossCurrency_restoresBalances`), which is
  correct only because the original `convertedAmount` is stored. Confirms why
  invariant 4 requires persisting it.
