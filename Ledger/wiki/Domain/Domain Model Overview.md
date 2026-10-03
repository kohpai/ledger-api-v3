---
type: overview
status: draft
updated: 2026-10-04
tags: [domain, overview]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/
  - src/main/resources/graphql/schema.graphqls
  - src/main/resources/db/migration/
---

# Domain Model Overview

A personal, multi-currency expense ledger. A user keeps money in named
**accounts** and records money movements as **transactions**. Each transaction
is one of three kinds — [[Expense]], [[Income]], [[Transfer]] — applied to
balances when recorded and reversed when deleted. Transactions carry a
[[Category]] for later reporting. Every user sees only their own data.

## The concepts

| Concept | Kind | One-line role |
|---|---|---|
| [[Account]] | Entity (aggregate root) | Holds a balance in one [[Currency]]; money enters and leaves it |
| [[Money]] | Value object | An amount + a currency; arithmetic refuses to mix currencies |
| [[Currency]] | Value object (enum) | The four supported currencies: USD, THB, EUR, JPY |
| [[Transaction]] | Entity (abstract aggregate root) | A recorded, reversible money movement |
| [[Expense]] | Entity | Money leaves one account |
| [[Income]] | Entity | Money enters one account |
| [[Transfer]] | Entity | Money leaves one account and enters another, possibly converting currency |
| [[Category]] | Entity | A user-defined label for transactions; every user gets a default set |
| [[App User]] | Entity | The tenant. Owns all accounts, categories, transactions |

## The shape of it

```
App User 1 ──< owns >── Account        (0..*)
          ──< owns >── Category        (0..*)
          ──< owns >── Transaction     (0..*)

Transaction (abstract)
├── Expense   ── from ──> Account
├── Income    ── to   ──> Account
└── Transfer  ── from ──> Account
             ── to   ──> Account
             ── convertedAmount? : Money   (cross-currency only)

Transaction ── category ──> Category   (defaults to "None")
Account.balance : Money
Transaction.amount : Money
```

## Key mechanics

- **[[Transaction Lifecycle]]** — constructing a transaction applies it
  to balances; `reverse()` undoes it before the row is deleted.
  There is no unapplied state ([[0008-transactions-apply-on-record]]).
- **[[Multi-Currency Transfer]]** — same-currency transfers must *not* supply
  a converted amount; cross-currency transfers *must*.
- **[[Tenant Isolation]]** — Postgres Row-Level Security scopes every query to
  the current [[App User]]. The application never writes `WHERE user_id = ?`.
- **Overdraft is allowed** — `withdraw` past zero yields a negative balance;
  no exception. See [[0005-overdraft-allowed-negative-balances]].

## Bounded context

There is one bounded context today: the ledger itself. Two packages express
it:

- `domain/` — pure model, no Spring, no persistence logic beyond JPA
  annotations ([[Account]], [[Money]], [[Currency]]).
- `domain/transaction/` — the [[Transaction]] hierarchy and [[Category]].

`application/` ([[App User]], RLS wiring) and `graphql/` (controllers) are the
surrounding layers, not the model.

## Roadmap

Done (per the deleted `TODO.md`, commit 23670f0): initialize account, deposit,
withdraw, record transactions, categories on transactions, dynamic categories,
transfer between accounts (incl. cross-currency).

Not yet built, but part of the author's original model
(`raw/domain-model-original.md`):

- **[[Reporting]]** — totals by [[Category]] over a time frame, account
  scoping, drill-down, and a "what-if" re-projection. Includes the rule that a
  [[Transfer]] counts as neither expense nor income unless the report is
  account-scoped.
- **[[Budgets]]** — daily / weekly / monthly.
- **Auto-record** transactions from banking APIs.
- ~~**Remove transaction** as an operation distinct from roll back~~ —
  rollback is now `deleteTransaction` ([[Model vs Code]] M4).
- **Complex transactions** (multi-leg) — from the old `TODO.md`, not in the
  original diagrams.

All consolidated in [[Open Questions]]. The comparison against the original is
in [[Model vs Code]].

## Open questions

- Is "complex transaction" a new aggregate or a composite of the existing
  three? Undecided.
- Reporting: read model over [[Transaction]], or a separate projection?
- Is [[App User]] the aggregate root over everything, or are [[Account]] and
  [[Transaction]] independent roots that merely share a tenant? Current code
  treats them as independent; [[Tenant Isolation]] is enforced at the DB, not
  the model.
