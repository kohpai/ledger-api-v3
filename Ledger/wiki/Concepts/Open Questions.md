---
type: concept
status: draft
updated: 2026-10-05
tags: [concept, open-questions, roadmap]
---

# Open Questions

Aggregated from the individual pages. Resolve by answering here (or in a
decision record under `Decisions/`) and then trimming the source page's own
"Open questions" section.

## From the compare against the original model (2026-09-02)

Full analysis in [[Model vs Code]]. Needing an author call:

- **M2 — single-table vs 3 tables.** The original ER diagram had separate
  `expense` / `income` / `transfer` tables; code uses single-table
  inheritance. Deliberate switch, or drift? — [[0001-single-table-inheritance-for-transactions]]
- **M5 — currency set.** Original left `Currency` open-ended; code fixed it to
  `USD, THB, EUR, JPY`. Confirm that closed set is intended.
- ~~**M1 — `isCommitted`.**~~ Moot — `committed` is in-memory only since
  [[0009-explicit-commit-with-settable-fields]].
- **O5 — "Remove transaction"** — answered by
  [[0008-transactions-apply-on-record]]: there is only `deleteTransaction`
  (reverse + delete). An "uncommit but keep" operation is not wanted.
- **O4 — banking-API auto-record.** Integration backlog; feeds the same
  [[Transaction]] model.

## Resolved / decided (2026-09-02)

- **Rolled-back transactions are deleted** → intentional, accepted.
  [[0003-rollback-deletes-the-transaction]].
- **Non-positive transaction amounts** → will be rejected at transaction
  construction (not on [[Money]]). [[0006-transaction-amounts-must-be-positive]]
  — implemented (A1/A2 in [[Invariants]]).
- **Self-transfer** (`from == to`) → will be rejected in `Transfer.init`
  (invariant S1) — implementation pending.
- **`RlsAspect` silent no-op** → recommendation: fail fast. See
  [[Model vs Code]] I3 — pending author confirmation there is no
  pre-provision `@Transactional` path.
- **`Money.hashCode`** → will be added, normalising `BigDecimal` scale to
  match the scale-insensitive `equals`. [[Model vs Code]] D2a.

## Model shape

- Is [[App User]] the aggregate root over the whole ledger, or just a tenant
  tag? Code treats [[Account]] and [[Transaction]] as independent roots that
  share a DB-enforced `user_id`. — [[Domain Model Overview]], [[App User]]
- Should tenant isolation stay a DB concern ([[Tenant Isolation]]) or move
  into an explicit per-user `Ledger` aggregate?

## Transactions

- **"Complex transactions"** (old roadmap): new [[Transaction]] subclass, or a
  composite? Undecided. — [[Domain Model Overview]]
- `convertedAmount` is not sanity-checked against `amount` (no rate bounds). —
  [[Multi-Currency Transfer]]
- _(decided — see Resolved above: non-positive amounts, self-transfer.)_

## Accounts & balances

- Should overdraft be bounded (zero floor / per-account limit)? —
  [[0005-overdraft-allowed-negative-balances]]
- Deleting an [[Account]] / [[Category]] still referenced by transactions is
  untested (FK `NO ACTION`). — [[Model vs Code]] G4
- No account "type" concept (cash / bank / credit).

## Currency

- No per-currency precision (JPY stored `NUMERIC(19,4)` like the rest). —
  [[Currency]]
- If the model ever computed conversions itself, where would rates come from?

## Users

- No user-deletion / erasure path. — [[App User]]

## Reporting & budgets  (envisioned, not built)

- [[Reporting]] — read model over [[Transaction]] or a separate projection?
  Timezone for time frames? "What-if" as a scenario aggregate? The
  transfer-exclusion rule (O3) is captured on the page.
- [[Budgets]] — scope (category / account / ledger), limit vs net, fixed vs
  rolling periods, and whether exceeding one does anything.

## Consistency nits

- [[Account]] `equals` without `hashCode` — entity-pattern fix (natural key),
  low priority. `Money` side is decided (D2a). — [[Model vs Code]] D2b
- RLS policy on `transaction` is misnamed `expense_isolation`. — [[Model vs Code]] D3
