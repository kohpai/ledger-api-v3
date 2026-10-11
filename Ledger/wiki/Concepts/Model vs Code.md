---
type: concept
status: draft
updated: 2026-10-12
tags: [concept, model-vs-code, findings]
sources:
  - src/main/kotlin/org/forestware/expenseledger/
---

# Model vs Code

Places where the domain model *as designed* and the code *as written* do not
line up, plus comparisons against the human's own hand-written models.

Buckets: **Divergence** (code and intended model disagree, or code is
internally inconsistent), **Gap** (a rule that ought to exist is missing),
**Impedance** (model and persistence meet awkwardly but correctly).

## Divergences

| # | Where | Model expectation | Code reality | Status |
|---|---|---|---|---|
| D2a | [[Money]] | Value object equality consistent with hashing | `equals` scale-insensitive (`compareTo`), **no `hashCode`** → contract broken (identity hash) | **Fix planned** — add `hashCode` normalising scale: `Objects.hash(amount.stripTrailingZeros(), currency)`. Naive `Objects.hash(amount, currency)` would be wrong (BigDecimal hash folds in scale). |
| D2b | [[Account]] | Entity equality consistent with hashing | `equals` on `id`+`name`+`_balance`, **no `hashCode`** | **Open** — do not use `id` (null pre-persist, mutates on save). Entity pattern: `hashCode` from stable natural key (`name`). Low real risk today (no `Set<Entity>` mappings). See [[Account]] open questions. |
| D3 | [[Tenant Isolation]] | (naming) | RLS policy on `transaction` is called `expense_isolation` though it governs all types | Open — cosmetic. |

## Gaps

| # | Where | Missing rule | Status |
|---|---|---|---|
| G2 | [[Transfer]] | No check that `from != to` on a [[Transfer]]. | **Confirmed 2026-09-02, impl pending** — invariant S1, add `require(from != to)` to `Transfer.init` + test. |
| G3 | [[Multi-Currency Transfer]] | `convertedAmount` is not sanity-checked against `amount` (no rate bounds). | Open. |
| G4 | [[Account]] / [[Category]] | `deleteAccount` / `deleteCategory` do bare `deleteById`; behavior when [[Transaction]]s still reference the row is untested (FK is `NO ACTION`). | Open. |
| G5 | [[App User]] | No user-deletion / erasure path. | Open. |

## Impedance

| # | Where | Note |
|---|---|---|
| I1 | [[Category]] | Domain default `DefaultCategories.NONE` is transient (null id); runtime resolves the persisted per-user "None" row **by name string**. Works, but the two representations only meet via `"None"`. |
| I2 | [[Transaction]] | `occurred_at` has DB default `CURRENT_TIMESTAMP`, but the domain always sets it on construction. The default is dead code on the domain path. |
| I3 | [[Tenant Isolation]] | `RlsAspect` silently no-ops (`?: return`) if the `AppUser` is missing. **Recommendation (2026-09-02):** fail fast — `?: throw IllegalStateException(...)`. The RLS policies use `current_setting(...)` *without* `missing_ok`, so a skipped `SET LOCAL` makes the next query throw a raw Postgres error (500), not return empty. `CreateAppUserFilter` guarantees the user exists before any `@Transactional` method, so the branch is dead defensive code. Confirm no pre-provision transactional path, then change. |

## Comparison against the author's current model

Source: `raw/domain-model.md` + `raw/domain-models/{Transaction,AppUser,Money}.drawio`
(layers: Classes, Invariants, Code). Compared 2026-10-12.

**Headline:** classes, invariants T1–T5/T7/T8 and the `commit()` /
`reverse()` pseudo-code match the code. What remains is numbering, rules
the model leaves unstated, and one planned rule (T6).

### Agreements (model ≡ code ≡ wiki)

| Model | Wiki / code |
|---|---|
| Money class, Currency enum (USD, THB, EUR, JPY) | [[Money]], [[Currency]] |
| Account, Category, Transaction → Expense / Income / Transfer, `convertedAmount: Money?` | Identical structure |
| M1, T1–T5, T7, T8 | C1–C8, A1, A2, no sufficient-funds check — see numbering map below |
| `commit()` / `reverse()` pseudo-code with `snapshot` | `Transaction.kt` `commit` / `reverse` |
| Lifecycle text + commit/reverse table | [[Transaction Lifecycle]]. L3/L5/L7 are deliberately not numbered in the model: the pseudo-code states them. |
| Account / Category names unique per user | DB `UNIQUE (name, user_id)` |
| AppUser T1 "a user sees and changes only their own data" | [[Tenant Isolation]] |

### Numbering map

The model and [[Invariants]] number the same rules differently, and the
model's T1 is used twice.

| Model | Wiki |
|---|---|
| M1 | C1 |
| T1 (Transaction diagram) | C2 |
| T2 | C3 |
| T3 | C4 |
| T4 | C5 + C6 |
| T5 (three rules in one box) | C7 + C8 + A2 |
| T6 | S1 (planned) |
| T7 | A1 |
| T8 | "No sufficient-funds check" (deliberately absent) |
| T1 (AppUser diagram) | Tenant T1 |
| (unnumbered) name uniqueness | Uniqueness section |

### Divergences (model vs code)

| # | Topic | Model | Code | Verdict |
|---|---|---|---|---|
| N1 | T6 `from != to` | Stated as an invariant | Not enforced (G2) | Code lags; rule is decided. Mark T6 as planned in the model, or implement G2. |
| N2 | Lifecycle state diagram | `create → Pending`; edits only from `Committed` | A loaded transaction starts `Committed` (`@PostLoad`); editing a `Pending` one just assigns; repeated edits stay `Edited` | Diagram omits the load entry and the `Pending`/`Edited` self-edits. |
| N3 | Transaction → Category | Association, no multiplicity | Exactly one, defaults to "None"; DB `category_id` is nullable | State `1` and the default; consider `NOT NULL`. |

