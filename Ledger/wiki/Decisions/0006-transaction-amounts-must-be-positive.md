---
type: decision
decision: 6
outcome: accepted
status: reviewed
updated: 2026-09-25
tags: [decision, transaction, money, validation]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transfer.kt
  - conversation 2026-09-02
---

# 0006 — Transaction amounts must be positive

**Outcome:** accepted 2026-09-02. **Implemented 2026-09-25** — also enforced
on edit, see [[0007-editing-reverses-and-reapplies]].

## Context

Nothing currently rejects a non-positive [[Money]] amount on a
[[Transaction]]. `Expense(Money(-100, USD), acct)` constructs successfully and
would *increase* the account balance on `commit()`. Gap **G1** in
[[Model vs Code]].

The obvious fix — make [[Money]] reject negative amounts in its constructor —
**does not work**, because [[0005-overdraft-allowed-negative-balances]]
requires an [[Account]] balance to be able to hold a negative `Money`. So
`Money` must stay sign-agnostic.

## Decision

The positivity rule lives at **transaction construction**, not on the `Money`
value object.

- `amount` must be **strictly greater than zero** on [[Expense]], [[Income]],
  and [[Transfer]]. Enforced in the abstract `Transaction` `init {}` block,
  alongside nothing today but conceptually next to the subclass currency
  checks.
- `convertedAmount`, when present on a [[Transfer]], must also be `> 0`.
  Enforced in `Transfer.init` (where the other converted-amount checks
  already are).
- Violation throws a domain exception in the style of
  `CurrencyMismatchException` — proposed name `NonPositiveAmountException`
  (subclass of `TransactionException`, or standalone). Surface it through the
  GraphQL error mapper as `BAD_REQUEST`.

`Money` itself keeps allowing any sign (needed for balances).

## Consequences

- Adds [[Invariants]] rule **A1** (transaction `amount > 0`) and **A2**
  (`Transfer.convertedAmount > 0` when present).
- [[Account]] balances remain unconstrained in sign — unchanged.
- Input from GraphQL (`MoneyInput`) is validated at the domain boundary, not
  duplicated in the controller.

## Implementation checklist (TDD)

- [x] Failing test: `Expense` with zero / negative amount throws.
- [x] Failing test: `Income` with zero / negative amount throws.
- [x] Failing test: `Transfer` with zero / negative `amount` throws.
- [x] Failing test: `Transfer` with zero / negative `convertedAmount` throws.
- [x] `NonPositiveAmountException` (subclass of `TransactionException`) →
      `BAD_REQUEST` / `NON_POSITIVE_AMOUNT` in `ControllerAdviser`.
- [x] Check via `requirePositive` in `Transaction` (property initializer) and
      `Transfer.requireValid` for `convertedAmount`.
- [x] Update [[Invariants]], flip this ADR's checklist, drop G1 from
      [[Model vs Code]].

## Alternatives considered

- **Constrain `Money`** — rejected, breaks overdraft
  ([[0005-overdraft-allowed-negative-balances]]).
- **Validate only in the GraphQL controllers** — rejected, puts a domain rule
  outside the domain and misses any non-GraphQL caller.
