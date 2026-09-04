---
type: decision
decision: 1
outcome: accepted
status: draft
updated: 2026-09-02
tags: [decision, transaction, persistence]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/Transaction.kt
  - src/main/resources/db/migration/V1__init.sql
  - raw/domain-model-original.md (ER diagram)
---

# 0001 — Single-table inheritance for transactions

**Outcome:** accepted (inferred from code; **not** recorded elsewhere, and it
**differs from the original ER diagram** — see Context).

## Context

[[Expense]], [[Income]], and [[Transfer]] share most state (`amount`,
`category`, `committedAt`, lifecycle) and differ mainly in which [[Account]]
references they hold and how `execute()` / `undo()` move money. They need to
be queried polymorphically (the `transactions` GraphQL query returns a mixed
list, filterable by `type`).

> [!warning] Diverges from the original design
> The author's original ER diagram (`raw/domain-model-original.md`) shows
> **three separate tables** — `expense`, `income`, `transfer` — each with its
> own columns, i.e. table-per-class. The implementation instead uses one
> `transaction` table with a `type` discriminator. Whether this was a
> deliberate switch or drift is **unconfirmed** (divergence M2 in
> [[Model vs Code]]). If deliberate, fold the reasoning in below and drop this
> callout; if not, this ADR is the place to decide.

## Decision

Model them as an abstract [[Transaction]] with JPA
`InheritanceType.SINGLE_TABLE` and a `type` string discriminator
(`EXPENSE` / `INCOME` / `TRANSFER`). One `transaction` table holds all three.
Subclass-specific columns (`from_account_id`, `to_account_id`,
`converted_amount`, `converted_currency`) are nullable and guarded by CHECK
constraints per `type`.

## Consequences

- Polymorphic queries are trivial and fast (no joins). QueryDSL predicates
  cast via `tx.as(QExpense::class.java)` to filter by account
  (`TransactionController.kt:207`).
- The table has columns that are meaningless for some rows; integrity relies
  on the `chk_expense_*` / `chk_income_*` / `chk_transfer_*` CHECK
  constraints rather than the schema shape.
- Adding a new transaction kind = new discriminator value + new nullable
  columns + new CHECKs, all in the one table.

## Alternatives considered

- **Joined inheritance** — cleaner schema, but joins on every polymorphic
  read and more migration ceremony. Not chosen.
- **Table-per-class** — no shared identity sequence, awkward polymorphic
  queries. Not chosen.
- **No inheritance, a single `Transaction` with a `kind` field and optional
  refs** — loses the `execute()` / `undo()` polymorphism that keeps the
  lifecycle logic per-kind. Not chosen.