### Gaps (not in the model)

| # | Missing rule / clarification | Related |
|---|---|---|
| N4 | Numbering: T1 collides between the Transaction and AppUser diagrams (and with wiki Tenant T1); name uniqueness has no number. Suggest one prefix per model (M, T, U). | numbering map |
| N5 | T4's second sentence repeats part of T5; T5 holds three rules. Split so each is citable. | C5–C8, A2 |
| N6 | `providerUserId` is unique. | [[App User]] |
| N7 | W1 — concurrent balance changes never lose an update. Belongs beside AppUser T1 as a system rule. | [[Invariants#Concurrency]] |
| N8 | A transaction's accounts and category belong to the transaction's user. Holds only because RLS hides other rows; no constraint. | [[Tenant Isolation]] |
| N9 | Every initialised user has the default categories, including "None". | [[Category]], I1 |
| N10 | Deleting a referenced Account / Category (and "None"): forbid, cascade, or reassign? | G4 |
| N11 | "owns" arrows are dashed (dependency). Composition? I.e. does deleting a user delete their data? | G5 |
| N12 | Money is sign-agnostic (T7/T8 depend on it) and equality ignores scale. | [[Money]], D2a |
| N13 | AppUser diagram repeats Transaction's attributes; the copy can drift. Show the class name only. | — |

### Actions from this comparison

1. Author: fix N4/N5 numbering; then decide whether the wiki adopts the
   model's numbers in [[Invariants]].
2. Author: decide N10 and N11 (both behaviours are undefined in code too).
3. Author: add the unstated rules N6–N9, N12 if they are intended.
4. Code: implement G2 (N1).

## Comparison against the author's original model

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
| [[Transaction]] abstract, `id`, `amount: Money` | Matches. The original's `committedAt` / `commit()` / `rollBack()` were replaced — see M1. |
| [[Expense]] `from`, [[Income]] `to`, [[Transfer]] `from` + `to` + `convertedAmount: Money?` | Identical class structure. |
| Cross-currency transfer semantics: `convertedAmount` in the `to` account's currency | Original diagram note == code invariants C6–C8, == [[Multi-Currency Transfer]]. |
| Transaction ─"of"→ [[Category]] (one category per transaction) | Matches `@ManyToOne category`. |
| Multi-tenant data: `user_id` on `account` / `category` / `expense` / `income` / `transfer`, all FK → `app_user` | ER diagram matches the tables exactly. |
| Cross-currency transfer is in scope; balance auto-adjusts on record | Feature list ✓, implemented ✓. |

### Divergences (original vs code — code won, or drifted)

| # | Topic | Original model | Code / this wiki | Verdict |
|---|---|---|---|---|
| M1 | Committed state | Two fields: **`isCommitted: Boolean`** *and* `committedAt: Instant` | In-memory `committed` flag (`@Transient`, set on load); `occurredAt: Instant` | Resolved — `committed` is in-memory only (see [[Transaction Lifecycle#Rationale]]). |
| M2 | Transaction persistence | ER diagram shows **three separate tables** `expense`, `income`, `transfer`, each with its own columns | **Single `transaction` table** + `type` discriminator + CHECK constraints (`@Inheritance(SINGLE_TABLE)`) | Real architectural change. Reasoning on [[Transaction]] is inferred from code. Confirm this was deliberate, not drift. `AccountRepository.lockByTransactionId` relies on it. |
| M3 | [[Category]] attribute | Class diagram: `value: String`. ER diagram: `name`. | `name` | Original is internally inconsistent; code picked `name`. Wiki follows code. Trivial — noting for completeness. |
| M4 | Rolled-back transactions | Original implies the row **persists** (`isCommitted` flips to false); "Remove transaction" is a *separate* listed feature | `deleteTransaction` reverses balances **and deletes the row**; no "uncommit" | Resolved — intentional, see [[Transaction Lifecycle#Rationale]]. |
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
| O5 | **"Remove transaction"** as a first-class operation distinct from roll back | Resolved — `deleteTransaction` is that operation (see M4) |
| O6 | **Recent transactions** surfaced on a landing page (UX) | Out of scope for the domain wiki; noted here only. |

### In code / this wiki only — not in the original

Implementation-layer additions the original diagrams did not anticipate:

- **Single-table inheritance** + `type` discriminator + `chk_*` CHECK
  constraints (see M2).
- **Row-Level Security** for [[Tenant Isolation]] — the original ER implies
  ordinary `user_id` filtering, nothing about RLS policies, the `RlsAspect`,
  the insert trigger, or the non-superuser test role.
  (Reasoning: [[Tenant Isolation#Rationale]].)
- **`DefaultCategories`** seed set + the **`None`** sentinel + the
  `initializeUser` flow ([[Category]], [[App User]]).
- The entire **GraphQL layer** — Relay-style connections, `TransactionFilter`,
  sorting, `ErrorCode` taxonomy.
- `Money` operator overloads and scale-insensitive equality ([[Money]] D2a).

### Actions from this comparison

1. **M2** — get the author's call: was single-table a deliberate switch from
   the ER diagram's three tables? Update [[Transaction]] accordingly.
2. **O1/O2/O3** — [[Budgets]] and [[Reporting]] stubs created; flesh out when
   those features get designed. O3 is a real rule worth not losing.
3. **M5** — confirm the four-currency set is intentional and closed.
