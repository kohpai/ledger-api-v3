---
type: concept
status: draft
updated: 2026-09-02
tags: [concept, model-vs-code, findings]
sources:
  - src/main/kotlin/org/forestware/expenseledger/
---

# Model vs Code

Places where the domain model *as designed* and the code *as written* do not
line up, plus the slot for comparing against the human's own hand-written
model.

Buckets: **Divergence** (code and intended model disagree, or code is
internally inconsistent), **Gap** (a rule that ought to exist is missing),
**Impedance** (model and persistence meet awkwardly but correctly).

## Divergences

| # | Where | Model expectation | Code reality | Status |
|---|---|---|---|---|
| D1 | [[Transaction Lifecycle]] / [[0003-rollback-deletes-the-transaction]] | Roll back returns a transaction to UNCOMMITTED; the record persists | `TransactionController.rollBack` `save`s then `delete`s the row — no audit trail of the reversal | **Resolved 2026-09-02** — intentional. Personal ledger, no audit-trail need yet. [[0003-rollback-deletes-the-transaction]] accepted. |
| D2a | [[Money]] | Value object equality consistent with hashing | `equals` scale-insensitive (`compareTo`), **no `hashCode`** → contract broken (identity hash) | **Fix planned** — add `hashCode` normalising scale: `Objects.hash(amount.stripTrailingZeros(), currency)`. Naive `Objects.hash(amount, currency)` would be wrong (BigDecimal hash folds in scale). |
| D2b | [[Account]] | Entity equality consistent with hashing | `equals` on `id`+`name`+`_balance`, **no `hashCode`** | **Open** — do not use `id` (null pre-persist, mutates on save). Entity pattern: `hashCode` from stable natural key (`name`). Low real risk today (no `Set<Entity>` mappings). See [[Account]] open questions. |
| D3 | [[Tenant Isolation]] | (naming) | RLS policy on `transaction` is called `expense_isolation` though it governs all types | Open — cosmetic. |

## Gaps

