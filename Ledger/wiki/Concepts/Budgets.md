---
type: concept
status: draft
updated: 2026-12-13
tags: [concept, budgets, envisioned, not-implemented]
sources:
  - author's original model (deleted from raw/ 2026-12-13)
  - conversation 2026-12-13 (kept as roadmap)
---

# Budgets

> [!important] Envisioned, not implemented
> No budget concept exists in the codebase. This page holds the author's
> original one-line intent, kept as roadmap though it is not in the
> drawio (2026-12-13).

## Intent

- **Daily, weekly, and monthly budgets.**

That is all the intent says. Everything below is open.

## Open design questions

- What is a budget scoped to — a [[Category]], an [[Account]], the whole
  ledger, or any combination?
- Is a budget a limit on **expense** only, or net (expense − income)?
- Fixed calendar periods (this week / this month) or rolling windows?
- Does exceeding a budget do anything (warn, block a [[Transaction]]), or is
  it purely a [[Reporting]] overlay?
- One [[Currency]] per budget, matching the scoped account(s)?

Likely a new aggregate. Revisit when the feature is designed.
