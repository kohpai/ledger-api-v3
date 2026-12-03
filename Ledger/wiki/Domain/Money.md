---
type: value-object
status: draft
updated: 2026-12-04
tags: [domain, money, value-object]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/Money.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/MoneyTest.kt
  - src/main/resources/db/migration/V8__round_sub_minor_unit_amounts.sql
  - conversation 2026-10-24 (reject sub-minor-unit amounts)
---

# Money

## Definition

An amount of money in a specific [[Currency]]. The core value object of the
model: [[Account]] balances, [[Balance Check]] counts and [[Transaction]]
amounts are all `Money`.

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
| `amount` | `BigDecimal` | Exact decimal, at most [[Currency]]`.minorUnits` places (M2). Convenience constructors accept `Int` and `Double`; a `Double` converts via `BigDecimal.valueOf`, keeping its decimal form. |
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
- **No amount finer than the currency's minor unit** (M2). The constructor
  throws `SubMinorUnitAmountException` (`BAD_REQUEST` /
  `SUB_MINOR_UNIT_AMOUNT`) when `amount`, trailing zeros stripped, has
  more places than `currency.minorUnits`: `0.005 THB` and `0.5 JPY` are
  rejected, `1.0000 JPY` is fine. Sums and differences of valid values
  stay valid. See [[Invariants#Amounts]].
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

> [!warning] Model vs code
> Money.drawio has no `minorUnits` on Currency and no M2.
> [[Model vs Code]] N20.

## Notes

- No rounding: an amount past the minor unit is rejected, never rounded.
  `NUMERIC(19, 4)` in the DB is wider than any minor unit.
- Hibernate loads a stored `Money` through the JPA no-arg constructor,
  which skips the check. `V8__round_sub_minor_unit_amounts.sql` rounded
  the amounts stored before M2 (half-even; a transaction amount that
  would round to zero keeps one minor unit), so every row loads valid.
- No positivity constraint. `Money(-5, USD)` is a valid value and is how
  negative balances are representable. Transaction amounts are checked
  separately (T7/T5 in [[Invariants#Amounts]]).

## Rationale

- **Reject, don't round** (author's decision, 2026-10-24). Silently
  rounding would record an amount the user never entered. The client
  rounds; the server refuses what it can't store faithfully.
- **On `Money`, not at the API boundary.** The invariant belongs to the
  value object, so every caller is covered. Rejected: validating only
  `MoneyInput`, which would have left stored sub-minor data untouched
  at the cost of a `Money` that could hold an impossible amount.
- **Stored rows were rounded** rather than left: otherwise the next
  `plus` / `minus` on a legacy balance like `29989.995 THB` would throw.

## Relationships

- Composed of one [[Currency]].
- Embedded in [[Balance Check]] (`balance`) and [[Transaction]] (`amount`,
  and `convertedAmount` on [[Transfer]]). An [[Account]]'s balance is a
  `Money` computed on read.