| # | Where | Missing rule | Status |
|---|---|---|---|
| G1 | [[Invariants#Planned — decided, not yet enforced]] | No check that a [[Transaction]] `amount` is positive. `Money(-100, USD)` builds a valid expense. | **Decided 2026-09-02, impl pending** — [[0006-transaction-amounts-must-be-positive]] (rules A1/A2). Constraint on transaction amounts, *not* on `Money` (balances need negatives). |
| G2 | [[Transfer]] | No check that `from != to` on a [[Transfer]]. | **Confirmed 2026-09-02, impl pending** — invariant S1, add `require(from != to)` to `Transfer.init` + test. |
| G3 | [[Multi-Currency Transfer]] | `convertedAmount` is not sanity-checked against `amount` (no rate bounds). | Open. |
| G4 | [[Account]] / [[Category]] | `deleteAccount` / `deleteCategory` do bare `deleteById`; behavior when [[Transaction]]s still reference the row is untested (FK is `NO ACTION`). | Open. |
| G5 | [[App User]] | No user-deletion / erasure path. | Open. |

## Impedance

| # | Where | Note |
|---|---|---|
| I1 | [[Category]] | Domain default `DefaultCategories.NONE` is transient (null id); runtime resolves the persisted per-user "None" row **by name string**. Works, but the two representations only meet via `"None"`. |
| I2 | [[Transaction]] | `committed_at` has DB default `CURRENT_TIMESTAMP`, but the domain always sets it in `commit()`. The default is dead code on the domain path. |
| I3 | [[Tenant Isolation]] | `RlsAspect` silently no-ops (`?: return`) if the `AppUser` is missing. **Recommendation (2026-09-02):** fail fast — `?: throw IllegalStateException(...)`. The RLS policies use `current_setting(...)` *without* `missing_ok`, so a skipped `SET LOCAL` makes the next query throw a raw Postgres error (500), not return empty. `CreateAppUserFilter` guarantees the user exists before any `@Transactional` method, so the branch is dead defensive code. Confirm no pre-provision transactional path, then change. |

## Comparison against the author's hand-written model

Source: `raw/domain-model-original.md` (two draw.io diagrams — a class diagram
and an ER diagram — plus a Features list). Compared 2026-09-02.

**Headline:** the *domain shape* agrees almost perfectly. The divergences are
all persistence / infrastructure choices made during implementation, plus a
large slice of the original's **Features** list (budgets, reporting, banking
import) that was never built and is absent from this wiki.

### Agreements (original ≡ code ≡ wiki)

| Concept | Notes |
|---|---|
| [[Money]] = `amount: BigDecimal` + `currency: Currency` | Identical. |
| [[Account]] = `name`, `balance`, `deposit(Money)`, `withdraw(Money)` | Identical. Original does not mention overdraft either way. |
| One currency per [[Account]]; a [[Transaction]]'s amount must match the account currency | Original states these as diagram notes; code enforces as C2–C6 ([[Invariants]]). |
| [[Transaction]] abstract, `id`, `amount: Money`, `committedAt`, `commit()`, `rollBack()` | Matches (see M1 for the one field difference). |
| [[Expense]] `from`, [[Income]] `to`, [[Transfer]] `from` + `to` + `convertedAmount: Money?` | Identical class structure. |
| Cross-currency transfer semantics: `convertedAmount` in the `to` account's currency | Original diagram note == code invariants C6–C8, == [[Multi-Currency Transfer]]. |
| Transaction ─"of"→ [[Category]] (one category per transaction) | Matches `@ManyToOne category`. |
| Multi-tenant data: `user_id` on `account` / `category` / `expense` / `income` / `transfer`, all FK → `app_user` | ER diagram matches the tables exactly. |
| Cross-currency transfer is in scope; balance auto-adjusts on record | Feature list ✓, implemented ✓. |

### Divergences (original vs code — code won, or drifted)

| # | Topic | Original model | Code / this wiki | Verdict |
|---|---|---|---|---|
| M1 | Committed state | Two fields: **`isCommitted: Boolean`** *and* `committedAt: Instant` | One nullable `_committedAt: Instant?` — `null` means uncommitted; no boolean | Code collapsed them. Equivalent information, simpler. Wiki documents the code form ([[Transaction]]). No action unless the boolean is wanted back for readability. |
| M2 | Transaction persistence | ER diagram shows **three separate tables** `expense`, `income`, `transfer`, each with its own columns | **Single `transaction` table** + `type` discriminator + CHECK constraints (`@Inheritance(SINGLE_TABLE)`) | Real architectural change. [[0001-single-table-inheritance-for-transactions]] was written as "inferred accepted" — **now known to differ from the original design**. Confirm this was deliberate, not drift. |
| M3 | [[Category]] attribute | Class diagram: `value: String`. ER diagram: `name`. | `name` | Original is internally inconsistent; code picked `name`. Wiki follows code. Trivial — noting for completeness. |
| M4 | Rolled-back transactions | Original implies the row **persists** (`isCommitted` flips to false); "Remove transaction" is a *separate* listed feature | `rollBack` reverses balances **and deletes the row**; no separate remove | Already resolved as intentional — [[0003-rollback-deletes-the-transaction]]. But note it merges two operations the original kept distinct (uncommit vs. remove). |
| M5 | Currency set | Original: `currency: Currency`, no enumeration — open-ended | Closed enum `USD, THB, EUR, JPY` | Implementation narrowed it. See [[Currency]] open questions. Likely fine; confirm the four are the intended set. |
| M6 | [[App User]] richness | ER: `app_user` has only `id` | Class has `providerUserId` (OIDC `sub`) + `isInitialized` | Additions for auth + the category-seeding flow. Not in the original because auth was out of its scope. |

### In the original only — not in code, not in this wiki

These are **intended domain features** the author sketched that were never
built. Captured now as stubs so the wiki holds the whole intended model, each
clearly marked *envisioned, not implemented*.

| # | Feature | New / affected page |
|---|---|---|
| O1 | **Budgets** — daily, weekly, monthly | [[Budgets]] (stub) |
| O2 | **Reporting** — totals by [[Category]] over a time frame (day/week/date), optionally scoped to an [[Account]]; drill-down to transaction level; **"what-if"** re-projection | [[Reporting]] (stub) |
| O3 | **Transfer accounting rule** — a [[Transfer]] counts as neither expense nor income **unless** a specific [[Account]] is named in the report, in which case that transfer's leg counts toward that account's expense or income | [[Reporting]] (stub) — important semantic rule, record it before it is lost |
| O4 | **Auto-record** expenses (and income?) via **banking APIs** | [[Reporting]] / integration backlog — noted in [[Open Questions]] |
| O5 | **"Remove transaction"** as a first-class operation distinct from roll back | [[Open Questions]] — see M4 |
| O6 | **Recent transactions** surfaced on a landing page (UX) | Out of scope for the domain wiki; noted here only. |

### In code / this wiki only — not in the original

Implementation-layer additions the original diagrams did not anticipate:

- **Single-table inheritance** + `type` discriminator + `chk_*` CHECK
  constraints (see M2).
- **Row-Level Security** for [[Tenant Isolation]] — the original ER implies
  ordinary `user_id` filtering, nothing about RLS policies, the `RlsAspect`,
  the insert trigger, or the non-superuser test role.
  ([[0002-row-level-security-for-tenant-isolation]].)
- **`DefaultCategories`** seed set + the **`None`** sentinel + the
  `initializeUser` flow ([[Category]], [[App User]]).
- The entire **GraphQL layer** — Relay-style connections, `TransactionFilter`,
  sorting, `ErrorCode` taxonomy.
- `Money` operator overloads and scale-insensitive equality ([[Money]] D2a).

### Actions from this comparison

1. **M2** — get the author's call: was single-table a deliberate switch from
   the ER diagram's three tables? Update [[0001-single-table-inheritance-for-transactions]]
   accordingly (currently updated to *note* the discrepancy).
2. **O1/O2/O3** — [[Budgets]] and [[Reporting]] stubs created; flesh out when
   those features get designed. O3 is a real rule worth not losing.
3. **M5** — confirm the four-currency set is intentional and closed.
4. **M1** — decide whether `isCommitted` is worth reintroducing as a derived
   accessor for readability (cheap: `val isCommitted get() = committedAt != null`).
