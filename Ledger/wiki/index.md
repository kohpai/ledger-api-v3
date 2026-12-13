---
type: index
status: authoritative
updated: 2026-12-13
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
| [[Model vs Code]] | Design ⇄ implementation gaps + compare vs the author's models |

## Domain

| Page | Kind | One-liner | Status |
|---|---|---|---|
| [[Account]] | entity / aggregate root | A named pot of money in one currency, owned by a user; Cash and Bank seeded on init | draft |
| [[Balance Check]] | entity | A counted balance at a time; balances derive from the latest one plus later transactions | draft |
| [[Money]] | value object | Amount + currency; refuses to mix currencies or go past the minor unit | draft |
| [[Currency]] | value object (enum) | The four supported currencies and their minor units | draft |
| [[Transaction]] | abstract entity | A recorded money movement at a time | draft |
| [[Expense]] | entity | Money leaves one account (`withdraw`) | draft |
| [[Income]] | entity | Money enters one account (`deposit`) | draft |
| [[Transfer]] | entity | Money moves between accounts, converting if needed | draft |
| [[Category]] | entity / aggregate root | Per-user, typed label on a transaction; default set seeded on init | draft |
| [[App User]] | entity / aggregate root | The tenant; owns all accounts, categories, transactions | draft |

## Concepts

| Page | One-liner | Status |
|---|---|---|
| [[Ubiquitous Language]] | Glossary; the words the domain uses | draft |
| [[Invariants]] | Consolidated list of rules the model guarantees | draft |
| [[Transaction Lifecycle]] | Recording, patching and deleting a transaction; why none writes a balance | draft |
| [[Multi-Currency Transfer]] | When a transfer must / must not carry a converted amount | draft |
| [[Tenant Isolation]] | How Postgres RLS scopes every query to one user | draft |
| [[Model vs Code]] | Where design and implementation diverge; compare vs the author's models | draft |
| [[Open Questions]] | Aggregated unknowns and roadmap gaps | draft |
| [[Reporting]] | Totals / drill-down / what-if — **envisioned, not implemented** | draft |
| [[Budgets]] | Daily / weekly / monthly budgets — **envisioned, not implemented** | draft |

## Raw sources (`raw/`, not agent-owned)

| Doc | What |
|---|---|
| `raw/domain-model.md` | The author's current model: overview, how to read the diagrams, snapshots, lifecycle. Embeds the three diagrams below. Compared 2026-10-12 in [[Model vs Code]]. |
| `raw/domain-models.drawio` | The author's source of truth since 2026-12-13: pages Transaction, Money, AppUser, AccountBalances (layers: Classes, Invariants, Code). Rechecked 2026-12-13 in [[Model vs Code]]. |
| `raw/domain-models/*.drawio` | Superseded per-diagram files (Transaction, AppUser, Money); SVG exports in `assets/`. |
| `raw/domain-model-original.md` | The author's original hand-written model — two draw.io diagrams + a Features list. Compared 2026-09-02 in [[Model vs Code]]. |

## Questions

| Page | One-liner | Status |
|---|---|---|
| [[Consistency Across Aggregates]] | When two aggregates must change together: dissolve, re-bound, event, or one transaction | draft |

## Not yet written (dangling links to fill)

_None._
