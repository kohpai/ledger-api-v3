---
type: overview
status: draft
updated: 2026-12-13
tags: [domain, overview]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/
  - src/main/resources/graphql/schema.graphqls
  - src/main/resources/db/migration/
---

# Domain Model Overview

A personal, multi-currency expense ledger. A user keeps money in named
**accounts** and records money movements as **transactions**. Each transaction
is one of three kinds — [[Expense]], [[Income]], [[Transfer]]. An account's
balance is derived: its latest [[Balance Check]] (a counted balance) plus
the transactions after it. Transactions carry a [[Category]] for later
reporting. Every user sees only their own data.

## The concepts

| Concept | Kind | One-line role |
|---|---|---|
| [[Account]] | Entity (aggregate root) | Holds money in one [[Currency]]; money enters and leaves it |
| [[Balance Check]] | Entity | A counted balance of an account at a time; the first is the opening balance |
| [[Money]] | Value object | An amount + a currency; arithmetic refuses to mix currencies |
| [[Currency]] | Value object (enum) | The four supported currencies: USD, THB, EUR, JPY |
| [[Transaction]] | Entity (abstract aggregate root) | A recorded money movement at a time |
| [[Expense]] | Entity | Money leaves one account |
| [[Income]] | Entity | Money enters one account |
| [[Transfer]] | Entity | Money leaves one account and enters another, possibly converting currency |
| [[Category]] | Entity (aggregate root) | A user-defined label for transactions; every user gets a default set |
| [[App User]] | Entity (aggregate root) | The tenant. Owns all accounts, categories, transactions |

Every entity is its own aggregate root; [[Expense]], [[Income]] and
[[Transfer]] are kinds of the [[Transaction]] root. The author draws an
aggregate boundary only around one that spans more than one class, and none
does today. [[App User]] owns the other roots by reference, not by
containment.

## The shape of it

```
App User 1 ──< owns >── Account        (0..*)
          ──< owns >── Category        (0..*)
          ──< owns >── Transaction     (0..*)

Account 1 ──< has >── Balance Check    (1..*)

Transaction (abstract)
├── Expense   ── from ──> Account
├── Income    ── to   ──> Account
└── Transfer  ── from ──> Account
             ── to   ──> Account
             ── convertedAmount? : Money   (cross-currency only)

Transaction ── category ──> Category   (defaults to "Other")
Account.balance : Money   (derived: latest check + flow after it)
Transaction.amount : Money
```

## Key mechanics

- **Derived balances** — no operation writes a balance. Recording,
  patching or deleting a transaction changes the sums; `patchAccount`
  records a [[Balance Check]]. See [[Transaction Lifecycle]].
- **[[Multi-Currency Transfer]]** — same-currency transfers must *not* supply
  a converted amount; cross-currency transfers *must*.
- **[[Tenant Isolation]]** — Postgres Row-Level Security scopes every query to
  the current [[App User]]. The application never writes `WHERE user_id = ?`.
- **Overdraft is allowed** — `withdraw` past zero yields a negative balance;
  no exception. See [[Account]].

## Bounded context

There is one bounded context today: the ledger itself. Two modules express
it, each holding its aggregates together with their repositories:

- `domain/` — [[Account]], [[Balance Check]], [[Money]], [[Currency]],
  their repositories (`BalanceCheckRepository` computes balances).
- `domain/transaction/` — the [[Transaction]] hierarchy, [[Category]],
  their repositories, and the `AccountDeletion` and `CategoryDeletion`
  domain services.

`domain/transaction/` depends on `domain/`, never the reverse. A
behaviour that spans both, like deleting an account with history, lives
in `domain/transaction/` to keep that one-way.

Entities hold domain behaviour only. Repositories (Spring Data interfaces,
plus fragments with native SQL) own loading, row mapping and the balance
sums.
`application/` ([[App User]], RLS wiring) and `graphql/` (controllers, API
errors) are the surrounding layers, not the model.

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
