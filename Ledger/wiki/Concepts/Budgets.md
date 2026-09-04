---
type: concept
status: draft
updated: 2026-09-02
tags: [concept, budgets, envisioned, not-implemented]
sources:
  - raw/domain-model-original.md (Features → Recording)
---

# Budgets

> [!important] Envisioned, not implemented
> No budget concept exists in the codebase. This page holds the author's
> original one-line intent so it is on the map.

## Intent (from the original model)

- **Daily, weekly, and monthly budgets.**

That is all the original says. Everything below is open.

## Open design questions

- What is a budget scoped to — a [[Category]], an [[Account]], the whole
  ledger, or any combination?
- Is a budget a limit on **expense** only, or net (expense − income)?
- Fixed calendar periods (this week / this month) or rolling windows?
- Does exceeding a budget do anything (warn, block a [[Transaction]]), or is
  it purely a [[Reporting]] overlay?
- One [[Currency]] per budget, matching the scoped account(s)?

Likely a new aggregate. Revisit when the feature is designed.
