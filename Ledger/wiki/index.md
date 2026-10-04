---
type: index
status: authoritative
updated: 2026-10-05
tags: [index]
---

# index

Catalog of every page in `wiki/`. The agent reads this first when answering a
query, then drills into the linked pages. Updated on every ingest. Raw source
documents live in `raw/` (not listed here).

## Start here

| Page | What |
|---|---|
| [[README]] | What this vault is (for humans) |
| [[_schema]] | Conventions and workflows for the agent |
| [[Domain Model Overview]] | The big picture — read this first |
| [[log]] | Chronological record of vault activity |
| [[Model vs Code]] | Design ⇄ implementation gaps + compare vs the author's original model |

## Domain

| Page | Kind | One-liner | Status |
|---|---|---|---|
| [[Account]] | entity / aggregate root | A named pot of money in one currency, owned by a user | draft |
| [[Money]] | value object | Amount + currency; arithmetic refuses to mix currencies | draft |
| [[Currency]] | value object (enum) | The four supported currencies: USD, THB, EUR, JPY | draft |
| [[Transaction]] | abstract entity | A recorded, reversible money movement | draft |
| [[Expense]] | entity | Money leaves one account (`withdraw`) | draft |
| [[Income]] | entity | Money enters one account (`deposit`) | draft |
| [[Transfer]] | entity | Money moves between accounts, converting if needed | draft |
| [[Category]] | entity | Per-user label on a transaction; default set seeded on init | draft |
| [[App User]] | entity | The tenant; owns all accounts, categories, transactions | draft |

## Concepts

| Page | One-liner | Status |
|---|---|---|
| [[Ubiquitous Language]] | Glossary; the words the domain uses | draft |
| [[Invariants]] | Consolidated list of rules the model guarantees | draft |
| [[Transaction Lifecycle]] | How recording and deleting a transaction touch balances | draft |
| [[Multi-Currency Transfer]] | When a transfer must / must not carry a converted amount | draft |
| [[Tenant Isolation]] | How Postgres RLS scopes every query to one user | draft |
| [[Model vs Code]] | Where design and implementation diverge; compare vs the author's original model | draft |
| [[Open Questions]] | Aggregated unknowns and roadmap gaps | draft |
| [[Reporting]] | Totals / drill-down / what-if — **envisioned, not implemented** | draft |
| [[Budgets]] | Daily / weekly / monthly budgets — **envisioned, not implemented** | draft |

## Decisions

| Page | Outcome |
|---|---|
| [[0001-single-table-inheritance-for-transactions]] | accepted |
| [[0002-row-level-security-for-tenant-isolation]] | accepted |
| [[0003-rollback-deletes-the-transaction]] | accepted (2026-09-02) |
| [[0004-money-as-embeddable-value-object]] | accepted |
| [[0005-overdraft-allowed-negative-balances]] | accepted |
| [[0006-transaction-amounts-must-be-positive]] | accepted (2026-09-02) — implemented 2026-09-25 |
| [[0007-editing-reverses-and-reapplies]] | proposed (2026-09-25) — implemented 2026-10-04; `amend` superseded by 0009 |
| [[0008-transactions-apply-on-record]] | proposed (2026-10-04) — implemented; partly superseded by 0009 |
| [[0009-explicit-commit-with-settable-fields]] | accepted (2026-10-05) — implemented |

## Raw sources (`raw/`, not agent-owned)

| Doc | What |
|---|---|
| `raw/domain-model-original.md` | The author's original hand-written model — two draw.io diagrams + a Features list. Compared 2026-09-02 in [[Model vs Code]]. |

## Questions

_None filed yet._ Answers worth keeping land in `wiki/Questions/` — see the
**Query** workflow in [[_schema]].

## Not yet written (dangling links to fill)

- Aggregates — a page pinning down what the aggregate boundaries actually are
  (currently discussed inline in [[Domain Model Overview]] and [[App User]]).
