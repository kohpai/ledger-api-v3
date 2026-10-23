---
type: value-object
status: draft
updated: 2026-10-24
tags: [domain, currency, value-object]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/Money.kt
  - src/main/resources/graphql/schema.graphqls
  - conversation 2026-10-24 (reject sub-minor-unit amounts)
---

# Currency

## Definition

The unit a [[Money]] amount is denominated in. A closed enum — the system
supports exactly four currencies.

## Values

`USD`, `THB`, `EUR`, `JPY` (declared in `Money.kt:8`, mirrored verbatim in the
GraphQL schema and the `Currency` enum type).

Each carries `minorUnits`, the places after the decimal point in its
smallest unit: `JPY` 0, the others 2. [[Money]] rejects an amount finer
than that (M2). `V8__round_sub_minor_unit_amounts.sql` mirrors the table
in SQL.

## Classification

Value object, modelled as a Kotlin `enum class`. Stored as `EnumType.STRING`
in every table that holds money (`currency`, `converted_currency`).

## Invariants

- The set is closed. Adding a currency means editing the enum *and* the
  GraphQL schema — they must stay in lockstep.
- No exchange-rate data lives in the model. Currency conversion on a
  [[Transfer]] is supplied by the caller as an explicit `convertedAmount`;
  the model never looks up a rate. See [[Multi-Currency Transfer]].
- Adding a currency also means giving it `minorUnits`.

## Open questions

- Where would rates come from if the model ever computed conversions itself
  (external feed, user input, stored table)? Undecided.
