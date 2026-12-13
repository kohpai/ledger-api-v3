---
type: concept
status: draft
updated: 2026-12-13
tags: [concept, reporting, envisioned, not-implemented]
sources:
  - author's original model (deleted from raw/ 2026-12-13)
  - conversation 2026-12-13 (kept as roadmap)
---

# Reporting

> [!important] Envisioned, not implemented
> Nothing in the codebase does reporting today. This page records the
> author's original intent, kept as roadmap though it is not in the
> drawio (2026-12-13).
> Promote to a real design when the feature is picked up.

## Intent

- **Totals by [[Category]]** — total expense *or* income for a category
  within a given time frame.
  - Time frame is a number of days; can also be expressed by week or by date.
  - Optionally scoped to a single [[Account]] as well.
- **Transfer accounting rule** — a [[Transfer]] is counted as **neither
  expense nor income** in a report...
  - ...**except** when the report is scoped to a specific [[Account]]: then
    that transfer's leg for that account counts toward the account's expense
    (the `from` side) or income (the `to` side).
- **Drill-down** — a report can be expanded down to the individual
  [[Transaction]] level.
- **"What-if"** — modify a report's inputs and see an alternative present
  where the spending / receiving would have changed.

## Auto-record (related)

- Automatically record expenses (and income?) by pulling from **banking
  APIs**. Integration concern; would feed the same [[Transaction]] model.

## Open design questions

- Read model / projection over [[Transaction]], or computed on the fly?
- Where does the time-frame timezone come from? (The existing
  `TransactionFilter` already carries a `// TODO: use geolocation` note in
  `TransactionController.kt`.)
- "What-if" implies a scenario/derived-report concept — new aggregate?

See [[Open Questions]] and [[Domain Model Overview]] roadmap.
