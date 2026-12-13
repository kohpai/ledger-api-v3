---
name: review-domain-model
description: >-
  Check that the author's domain model in
  `Ledger/raw/domain-models.drawio` still holds after a design change,
  record any discrepancy in the wiki, and ask the user whether to hear
  them. Use it as the last step of `write-code`, and whenever the user asks
  "does the model still hold", "check the drawio", or "review the domain
  model" after code changed.
---

# Review the domain model

Follows `Ledger/_schema.md` (Compare, Flag divergence).
`Ledger/raw/domain-models.drawio` is the author's intended model; the code
is what the system does.

## 1. Scope

From the task's commits, list the domain concepts whose structure,
behaviour, relationships or invariants changed. Renames, tests, infra and
refactors that keep the model's shape don't count. If the list is empty,
stop and say nothing.

## 2. Read the governing pages

`Ledger/raw/domain-models.drawio` has one page (`<diagram>`) per area,
each with classes, invariants and pseudo-code. It is too large to read
whole: extract the pages' labels and edges (e.g. with a short Python
script) and read only the pages that mention the concepts' class names.
Never edit `raw/`.

## 3. Compare

For each changed concept, check the diagram against the new code:
attributes, relationships and cardinality, numbered invariants, and
pseudo-code. A rule the pseudo-code or a note states clearly counts as
modelled; don't ask to number it. Skip discrepancies already in
[[Model vs Code]], including those marked omitted or deferred. If the
change resolves a row there, update its status.

## 4. Record

For each new discrepancy, add the `> [!warning] Model vs code` callout on
the owning page and a row under "Comparison against the author's current
model" in [[Model vs Code]], with a proposed reconciliation. Append a
`compare` entry to [[log]] and commit it as a `:memo:` commit.

## 5. Report

- None found: one line saying the model still holds.
- Some found: say how many, that they're in [[Model vs Code]], and ask
  whether the user wants them now. Don't list them unless asked.
