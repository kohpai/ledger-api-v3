---
type: value-object
status: draft
updated: 2026-10-12
tags: [domain, money, value-object]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/Money.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/MoneyTest.kt
---

# Money

## Definition

An amount of money in a specific [[Currency]]. The core value object of the
model: [[Account]] balances and [[Transaction]] amounts are all `Money`.

## Classification

Value object. Immutable `data class`. No identity — two `Money` values are
interchangeable if amount and currency are equal. Persisted with `@Embeddable`
into the owning row; owners name the columns with `@AttributeOverrides`.

**Why a value object:** an amount means nothing without its currency, and
mixing currencies is the biggest hazard in the domain. One type puts the
currency guard in one place, and every balance change inherits it. Separate
`amount` + `currency` fields would duplicate the guard and invite bare
`BigDecimal` arithmetic. A money library (Joda-Money, Moneta) is more than a
closed four-currency set needs.

## State

| Field | Type | Notes |
|---|---|---|
| `amount` | `BigDecimal` | Exact decimal. Convenience constructors accept `Int` and `Double`. |
| `currency` | [[Currency]] | Stored as `EnumType.STRING`. |

## Behavior

| Operation | Guarantee |
|---|---|
| `plus(other: Money)` | Returns a new `Money`. Throws `CurrencyMismatchException` if currencies differ. |
| `minus(other: Money)` | Same, for subtraction. Result may be negative. |
| `toString()` | `"<amount><CURRENCY>"`, e.g. `100USD`. |

## Invariants

- **Arithmetic never crosses currencies.** `plus` / `minus` on mismatched
  currencies throw `CurrencyMismatchException`. This is the single most
  repeated rule in the model — see [[Invariants#Currency consistency]].
- Equality is **scale-insensitive**: `equals` compares `amount` with
  `BigDecimal.compareTo`, so `Money(1.0, USD) == Money(1.00, USD)`.

> [!warning] Model vs code — fix planned (2026-09-02)
> `equals` is scale-insensitive (`compareTo`, so `1.0 == 1.00`) but `plus` /
> `minus` preserve `BigDecimal` scale, and there is **no `hashCode`
> override** — the `equals`/`hashCode` contract is currently broken. `Money`
> is used as an embedded field, not a hash key, so nothing has hit it yet.
> Agreed fix: add `hashCode` that normalises scale —
> `Objects.hash(amount.stripTrailingZeros(), currency)`. A naive
> `Objects.hash(amount, currency)` would be wrong because `BigDecimal.hashCode`
> folds in scale. [[Model vs Code]] D2a.

## Notes

- No rounding policy and no minor-unit awareness. `NUMERIC(19, 4)` in the DB
  gives 4 decimal places of storage precision; the model itself imposes
  nothing.
- No positivity constraint. `Money(-5, USD)` is a valid value and is how
  negative balances are representable. Transaction amounts are checked
  separately (T7/T5 in [[Invariants#Amounts]]).

## Relationships

- Composed of one [[Currency]].
- Embedded in [[Account]] (`balance`) and [[Transaction]] (`amount`,
  and `convertedAmount` on [[Transfer]]).
