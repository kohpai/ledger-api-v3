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
line up, plus the comparison against the author's model
(`raw/domain-models.drawio`).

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
| G4 | [[Account]] / [[Category]] | Deleting an account / category still referenced by [[Transaction]]s. | **Resolved 2026-10-18:** `deleteAccount` deletes the account's expenses and incomes and rewrites its transfers as one-sided on the other account (L8, [[Account#Deletion]]); `deleteCategory` moves its transactions to "Other", and "Other" can't be deleted (C3, [[Category#Deletion]]). Not in the drawio model yet (N10, N15). |
| G5 | [[App User]] | No user-deletion / erasure path. | **Decided 2026-10-12:** deleting a user deletes all their data. Mechanism and implementation pending. |

## Impedance

| # | Where | Note |
|---|---|---|
| I1 | [[Category]] | Domain default `DefaultCategories.OTHER` is transient (null id); runtime resolves the persisted per-user "Other" row **by name string**. Works, but the two representations only meet via `"Other"`. |
| I2 | [[Transaction]] | `occurred_at` has DB default `CURRENT_TIMESTAMP`, but the domain always sets it on construction. The default is dead code on the domain path. |
| I3 | [[Tenant Isolation]] | `RlsAspect` silently no-ops (`?: return`) if the `AppUser` is missing. **Recommendation (2026-09-02):** fail fast — `?: throw IllegalStateException(...)`. The RLS policies use `current_setting(...)` *without* `missing_ok`, so a skipped `SET LOCAL` makes the next query throw a raw Postgres error (500), not return empty. `CreateAppUserFilter` guarantees the user exists before any `@Transactional` method, so the branch is dead defensive code. Confirm no pre-provision transactional path, then change. |

## Comparison against the author's model

Source: `raw/domain-models.drawio` (pages Transaction, Money, AppUser,
AccountBalances), the author's only source of truth since 2026-12-13.
Compared 2026-10-12, rechecked 2026-12-13.

**Headline:** the drawio, revised on 2026-12-13, numbers T1–T10 and
A1–A4, draws ownership as composition, and adds `withoutAccount`, both
deletion services, `requireValid()`, `minorUnits`, M2, Category's `type`
and C1–C2, and the "Other" default. Nothing open but what the author
deferred (N9, N23) or omitted by choice (N8, N12, N21). [[Invariants]] uses the model's numbering.

### Agreements (model ≡ code ≡ wiki)

| Model | Wiki / code |
|---|---|
| Money class, Currency enum USD(2), THB(2), EUR(2), JPY(0) with `minorUnits` | [[Money]], [[Currency]] |
| Account, Category, Transaction → Expense / Income / Transfer, `convertedAmount: Money?` | Identical structure |
| M1, T1–T10, A1–A4, B1 | Same numbers in [[Invariants]] (renumbered 2026-12-13) |
| Transaction → Category `* → 1`, default `category = Other` | `Transaction.category` defaults to "Other" |
| `withoutAccount(Account): Transaction?` and its pseudo-code per subclass | `Expense.kt`, `Income.kt`, `Transfer.kt`, verbatim |
| `CategoryDeletion.delete(Category)`: not "Other", then move its transactions to "Other" | `CategoryDeletion.kt` (C3) |
| Category `type: CategoryType` (ANY / EXPENSE / INCOME / TRANSFER), `requireDeletable()`; C1 "Other" can't be renamed, C2 "Other" is always ANY | `Category.kt`: the `name` / `type` setters and `requireDeletable()` throw `ProtectedCategoryException` for "Other" |
| M2 no more decimal places than the currency's `minorUnits` | `Money` init |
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
| N3 | Transaction → Category | `* → 1`, `category = Other` | Defaults to "Other"; `category_id NOT NULL` (V15) | **Resolved 2026-12-13:** the model states the default; V15 moved uncategorised rows to their user's "Other" and made the column `NOT NULL`. |
| N22 | Account balance | Both diagrams' Account box: `balance: Money`, `deposit(Money)`, `withdraw(Money)`; T1 "an account accepts deposits and withdrawals only in its own currency" | Account holds `name` and `currency` only; the balance is derived on read from its latest [[Balance Check]] plus the flow after it (author's decision, 2026-12-04). No operation adds or removes money; V13 dropped the column | **Resolved 2026-12-13:** the Account box holds `name` and `currency`, T1 is gone, and the derived balance is a note beside `findBalances`. |
| N24 | Transaction lifecycle | Transaction boxes have no validation method | No state machine: a transaction writes no balance, so saving, patching or deleting the row is the whole lifecycle. Subclasses implement `requireValid()` (T2–T9), run at construction and after a patch | **Resolved 2026-12-13:** the drawio has no commit / reverse, snapshots or Pending / Committed / Edited states, and draws `requireValid()` on Transaction and each subclass, linked to the rules it checks: T2 (Expense), T3 (Income), T4–T9 (Transfer), as in the code. |
| N25 | `AccountDeletion` signature | `delete(Account): Unit` | `delete(account: Account)`; `AccountController` loads it, so an unknown or foreign id is `ResourceNotFoundException` | **Resolved 2026-12-13:** the code follows the model: the service works on domain objects, as `withoutAccount(Account)` does. ~~Code took `delete(accountId: Long)` and loaded the account itself.~~ |
| N27 | Transaction → Category ownership | Filled diamond at Category: a category is composed of its transactions, so deleting it would delete them | A transaction only references its category; deleting one moves its transactions to "Other" (C1), which `CategoryDeletion` beside it draws | **Resolved 2026-12-13:** drawn as a plain association `* → 1`, `category = Other`. |

### Gaps (not in the model)

| # | Missing rule / clarification | Related |
|---|---|---|
| N4 | ~~Account / Category name uniqueness has no number and doesn't say it ignores case.~~ **Resolved 2026-12-13:** A3, A4. | [[Invariants#Uniqueness (DB-level)]] |
| N5 | ~~T4's second sentence repeats part of T5; T5 holds three rules.~~ **Resolved 2026-12-13:** one rule per number, T1–T10. | [[Invariants]] |
| N6 | ~~`providerUserId` is unique.~~ **Resolved 2026-12-13:** A2. | [[App User]] |
| N7 | ~~W1 — concurrent balance changes never lose an update.~~ **Resolved 2026-12-04:** no balance is written, so there is nothing to lose; W1 is gone. | [[Invariants#Concurrency]] |
| N8 | A transaction's accounts and category belong to the transaction's user. Holds only because RLS hides other rows; no constraint. **Omitted from the model (author, 2026-12-13);** the wiki keeps it. | [[Tenant Isolation]] |
| N9 | Every initialised user has the default categories, including "Other". **Deferred:** the author will add it later (2026-12-13). | [[Category]], I1 |
| N10 | Deleting a referenced Account / Category (and "Other"): **decided 2026-10-18:** L8 for accounts, C3 for categories. **Resolved 2026-12-13:** the model states both as pseudo-code and a note, which the author deems clear enough; L8 and C3 stay wiki-only numbers. | G4 |
| N11 | ~~"owns" arrows are dashed (dependency); draw as composition.~~ **Resolved 2026-12-13:** composition. | G5 |
| N12 | Money is sign-agnostic (T1/T10 depend on it) and equality ignores scale. **Omitted from the model (author, 2026-12-13);** the wiki keeps it. | [[Money]], D2a |
| N15 | ~~`withoutAccount(account): Transaction?` is not in the Transaction boxes.~~ **Resolved 2026-12-13:** drawn with each subclass's pseudo-code. L8's number moves to N10. | [[Account#Deletion]], N10 |
| N16 | ~~The Category class box has only `name`; the code adds `type: CategoryType` (ANY/EXPENSE/INCOME/TRANSFER, a picker hint), `requireDeletable()` ("Other" can't be deleted, C1, now a note on `CategoryDeletion`), and the rules that "Other" can't be renamed (C2) and is always ANY (C3), held by the `name` and `type` setters. Add `type` and `requireDeletable()` to the box and number C1–C3.~~ **Resolved 2026-12-13:** the box has `type` and `requireDeletable()`; the model numbers the setter rules C1 (no rename) and C2 (always ANY), and states deletion (wiki C3) as pseudo-code. | [[Category#Deletion]], [[Category#Patching]], N10 |
| N17 | *(Superseded by N22/N23, 2026-12-04: `correctBalance` is gone; a correction is a balance check.)* The Account box has only `deposit` / `withdraw`; the code adds `correctBalance(Money)`, which overwrites the balance in the account's currency without a transaction. Add it, and state that a balance is opening + history only until a correction. | [[Account#Patching]] |
| N18 | **Resolved 2026-12-13:** drawn as `AccountDeletion.delete(Account)` on the Transaction page; the code matches since N25. ~~Transaction.drawio has no domain services; the code deletes an account through `AccountDeletion` (in the transaction module), which runs L8 over the account's transactions. Draw it as a service beside the Account and Transaction boxes, using `withoutAccount`.~~ | [[Account#Deletion]], N15 |
| N20 | **Resolved 2026-12-13:** Currency has `minorUnits` and the model adds M2. | [[Money]], [[Currency]] |
| N21 | Account and Category names are trimmed and never blank (2026-10-24); neither diagram says so. **Omitted from the model (author, 2026-12-13);** the wiki keeps it unnumbered. | [[Invariants#Names]], N4 |
| N23 | **Mostly resolved 2026-12-13:** the AccountBalances page draws `BalanceCheck(balance, at)`, Account ◆1 ── 1..* BalanceCheck (B2 by cardinality), B1 and the derivation note. Open: number the note B3 and say a transaction at a check's time is in the check ("since then" leaves the tie open); draw B4, a check's `expected` and `adjustment` computed on read (`ReconciledBalanceCheck`); show on the AppUser page that a user owns its checks (`balance_check.user_id`, RLS). | [[Balance Check]], [[Invariants#Balances]] |
| N26 | **Resolved 2026-12-13:** drawn as `CategoryDeletion.delete(Category)` with its rule as a note. ~~The Transaction page draws `AccountDeletion` but no `CategoryDeletion`; the code deletes a category through `CategoryDeletion.delete(Category): Unit` (in the transaction module), which runs C1 using `Category.requireDeletable()` and `CategoryRepository.findOther()` (2026-12-13). Draw it beside `AccountDeletion`.~~ | [[Category#Deletion]], N10, N16 |
| N28 | **Resolved 2026-12-13:** T7, "if exists, the convertedAmount is in the same currency as the `to` account". ~~Splitting the old T4 dropped its second sentence: a cross-currency transfer's converted amount is in the `to` account's currency. T6 requires the converted amount but no rule says its currency. The code enforces it (`Transfer.requireValidConvertedAmount`, `CurrencyMismatchException`); the wiki calls it T10 until the model numbers it. Add it as T10.~~ | [[Invariants#Currency consistency]], [[Multi-Currency Transfer]] |
| N29 | **Resolved 2026-12-13:** the overdraft rule is T10. ~~Two invariants are numbered T9: "a transfer's amount is in the `from` account's currency" and "an account balance may go negative" (overdraft). The wiki keeps T9 for the transfer's amount, next to T7 and T8 on the Transfer, and calls the overdraft rule T10 until the model renumbers it. Renumber the overdraft rule T10.~~ | [[Invariants]], [[Account]] |
| N13 | ~~AppUser diagram repeats Transaction's attributes; the copy can drift. Show the class name only.~~ **Resolved 2026-12-13:** it shows the class name only. | — |

### Actions from this comparison

1. Author, later: number B3 with its tie rule, draw B4 and the user's
   ownership of balance checks (N23); add the default categories (N9).
2. Code: implement user deletion (G5).

N8, N12 and N21 are omitted from the model by choice; the wiki keeps
them.
