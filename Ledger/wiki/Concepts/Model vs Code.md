---
type: concept
status: draft
updated: 2026-12-13
tags: [concept, model-vs-code, findings]
sources:
  - src/main/resources/db/migration/V15__require_transaction_category.sql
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
| D2b | [[Account]] | Entity equality consistent with hashing | `equals` on `id`+`name`+`currency`, **no `hashCode`** | **Open** — do not use `id` (null pre-persist, mutates on save) or `name` (changes on rename); no field is stable. Low real risk today (no `Set<Entity>` mappings). See [[Account]] open questions. |
| D3 | [[Tenant Isolation]] | (naming) | RLS policy on `transaction` is called `expense_isolation` though it governs all types | Open — cosmetic. |

## Gaps

| # | Where | Missing rule | Status |
|---|---|---|---|
| G2 | [[Transfer]] | No check that `from != to` on a [[Transfer]]. | **Resolved 2026-10-19:** `Transfer.requireValid()` rejects it with `TransferException`, on create and on patch (T4). |
| G3 | [[Multi-Currency Transfer]] | `convertedAmount` is not sanity-checked against `amount` (no rate bounds). | Open. |
| G4 | [[Account]] / [[Category]] | Deleting an account / category still referenced by [[Transaction]]s. | **Resolved 2026-10-18:** `deleteAccount` deletes the account's expenses and incomes and rewrites its transfers as one-sided on the other account (L8, [[Account#Deletion]]); `deleteCategory` moves its transactions to "Other", and "Other" can't be deleted (C1, [[Category#Deletion]]). Not in the drawio model yet (N10, N15). |
| G5 | [[App User]] | No user-deletion / erasure path. | **Decided 2026-10-12:** deleting a user deletes all their data. Mechanism and implementation pending. |

## Impedance

| # | Where | Note |
|---|---|---|
| I1 | [[Category]] | Domain default `DefaultCategories.OTHER` is transient (null id); runtime resolves the persisted per-user "Other" row **by name string**. Works, but the two representations only meet via `"Other"`. |
| I2 | [[Transaction]] | `occurred_at` has DB default `CURRENT_TIMESTAMP`, but the domain always sets it on construction. The default is dead code on the domain path. |
| I3 | [[Tenant Isolation]] | `RlsAspect` silently no-ops (`?: return`) if the `AppUser` is missing. **Recommendation (2026-09-02):** fail fast — `?: throw IllegalStateException(...)`. The RLS policies use `current_setting(...)` *without* `missing_ok`, so a skipped `SET LOCAL` makes the next query throw a raw Postgres error (500), not return empty. `CreateAppUserFilter` guarantees the user exists before any `@Transactional` method, so the branch is dead defensive code. Confirm no pre-provision transactional path, then change. |

## Comparison against the author's current model

Source: `raw/domain-models.drawio` (pages Transaction, Money, AppUser,
AccountBalances), the author's source of truth since 2026-12-13, replacing
`raw/domain-models/*.drawio`; plus `raw/domain-models.md` for the
lifecycle text. Compared 2026-10-12, rechecked 2026-12-13.

**Headline:** the drawio, revised again on 2026-12-13, renumbers the
Transaction invariants T1–T9 (one rule each), numbers A2–A4, draws
ownership as composition, and adds `withoutAccount`, `CategoryDeletion`,
`minorUnits` and the "Other" default. Resolved: N4–N6, N11, N13, N15,
N18, N22, N25, N26. Still open: the lifecycle text (the author fixes it
later), two new findings (N27 Transaction ◆ Category, N28 the converted
amount's currency lost in the split), B3's tie rule and B4, M2, C1–C3, L8
and the unstated rules. [[Invariants]] uses the model's numbering.

### Agreements (model ≡ code ≡ wiki)

| Model | Wiki / code |
|---|---|
| Money class, Currency enum USD(2), THB(2), EUR(2), JPY(0) with `minorUnits` | [[Money]], [[Currency]] |
| Account, Category, Transaction → Expense / Income / Transfer, `convertedAmount: Money?` | Identical structure |
| M1, T1–T9, A1–A4, B1 | Same numbers in [[Invariants]] (renumbered 2026-12-13) |
| Transaction → Category `* → 1`, default `category = Other` | `Transaction.category` defaults to "Other" |
| `withoutAccount(Account): Transaction?` and its pseudo-code per subclass | `Expense.kt`, `Income.kt`, `Transfer.kt`, verbatim |
| `CategoryDeletion.delete(Category)`: not "Other", then move its transactions to "Other" | `CategoryDeletion.kt` (C1) |
| AppUser ◆── Account, Category, Transaction (composition) | Deleting a user deletes their data (G5, decided) |
| Account `name`, `currency`; balance = latest BalanceCheck + transactions since (note) | [[Account]], [[Balance Check]] |
| BalanceCheck `balance`, `at`; Account ◆1 ── 1..* BalanceCheck | [[Balance Check]]; checks cascade with their account; `1..*` is B2 |
| `AccountBalances.of(Account[]): Money[]`, implemented by `BalanceCheckRepository` through `findBalances` → `AccountBalance(accountId, currency, amount)`; `of`'s pseudo-code | `AccountBalances.kt`, `BalanceCheckRepository.kt`, verbatim |
| `AccountDeletion.delete(Account): Unit` and its pseudo-code | `AccountDeletion.kt`, verbatim; `AccountController` loads the account (N25) |
| A3 / A4 Account / Category names unique per user, ignoring case | DB unique index on `(lower(name), user_id)` |
| A1 "a user sees and changes only their own data" | [[Tenant Isolation]] |

### Divergences (model vs code)

| # | Topic | Model | Code | Verdict |
|---|---|---|---|---|
| N2 | Lifecycle state diagram *(superseded by N24, 2026-12-04)* | `create → Pending`; edits only from `Committed` | A loaded transaction starts `Committed` (`@PostLoad`); editing a `Pending` one just assigns; repeated edits stay `Edited` | Fix drafted 2026-10-18 (load entry, self-edits, in-memory note); author to copy into the model. |
| N3 | Transaction → Category | `* → 1`, `category = Other` | Defaults to "Other"; `category_id NOT NULL` (V15) | **Resolved 2026-12-13:** the model states the default; V15 moved uncategorised rows to their user's "Other" and made the column `NOT NULL`. |
| N19 | Changing a category or description *(superseded by N24, 2026-12-04)* | `Committed → Edited : set amount / category / description / convertedAmount`; each takes a snapshot (`raw/domain-models.md`) | Setting `category` or `description` takes no snapshot and leaves a committed transaction committed: neither moves money (2026-10-19). `occurredAt` behaves the same; the model doesn't list it as an edit | Drop `category` and `description` from the edit transition and add a `Committed → Committed : set category, description, occurredAt` self-loop. No operation to add: all three are plain properties (2026-12-04). |
| N14 | `commit()` validation *(superseded by N24, 2026-12-04)* | Pseudo-code goes straight to `snapshot?.reverseImpl()`; class box has no validation method | `commit()` first calls abstract `requireValid()` (T2–T5), because accounts are settable and the rules span fields (2026-10-18) | Add `requireValid()` to the Transaction class box and as `commit()`'s first step after the `committed` check. |
| N22 | Account balance | Both diagrams' Account box: `balance: Money`, `deposit(Money)`, `withdraw(Money)`; T1 "an account accepts deposits and withdrawals only in its own currency" | Account holds `name` and `currency` only; the balance is derived on read from its latest [[Balance Check]] plus the flow after it (author's decision, 2026-12-04). No operation adds or removes money; V13 dropped the column | **Resolved 2026-12-13:** the Account box holds `name` and `currency`, T1 is gone, and the derived balance is a note beside `findBalances`. |
| N24 | Transaction lifecycle | Transaction and subclass boxes (both diagrams) have `commit()`, `reverse()`, `commitImpl()`, `reverseImpl()`; the Code layer has their pseudo-code; `raw/domain-models.md` describes snapshots and the Pending / Committed / Edited states | None of these exist: a transaction writes no balance, so saving, patching or deleting the row is the whole lifecycle. Boxes have `requireValid()` (T2–T6, run at construction and after a patch) and `withoutAccount()` (N15) | **Mostly resolved 2026-12-13:** the drawio's boxes and Code layer no longer have commit / reverse, the `*Impl` methods or their pseudo-code. Open: `raw/domain-models.md` still describes snapshots and the Pending / Committed / Edited states (the author fixes them later), and the boxes lack `requireValid()`. Resolves N2, N14, N19 once the text goes. |
| N25 | `AccountDeletion` signature | `delete(Account): Unit` | `delete(account: Account)`; `AccountController` loads it, so an unknown or foreign id is `ResourceNotFoundException` | **Resolved 2026-12-13:** the code follows the model: the service works on domain objects, as `withoutAccount(Account)` does. ~~Code took `delete(accountId: Long)` and loaded the account itself.~~ |
| N27 | Transaction → Category ownership | Filled diamond at Category: a category is composed of its transactions, so deleting it would delete them | A transaction only references its category; deleting one moves its transactions to "Other" (C1), which `CategoryDeletion` beside it draws | Draw a plain association `* → 1` (keeping `category = Other`). Composition belongs to AppUser, which the AppUser page already draws. |

### Gaps (not in the model)

| # | Missing rule / clarification | Related |
|---|---|---|
| N4 | ~~Account / Category name uniqueness has no number and doesn't say it ignores case.~~ **Resolved 2026-12-13:** A3, A4. | [[Invariants#Uniqueness (DB-level)]] |
| N5 | ~~T4's second sentence repeats part of T5; T5 holds three rules.~~ **Resolved 2026-12-13:** one rule per number, T1–T9; but see N28. | [[Invariants]] |
| N6 | ~~`providerUserId` is unique.~~ **Resolved 2026-12-13:** A2. | [[App User]] |
| N7 | ~~W1 — concurrent balance changes never lose an update.~~ **Resolved 2026-12-04:** no balance is written, so there is nothing to lose; W1 is gone. | [[Invariants#Concurrency]] |
| N8 | A transaction's accounts and category belong to the transaction's user. Holds only because RLS hides other rows; no constraint. | [[Tenant Isolation]] |
| N9 | Every initialised user has the default categories, including "Other". | [[Category]], I1 |
| N10 | Deleting a referenced Account / Category (and "Other"): **decided 2026-10-18:** L8 for accounts, C1 for categories. The model now draws both as pseudo-code and a note (2026-12-13) but numbers neither. Number them. | G4 |
| N11 | ~~"owns" arrows are dashed (dependency); draw as composition.~~ **Resolved 2026-12-13:** composition. | G5 |
| N12 | Money is sign-agnostic (T1/T9 depend on it) and equality ignores scale. | [[Money]], D2a |
| N15 | ~~`withoutAccount(account): Transaction?` is not in the Transaction boxes.~~ **Resolved 2026-12-13:** drawn with each subclass's pseudo-code. L8's number moves to N10. | [[Account#Deletion]], N10 |
| N16 | The Category class box has only `name`; the code adds `type: CategoryType` (ANY/EXPENSE/INCOME/TRANSFER, a picker hint), `requireDeletable()` ("Other" can't be deleted, C1, now a note on `CategoryDeletion`), and the rules that "Other" can't be renamed (C2) and is always ANY (C3), held by the `name` and `type` setters. Add `type` and `requireDeletable()` to the box and number C1–C3. | [[Category#Deletion]], [[Category#Patching]], N10 |
| N17 | *(Superseded by N22/N23, 2026-12-04: `correctBalance` is gone; a correction is a balance check.)* The Account box has only `deposit` / `withdraw`; the code adds `correctBalance(Money)`, which overwrites the balance in the account's currency without a transaction. Add it, and state that a balance is opening + history only until a correction. | [[Account#Patching]] |
| N18 | **Resolved 2026-12-13:** drawn as `AccountDeletion.delete(Account)` on the Transaction page; the code matches since N25. ~~Transaction.drawio has no domain services; the code deletes an account through `AccountDeletion` (in the transaction module), which runs L8 over the account's transactions. Draw it as a service beside the Account and Transaction boxes, using `withoutAccount`.~~ | [[Account#Deletion]], N15 |
| N20 | **Partly resolved 2026-12-13:** Currency has `minorUnits` (JPY 0, others 2). Open: the invariants stop at M1; the code adds M2: a Money amount has no more decimal places than its currency's minor unit (2026-10-24). Add M2 beside M1. | [[Money]], [[Currency]] |
| N21 | Account and Category names are trimmed and never blank (2026-10-24); neither diagram says so. Add it beside the uniqueness note and number it. | [[Invariants#Names]], N4 |
| N23 | **Mostly resolved 2026-12-13:** the AccountBalances page draws `BalanceCheck(balance, at)`, Account ◆1 ── 1..* BalanceCheck (B2 by cardinality), B1 and the derivation note. Open: number the note B3 and say a transaction at a check's time is in the check ("since then" leaves the tie open); draw B4, a check's `expected` and `adjustment` computed on read (`ReconciledBalanceCheck`); show on the AppUser page that a user owns its checks (`balance_check.user_id`, RLS). | [[Balance Check]], [[Invariants#Balances]] |
| N26 | **Resolved 2026-12-13:** drawn as `CategoryDeletion.delete(Category)` with its rule as a note. ~~The Transaction page draws `AccountDeletion` but no `CategoryDeletion`; the code deletes a category through `CategoryDeletion.delete(Category): Unit` (in the transaction module), which runs C1 using `Category.requireDeletable()` and `CategoryRepository.findOther()` (2026-12-13). Draw it beside `AccountDeletion`.~~ | [[Category#Deletion]], N10, N16 |
| N28 | Splitting the old T4 dropped its second sentence: a cross-currency transfer's converted amount is in the `to` account's currency. T6 requires the converted amount but no rule says its currency. The code enforces it (`Transfer.requireValidConvertedAmount`, `CurrencyMismatchException`); the wiki calls it T10 until the model numbers it. Add it as T10. | [[Invariants#Currency consistency]], [[Multi-Currency Transfer]] |
| N13 | ~~AppUser diagram repeats Transaction's attributes; the copy can drift. Show the class name only.~~ **Resolved 2026-12-13:** it shows the class name only. | — |

### Actions from this comparison

1. Author: draw Transaction → Category as a plain association (N27); add
   the converted amount's currency as T10 (N28).
2. Author: number L8 and C1 (N10); draw N16 (`type`, C2, C3); add M2
   (N20).
3. Author: number B3 with its tie rule, draw B4 and the user's ownership
   of balance checks (N23); fix the lifecycle text in
   `raw/domain-models.md` and add `requireValid()` (N24).
4. Author: add the unstated rules N8, N9, N12, N21 if they are intended.
5. Code: implement user deletion (G5).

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
| One currency per [[Account]]; a [[Transaction]]'s amount must match the account currency | Original states these as diagram notes; code enforces as T1–T4 ([[Invariants]]). |
| [[Transaction]] abstract, `id`, `amount: Money` | Matches. The original's `committedAt` / `commit()` / `rollBack()` were replaced — see M1. |
| [[Expense]] `from`, [[Income]] `to`, [[Transfer]] `from` + `to` + `convertedAmount: Money?` | Identical class structure. |
| Cross-currency transfer semantics: `convertedAmount` in the `to` account's currency | Original diagram note == code invariants T4–T5, == [[Multi-Currency Transfer]]. |
| Transaction ─"of"→ [[Category]] (one category per transaction) | Matches `@ManyToOne category`. |
| Multi-tenant data: `user_id` on `account` / `category` / `expense` / `income` / `transfer`, all FK → `app_user` | ER diagram matches the tables exactly. |
| Cross-currency transfer is in scope; balance auto-adjusts on record | Feature list ✓, implemented ✓. |

### Divergences (original vs code — code won, or drifted)

| # | Topic | Original model | Code / this wiki | Verdict |
|---|---|---|---|---|
| M1 | Committed state | Two fields: **`isCommitted: Boolean`** *and* `committedAt: Instant` | In-memory `committed` flag (`@Transient`, set on load); `occurredAt: Instant` | Resolved — `committed` is in-memory only (see [[Transaction Lifecycle#Rationale]]). |
| M2 | Transaction persistence | ER diagram shows **three separate tables** `expense`, `income`, `transfer`, each with its own columns | **Single `transaction` table** + `type` discriminator + CHECK constraints (`@Inheritance(SINGLE_TABLE)`) | Resolved — deliberate: the polymorphic `transactions` query (see [[Transaction#Classification]]). |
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
- **`DefaultCategories`** seed set + the **`Other`** sentinel + the
  `initializeUser` flow ([[Category]], [[App User]]).
- The entire **GraphQL layer** — Relay-style connections, `TransactionFilter`,
  sorting, `ErrorCode` taxonomy.
- `Money` operator overloads and scale-insensitive equality ([[Money]] D2a).

### Actions from this comparison

1. **O1/O2/O3** — [[Budgets]] and [[Reporting]] stubs created; flesh out when
   those features get designed. O3 is a real rule worth not losing.
2. **M5** — confirm the four-currency set is intentional and closed.
