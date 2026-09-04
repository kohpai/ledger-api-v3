---
type: decision
decision: 4
outcome: accepted
status: draft
updated: 2026-09-02
tags: [decision, money, value-object, persistence]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/Money.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/Account.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transfer.kt
---

# 0004 — Money as an embeddable value object

**Outcome:** accepted (inferred from code).

## Context

Amounts appear on [[Account]] (`balance`) and [[Transaction]] (`amount`, plus
`convertedAmount` on [[Transfer]]). An amount is meaningless without its
[[Currency]], and mixing currencies silently is the biggest hazard in the
domain.

## Decision

Model amount+currency as a single immutable [[Money]] `data class`, JPA
`@Embeddable`. Owners map it with `@AttributeOverrides` to name the columns
(`balance`/`currency`, `amount`/`currency`, `converted_amount`/
`converted_currency`). `+` and `-` operators enforce currency equality and
throw `CurrencyMismatchException` otherwise.

## Consequences

- Currency safety is centralised: one place defines "you cannot add USD to
  THB", and every balance mutation inherits it.
- No `money` table, no joins — the amount lives inline in each owning row.
- Two known rough edges (see [[Model vs Code]] D2):
  - `equals` compares amounts with `compareTo` (scale-insensitive) but the
    arithmetic keeps `BigDecimal` scale; no `hashCode`.
  - No positivity or rounding policy on the value object itself.

## Alternatives considered

- **Separate `amount: BigDecimal` + `currency: Currency` fields on each
  entity.** Rejected — duplicates the currency-guard logic and invites bare
  `BigDecimal` arithmetic.
- **A full money library (e.g. Joda-Money / Moneta).** Heavier; the closed
  four-currency enum and simple needs do not justify it yet.
