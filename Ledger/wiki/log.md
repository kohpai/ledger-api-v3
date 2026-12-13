---
type: log
status: authoritative
updated: 2026-12-06
tags: [log]
---

# log

Append-only. One entry per operation. Prefix format (see [[_schema]]):

```
## [YYYY-MM-DD] <op> | <summary>
```

`grep '^## \[' log.md | tail -10` for recent history.

---

## [2026-09-02] bootstrap | Vault created from the codebase

Instantiated the LLM Wiki pattern (`llm-wiki.md`) as this vault. Adapted the
three layers for a DDD/TDD codebase: raw sources = code + migrations + tests +
GraphQL schema + git history; the wiki = these pages; the schema = [[_schema]].

Ingested the current `main` (`a52e4e1`) domain surface:

- **Domain pages:** [[Account]], [[Money]], [[Currency]], [[Transaction]],
  [[Expense]], [[Income]], [[Transfer]], [[Category]], [[App User]], plus
  [[Domain Model Overview]].
- **Concept pages:** [[Ubiquitous Language]], [[Invariants]],
  [[Transaction Lifecycle]], [[Multi-Currency Transfer]], [[Tenant Isolation]],
  [[Model vs Code]], [[Open Questions]].
- **Decisions:** [[0001-single-table-inheritance-for-transactions]],
  [[0002-row-level-security-for-tenant-isolation]],
  [[0003-rollback-deletes-the-transaction]] (proposed),
  [[0004-money-as-embeddable-value-object]],
  [[0005-overdraft-allowed-negative-balances]].
- [[index]] created.

All domain/concept pages are `status: draft` — written from code alone,
awaiting human review. Key things flagged for the human in [[Model vs Code]]
and [[Open Questions]]: rollback deletes the transaction row (D1); no
positive-amount invariant (G1); no self-transfer guard (G2); `equals` without
`hashCode` (D2); `RlsAspect` silent no-op (I3).

Next expected op: **compare** — the human will paste their own hand-written
domain model to diff against [[Domain Model Overview]] and the `Domain/` pages.

## [2026-09-02] decision | Author review of bootstrap findings

Author ruled on the five items flagged at bootstrap:

- **D1** (rollback deletes the row) → **intentional**.
  [[0003-rollback-deletes-the-transaction]] moved to `accepted`; rationale
  recorded (personal ledger, audit trail not yet worth it).
  [[Transaction Lifecycle]] warning softened to a by-design note.
- **G1** (non-positive amounts) → real gap, **fix agreed**. New ADR
  [[0006-transaction-amounts-must-be-positive]]: enforce `amount > 0` (and
  `convertedAmount > 0`) at [[Transaction]] construction, *not* on [[Money]]
  (balances must stay signable per [[0005-overdraft-allowed-negative-balances]]).
  Invariants A1/A2 added as "planned, not yet enforced". Implementation
  pending (TDD checklist in the ADR).
- **G2** (self-transfer) → real gap. Invariant S1 added (planned); `require(from
  != to)` in `Transfer.init`.
- **D2** (equals without hashCode) → split. **D2a `Money`**: fix agreed — add
  scale-normalising `hashCode`. **D2b `Account`**: left open (entity-pattern
  natural-key hash, low priority).
- **I3** (`RlsAspect` silent no-op) → recommendation recorded: fail fast,
  because the RLS policies error (not empty-result) when the GUC is unset.
  Pending author confirmation of no pre-provision `@Transactional` path.

Pages touched: [[0003-rollback-deletes-the-transaction]],
[[0006-transaction-amounts-must-be-positive]] (new), [[Transaction Lifecycle]],
[[Invariants]], [[Model vs Code]], [[Open Questions]], [[Tenant Isolation]],
[[Money]], [[Transaction]], [[Transfer]], [[Account]], [[index]].

## [2026-09-02] ingest | Vault restructured: raw/ + wiki/

Split the vault into `raw/` (author's immutable source docs) and `wiki/`
(agent-owned). Moved `index.md`, `log.md`, `Domain/`, `Concepts/`,
`Decisions/`, `Questions/` under `wiki/`. `README.md` and `_schema.md` stay at
the vault root and were updated with the new layout. Wikilinks unaffected
(Obsidian resolves by basename).

## [2026-09-02] compare | Author's original model vs the wiki

Source: `raw/domain-model-original.md` (class diagram + ER diagram + Features
list), added by the author.

**Result:** the domain *shape* agrees almost perfectly (Money, Account,
Transaction hierarchy, currency invariants, cross-currency transfer, category
association, the `user_id` tenancy columns). Divergences are all
persistence/infra choices or unbuilt features. Full table in [[Model vs Code]].

Divergences recorded (M1–M6): `isCommitted` boolean collapsed into nullable
`committedAt` (M1); **original ER showed three separate tables, code uses
single-table inheritance (M2)** — [[0001-single-table-inheritance-for-transactions]]
now flags this as unconfirmed; `Category.value` vs `name` (M3); rollback
deletes vs original keeping the row (M4, already accepted via
[[0003-rollback-deletes-the-transaction]]); closed 4-currency enum vs
open-ended (M5); richer `AppUser` (M6).

In the original only → new stub pages [[Reporting]] and [[Budgets]] (both
marked *envisioned, not implemented*), capturing budgets, category/time-frame
reports, the transfer-exclusion reporting rule (O3), banking-API auto-record
(O4), and "remove transaction" as distinct from roll back (O5).

In code only, not in the original: RLS/[[Tenant Isolation]], `DefaultCategories`
+ `None` + `initializeUser`, the whole GraphQL layer, `Money` operators.

Pages touched: [[Model vs Code]], [[Reporting]] (new), [[Budgets]] (new),
[[0001-single-table-inheritance-for-transactions]], [[Transaction]],
[[Domain Model Overview]], [[Open Questions]], [[index]].

Awaiting author calls on M2, M5, M1, O5, O4 (listed in [[Open Questions]]).

## [2026-09-06] ingest | Probe 401 fix — security chains split, provisioning moved post-authorization

`CreateAppUserFilter` threw `IllegalStateException` on the liveness/readiness
probes (no JWT), surfacing as 401 (commit `baf765f`). Causes: `permitAll` does
not stop a filter from running, and the `@Component OncePerRequestFilter` was
also auto-registered on the root servlet chain for every request.

Fix (`SecurityConfig.kt`, `CreateAppUserFilter.kt`): two `SecurityFilterChain`s
— a `permitAll` probe chain with no resource server and no filter, and the
authenticated chain (JWT) with the filter registered
`addFilterAfter<AuthorizationFilter>` so it only sees requests already proven
authenticated (principal always a `Jwt`). `shouldNotFilter` skips
`/actuator/**`; Boot auto-registration disabled with a disabled
`FilterRegistrationBean`. Filter reverts to fail-fast via
`getSubjectFromAuthUser()`.

Pages touched: [[App User]], [[Tenant Isolation]] (I3 note). No ADR —
filter-chain plumbing, domain behaviour unchanged ([[_schema]] scopes infra
out unless it shapes the domain).

## [2026-09-25] ingest | transaction description, editing, positive amounts, row locks

Two ledger-app frontend requests (v2 parity). `description: String?` on
[[Transaction]] (`V4__add_transaction_description.sql`, TEXT, no limit).
`updateTransaction` mutation via per-subclass `amend()` = validate → `undo()`
→ assign → `execute()`. Implemented [[0006-transaction-amounts-must-be-positive]]
(A1/A2). Added pessimistic row locks to every balance-changing mutation (W1).
Domain exceptions now map to `BAD_REQUEST` codes.

Pages touched: [[Transaction]], [[Transaction Lifecycle]], [[Invariants]]
(A1/A2 moved to enforced; L4, L5, W1 added), [[Model vs Code]] (G1 resolved),
[[index]]. New ADR [[0007-editing-reverses-and-reapplies]] (proposed).

## [2026-10-04] decision | transactions apply on record; commit/rollback lifecycle removed

The UNCOMMITTED state was never persisted (create = construct + commit;
rollback = clear + delete). Each subclass `init` validates, then calls
`execute()` (a private-constructor `record()` factory was tried first).
`undo()` → `reverse()`; `committedAt` → `occurredAt`
(`V5`, NOT NULL); GraphQL `rollBack` → `deleteTransaction(id): ID!`. L1, L2,
L4 retired; L6 added. Shelved edit work (0007) to be redone on this model.

Pages touched: [[Transaction]], [[Transaction Lifecycle]], [[Invariants]],
[[Ubiquitous Language]], [[Model vs Code]] (M1 moot, M4/D1/I2), [[Expense]],
[[Income]], [[Transfer]], [[Multi-Currency Transfer]], [[Account]],
[[Domain Model Overview]], [[Open Questions]], [[index]], ADRs 0001, 0003,
0005, 0007. New ADR [[0008-transactions-apply-on-record]] (proposed).

## [2026-10-04] ingest | transaction editing ported onto apply-on-record

Shelved [[0007-editing-reverses-and-reapplies]] work ported onto the
[[0008-transactions-apply-on-record]] model: `reapply` = `reverse()` →
assign → `execute()`, no "committed only" guard (L4 stays retired).
`updateTransaction` and `deleteTransaction` lock the transaction row and
its accounts; create mutations lock their accounts (W1).
`requirePositive` (A1/A2) came back with it — it was in the shelf, so HEAD
had not enforced it since the shelve.

Pages touched: [[Invariants]] (L5 live), [[Transaction]],
[[Transaction Lifecycle]], [[index]], ADRs 0007, 0008.

## [2026-10-04] ingest | amend and accounts() made polymorphic

`amend(amount, category, description, convertedAmount)` and `accounts()`
are now abstract on [[Transaction]], replacing the two type-switching
`when` blocks in `TransactionController`. [[Expense]] / [[Income]] reject a
non-null `convertedAmount` (rule moved from the controller into the
domain); [[Transfer]] treats `null` as "keep". `UnknownTransactionTypeException`
removed. Visitor pattern considered and rejected: amend is domain behaviour,
and two dispatch sites don't justify it.

Pages touched: [[Transaction]], [[Invariants]] (L5),
[[Transaction Lifecycle]], ADR 0007.

## [2026-10-04] ingest | account locking moved out of the domain

`Transaction.accounts()` removed — it existed only for locking, a
persistence concern. `AccountRepository.lockByTransactionId` locks the
transaction's accounts in `id` order via a native `FOR UPDATE` query on
`from_account_id` / `to_account_id`; `lockTransaction` then locks the row.
Lock order for update/delete is now accounts → transaction row, and the
`EntityManager.refresh` step is gone. Decorator considered and rejected:
it would still need per-subtype dispatch and can't stand in for a JPA
entity.

Pages touched: [[Transaction]], [[Invariants]] (W1),
[[Transaction Lifecycle]], [[Model vs Code]] (M2), ADR 0007.

## [2026-10-04] lint | stale status in Open Questions

Non-positive amounts marked implemented (ADR 0006, A1/A2) — it still said
"implementation pending". Self-transfer (S1), `Money.hashCode` (D2a) and
`RlsAspect` fail-fast (I3) confirmed still pending in code; the wiki is now
their only tracker (agent memory copy removed).

Pages touched: [[Open Questions]].

## [2026-10-05] decision | explicit commit with settable fields

[[0009-explicit-commit-with-settable-fields]]: construction no longer
moves money; `commit()` / `reverse()` are explicit and idempotent (L7).
Fields are settable and validated in their setters; a snapshot of the
committed version lets `commit()` shift balances by the difference.
`committed` / `snapshot` are `@Transient`; `@PostLoad` marks loaded rows
committed. `amend()` removed; L6 retired.

Pages touched: [[Transaction]], [[Transaction Lifecycle]], [[Invariants]],
[[Expense]], [[Income]], [[Transfer]], [[Account]], [[Model vs Code]],
[[Open Questions]], ADRs 0007/0008/0009, [[index]].

## [2026-10-05] lint | wiki holds the current model only; ADRs removed

`Decisions/` deleted: the wiki describes the model as it is, and git keeps
its history. Each still-valid reason moved into the owning page — a
**Rationale** section on [[Transaction Lifecycle]] and [[Tenant Isolation]],
inline on [[Transaction]], [[Money]], [[Account]] and [[Invariants]]
(A1/A2, W1). Superseded parts (record = apply, `amend()`) dropped. Stale
lines fixed on the way: "no unapplied state", retired "Commit" term,
"implementation pending" for A1/A2. Links to ADRs in earlier log entries
are historical and left as is.

Pages touched: [[_schema]], [[README]], [[index]], [[Transaction]],
[[Transaction Lifecycle]], [[Invariants]], [[Account]], [[Money]],
[[Tenant Isolation]], [[Domain Model Overview]], [[Expense]], [[Transfer]],
[[Ubiquitous Language]], [[Open Questions]], [[Model vs Code]].

## [2026-10-05] ingest | updateTransaction split into per-type patch mutations

`updateTransaction` replaced by `patchExpense` / `patchIncome` /
`patchTransfer`, each returning its own type. `convertedAmount` exists only
on `patchTransfer`, so the `as? Transfer` cast is gone. Rows load through
per-type `TransactionTypeRepository<T>`; a wrong-type ID is not found.
`patch*` because omitted fields stay unchanged.

Pages touched: [[Transaction Lifecycle]], [[Expense]], [[Income]],
[[Transfer]].

## [2026-10-11] decision | make locking implicit (deferred)

Goal recorded: balance-changing mutations should not depend on the
controller locking accounts / the transaction row first. Not scheduled;
mechanism undecided.

Pages touched: [[Open Questions]], [[Invariants]].

## [2026-10-12] compare | author's current model (domain-model.md + drawio)

Classes, M1, T1–T5, T7, T8 and the commit/reverse pseudo-code match the
code. L3/L5/L7 left unnumbered in the model by choice (the pseudo-code
states them). Findings N1–N13: T6 not enforced, lifecycle diagram omits
load/self-edits, numbering collisions, unstated rules (W1, same-owner
references, default categories, delete-when-referenced, user deletion).

Pages touched: [[Model vs Code]], [[index]].

## [2026-10-12] decision | adopt model numbering; user deletion cascades

[[Invariants]] renumbered to the author's model: C1→M1, C2–C6→T1–T4,
C7/C8/A2→T5, S1→T6, A1→T7, overdraft→T8, tenant T1→A1 (tenant T2/T3
folded into A1's mechanism). W1 and L* stay wiki-only. Deleting a user
deletes all their data (G5, not implemented). Deleting a referenced
account/category deferred (G4). Diagram changes since the compare: A1
replaces AppUser's T1, multiplicities added.

Pages touched: [[Invariants]], [[Model vs Code]], [[Open Questions]],
[[App User]], [[Multi-Currency Transfer]], [[Transaction Lifecycle]],
[[Transaction]], [[Transfer]], [[Money]].

## [2026-10-18] decision | every entity is its own aggregate; lifecycle diagram

Author: an aggregate is drawn only when it spans more than one class;
otherwise each entity is its own root. Resolves the "is App User the root /
per-user Ledger aggregate" questions. Snapshot wording fixed in the model.
Back-dating `occurredAt` confirmed as intended, not yet built (already in
[[Transaction Lifecycle#Rationale]]). Lifecycle diagram fixed (N2): load
entry, self-edits, in-memory note; author copies it into the model.

Pages touched: [[Domain Model Overview]], [[App User]], [[Tenant Isolation]],
[[Open Questions]], [[Model vs Code]], [[Transaction Lifecycle]], [[index]].

## [2026-10-18] query | cross-aggregate commit

Open question filed: `commit()` / `reverse()` change a [[Transaction]] and
up to two [[Account]] aggregates at once; state it as a model rule or leave
it to W1's locking. Pages touched: [[Open Questions]], [[Transaction]].

## [2026-10-18] decision | back-dating `occurredAt`

`occurredAt` is now a constructor argument and a settable field; create and
`patch*` mutations take an optional ISO-8601 `occurredAt`. No bound on the
value (future accepted). L5 no longer lists `occurredAt` as unchanged.
Pages touched: [[Transaction]], [[Transaction Lifecycle]], [[Invariants]],
[[Ubiquitous Language]].

## [2026-10-18] decision | malformed date-times are bad requests

`occurredAt` and the `transactions` filter dates that don't parse as
ISO-8601 with offset return `BAD_REQUEST` / `INVALID_DATE_TIME` instead of
an internal error. Pages touched: [[Transaction Lifecycle]].

## [2026-10-18] decision | patching can change accounts

`patchExpense` / `patchIncome` / `patchTransfer` take optional
`fromAccountId` / `toAccountId`; the domain's `from` / `to` are settable.
Cross-field rules (T2–T5) moved from setters to `requireValid()`, run at
construction and `commit()`. W1: patch/delete now lock the transaction row
before its accounts. Frontend delete + re-create was rejected (not atomic,
changes `id`). Pages touched: [[Transaction Lifecycle]], [[Invariants]],
[[Transaction]], [[Expense]], [[Income]], [[Transfer]].

## [2026-10-18] compare | settable accounts vs Transaction.drawio

One new divergence, N14: the model's `commit()` lacks the `requireValid()`
step. Settable `from` / `to` fit the class diagram as drawn. Pages
touched: [[Model vs Code]], [[Transaction Lifecycle]].

## [2026-10-18] decision | delete accounts that have transactions

`deleteAccount` is a hard delete. The account's expenses and incomes are
deleted; its transfers are rewritten in place as an expense / income on
the other account (same `id`, that account's currency), so other
balances and histories stay consistent (L8). Moving transactions to
another account is a possible future feature, not built. Pages touched:
[[Account]], [[Transaction]], [[Expense]], [[Income]], [[Transfer]],
[[Invariants]], [[Open Questions]], [[Model vs Code]].

## [2026-10-18] compare | account deletion vs Transaction.drawio

One new gap, N15: `withoutAccount` and rule L8 are missing from the
model. N10's Account half is decided. Pages touched: [[Model vs Code]],
[[Transaction]].

## [2026-10-18] decision | deleting a category moves its transactions to None

`deleteCategory` keeps its signature. It moves the category's
transactions to "None" (nothing else about them changes) and refuses to
delete "None" (`CATEGORY_UNDELETABLE`). New rule C1. Picking the target
category is a possible future feature. Pages touched: [[Category]],
[[Invariants]], [[Open Questions]], [[Model vs Code]].

## [2026-10-18] compare | category deletion vs Transaction.drawio

One new gap, N16: the Category box lacks `requireDeletable()`. N10 now
asks to number L8 and C1. Pages touched: [[Model vs Code]], [[Category]].

## [2026-10-18] decision | patchAccount and patchCategory

`patchAccount(id, name, balance)` renames an account and/or corrects its
balance (same currency; locks the account, W1). `patchCategory(id, name)`
renames; "None" can't be (C2). `CATEGORY_UNDELETABLE` became
`CATEGORY_PROTECTED`; duplicate names are `NAME_TAKEN` on create and patch.
Pages touched: [[Account]], [[Category]], [[Invariants]], [[Model vs Code]].

## [2026-10-18] compare | patching accounts and categories vs Transaction.drawio

One new gap, N17: the Account box lacks `rename()` / `correctBalance()`
and the correction rule. N16 now also asks for `rename()` and C2.
Pages touched: [[Model vs Code]], [[Account]].

## [2026-10-18] decision | account detaching moves into TransactionRepository

`deleteAccount`'s W1 lock passes and `withoutAccount` rewrite moved from
the controller to `TransactionRepository.detachAccount`
(`AccountDetacherImpl`), so the locking order lives in one method. The
rule stays in `Transaction.withoutAccount`. Pages touched: [[Account]],
[[Invariants]].

## [2026-10-19] decision | repositories join their modules; AccountDeletion service

Repositories moved out of `graphql/` into the module of the aggregate
they store. Account deletion moved from `TransactionRepository` into an
`AccountDeletion` domain service in `domain/transaction/`, keeping that
module's dependency on `domain/` one-way. Pages touched:
[[Domain Model Overview]], [[Account]], [[Invariants]],
[[Transaction Lifecycle]].

## [2026-10-19] compare | AccountDeletion vs Transaction.drawio

One new gap, N18: the model draws no domain services, so
`AccountDeletion` is missing. Pages touched: [[Model vs Code]],
[[Account]].

## [2026-10-19] decision | recategorizing moves onto Transaction

`Transaction.recategorize(category)` replaces the `category` setter and
takes no snapshot: a category moves no money. `deleteCategory` locks the
category's rows and recategorizes each, replacing the JPQL bulk update
`TransactionRepository.recategorize`. Pages touched: [[Transaction]],
[[Transaction Lifecycle]], [[Category]], [[Invariants]].

## [2026-10-19] compare | recategorize vs Transaction.drawio

One new divergence, N19: the author's lifecycle treats a category change
as an edit that takes a snapshot. Pages touched: [[Model vs Code]],
[[Transaction]], [[Transaction Lifecycle]].

## [2026-10-19] decision | description and occurredAt are not edits

Like `recategorize()`, setting `description` or `occurredAt` takes no
snapshot: neither moves money. They stay plain setters (author's choice
over named methods). Pages touched: [[Transaction]],
[[Transaction Lifecycle]].

## [2026-10-19] compare | description and occurredAt vs Transaction.drawio

N19 widened: the author's lifecycle also lists `set description` as an
edit. `occurredAt` already matches. Pages touched: [[Model vs Code]],
[[Transaction]].

## [2026-10-19] ingest | transfers reject the same account

`Transfer.requireValid()` now enforces T6 (`from != to`), on create and on
patch, closing G2 and N1. `withoutAccount` loses its self-transfer case.
Pages touched: [[Invariants]], [[Transfer]], [[Account]],
[[Multi-Currency Transfer]], [[Open Questions]], [[Model vs Code]].

## [2026-10-19] decision | pre-T6 self-transfers need a migration

T6 lives in the domain only. Self-transfers saved before it can't be
patched, and deleting their account no longer deletes them. If any
database holds such rows, a migration removes them. Pages touched:
[[Transfer]], [[Open Questions]].

## [2026-10-19] decision | single-table inheritance was deliberate (M2)

The author switched from three tables to one for the polymorphic
`transactions` query, which would otherwise `UNION` across them. M2
closed. Pages touched: [[Transaction]], [[Model vs Code]],
[[Open Questions]].

## [2026-10-23] ingest | categories get a type

`Category.type` (`ANY`/`EXPENSE`/`INCOME`/`TRANSFER`) is a picker hint
for ledger-app, never validated against transactions. Set on
`createCategory`, changed by `patchCategory`; "None" is always `ANY`
(C3). Pages: [[Category]], [[Invariants]], [[Ubiquitous Language]].

## [2026-10-23] compare | category type vs Transaction.drawio

The drawio Category box has no type. Widened N16 rather than adding a
row: it already tracks the box's missing members. Pages: [[Model vs Code]].

## [2026-10-24] ingest | Default accounts seeded on initializeUser

`initializeUser(currency: Currency! = THB)` now also seeds zero-balance
`Cash` and `Bank` accounts (`DefaultAccounts`, `Account.kt`) in the given
currency. Author's decision: a convenience, not protected like "None".
Updated [[Account]] (Default accounts, Rationale), [[App User]]
(Lifecycle), [[Ubiquitous Language]] (Initialize), [[index]].

## [2026-10-24] decision | the sentinel category None is now Other

"None" renamed to "Other" (`DefaultCategories.OTHER`); rules C1–C3 now
name it. V7 renames each user's row and merges a user's own "Other" into
it. Pages: [[Category]], [[Invariants]], [[Ubiquitous Language]],
[[Model vs Code]], and pages that mentioned "None".

## [2026-10-24] decision | Money rejects amounts past the minor unit

`Currency.minorUnits` (JPY 0, others 2); `Money` throws
`SubMinorUnitAmountException` → `SUB_MINOR_UNIT_AMOUNT` (M2). Author's
call: reject, never round, and enforce on `Money` itself. V8 rounded
stored amounts half-even. Found by ledger-app testing. Pages: [[Money]],
[[Currency]], [[Invariants]], [[Transaction Lifecycle]],
[[Open Questions]], [[index]].

## [2026-10-24] decision | names are unique ignoring case

Account and category names clash regardless of case (`NAME_TAKEN`).
V9 replaced the `UNIQUE (name, user_id)` constraints with indexes on
`lower(name)`, first merging clashing categories into "Other" or the
oldest and suffixing clashing accounts with ` (n)`. Found by ledger-app
testing. Pages: [[Account]], [[Category]], [[Invariants]],
[[Model vs Code]].

## [2026-10-24] decision | single-row queries return null when missing

`account(id)`, `category(id)` and `transaction(id)` are nullable and
answer `null` for an unknown or foreign ID; mutations keep
`RESOURCE_NOT_FOUND`. `transfer` now returns `Transfer!`. Found by
ledger-app testing. Pages: [[Tenant Isolation]].

## [2026-10-24] compare | minor units and case-insensitive names vs drawio

Money.drawio lacks `Currency.minorUnits` and M2: new gap N20. AppUser.drawio
says names are unique per user but not "ignoring case": widened N4.
Pages: [[Model vs Code]], [[Money]].

## [2026-10-24] ingest | names are trimmed and never blank

Fixes a ledger-app finding: whitespace-only names were accepted and
" Food " sat beside "Food". `String.toName()` trims and throws
`BlankNameException` (`BLANK_NAME`) for Account and Category. V10 cleaned
stored names. Pages: [[Account]], [[Category]], [[Invariants]].

## [2026-10-24] compare | trimmed, non-blank names vs drawio

Neither AppUser.drawio nor Transaction.drawio states the name rule: new
gap N21. Pages: [[Model vs Code]], [[Account]].

## [2026-12-04] decision | properties over setter methods

Changing one attribute is a property assignment; its setter holds any
rule. `Transaction.recategorize`, `Category.rename` / `retype` and
`Account.rename` are gone: set `category`, `name`, `type` directly.
Named methods stay for domain actions (`commit`, `correctBalance`, …).
Tests renamed `setCategory_*`, `setName_*`, `setType_*`. N16, N17 and
N19 no longer ask for those operations in the drawio. Pages:
[[Transaction]], [[Transaction Lifecycle]], [[Category]], [[Account]],
[[Invariants]], [[Model vs Code]].

## [2026-12-04] decide | derived balances with balance checks

Decided, not yet built: balances are computed from `BalanceCheck`s (counted
balances) and the transactions after them, replacing the stored balance,
commit / reverse and W1's locking. Adjustments are computed on read, so a
backdated transaction is absorbed by the check after it. `note` and
`deleteBalanceCheck` recorded as future improvements.
Pages: [[Open Questions]].

## [2026-12-04] decide | balance-check details for implementation

Recorded the rest of the design so a new session can build it: balance
flow per type, the tie rule, `expected`, the GraphQL shape, the migration,
the indexes and the build order. Pages: [[Open Questions]].

## [2026-12-04] ingest | derived balances with balance checks

Built the 2026-12-04 decision. `BalanceCheck` (V11) holds counted
balances; `Account.balance` is the latest check plus the flow after it,
and `Account.balanceChecks` lists checks with `expected` / `adjustment`
computed on read. V12 opened a check per account, V13 dropped the stored
balance, V14 covered `user_id` in the flow indexes (measured under RLS).
Commit / reverse, snapshots, T1, L3/L5/L7 and W1 are gone. New page
[[Balance Check]]; also [[Account]], [[Transaction]], [[Transaction Lifecycle]],
[[Expense]], [[Income]], [[Transfer]], [[Invariants]], [[Open Questions]],
[[Domain Model Overview]], [[Ubiquitous Language]], [[Money]], [[Category]],
[[Multi-Currency Transfer]], [[Tenant Isolation]], [[Model vs Code]] (D2b).

## [2026-12-04] compare | derived balances vs drawio

Three new rows. N22: both diagrams' Account keeps a stored balance with
deposit / withdraw and T1. N23: no Balance Check or B1–B4. N24: commit /
reverse, their pseudo-code and the snapshot lifecycle are gone; it
supersedes N2, N14, N19, and N22/N23 supersede N17. N7 (W1) resolved.
Pages: [[Model vs Code]], [[Account]], [[Balance Check]], [[Transaction]].

## [2026-12-04] query | consistency across aggregates

Filed the answer to "two aggregates that must change together need one
transaction?": dissolve the coupling, question the boundary, else
eventual consistency; a shared transaction is a deliberate exception
(account deletion is one). Cites Evans ch. 6 and Vernon ch. 10. Pages:
[[Consistency Across Aggregates]] (new), [[Balance Check]], [[index]].

## [2026-12-06] decision | balances through an AccountBalances port

`Account.balance` resolves through `AccountBalances.of`, a domain port
that `BalanceCheckRepository` implements; one batched query serves lists
and single accounts. `Account.balance(balances)` waits for a caller.
Pages: [[Balance Check]], [[Account]], [[Invariants]].

## [2026-12-13] compare | domain-models.drawio as the source of truth

Rechecked against the single `raw/domain-models.drawio`. Resolved N13,
N18, N22; N23 and N24 mostly (B3's tie rule, B4, user ownership, the
lifecycle text left, the last deferred by the author). New N25:
`AccountDeletion.delete(Account)` vs the code's `delete(accountId)`.
Pages: [[Model vs Code]], [[Account]], [[Balance Check]], [[Transaction]],
[[Invariants]], [[index]].

## [2026-12-13] decision | AccountDeletion takes the Account

`AccountDeletion.delete(Account)` replaces `delete(accountId)`, as the
drawio draws it; `AccountController` loads the account, and
`AccountNotFoundException` is gone. Resolves N25. Pages:
[[Model vs Code]], [[Account]].

## [2026-12-13] decision | CategoryDeletion service

`CategoryDeletion.delete(Category)` runs C1, as `AccountDeletion` runs
L8; `CategoryController` loads the category.
`CategoryRepository.findOther()` replaces the two lookups of "Other", and
`DefaultCategoryNotFoundException` moves into the domain. Pages:
[[Category]], [[Invariants]], [[Domain Model Overview]].

## [2026-12-13] compare | CategoryDeletion vs domain-models.drawio

The drawio has no `CategoryDeletion` beside `AccountDeletion`: new gap
N26. Pages: [[Model vs Code]], [[Category]].

## [2026-12-13] compare | revised drawio and the deletion services

Rechecked the revised `raw/domain-models.drawio` and the code's
`CategoryDeletion` / `AccountDeletion(Account)`. Renumbered [[Invariants]]
to the model's T1–T9 and A2–A4; the converted amount's currency is T10,
wiki-only. Resolved N4–N6, N11, N15, N26; N3, N20 partly. New: N27
(Transaction ◆ Category drawn as composition), N28 (T10 missing). Pages:
[[Model vs Code]], [[Invariants]], [[Transaction]], [[Category]],
[[Money]], [[Transfer]], [[Multi-Currency Transfer]], [[Account]].

## [2026-12-13] ingest | every transaction has a category

V15 moves transactions without a category to their user's "Other"
(creating it where missing) and makes `category_id NOT NULL`; the JPA
mapping is `optional = false`. Resolves N3. Pages: [[Model vs Code]],
[[Transaction]], [[Invariants]].

## [2026-12-13] ingest | domain-models.drawio is the only raw source

The author deleted every other file in `raw/`. Dropped the original-model
comparison (M1–M6, O1–O6) and the superseded state-machine rows N2, N14,
N19; N24 now only asks for `requireValid()` in the boxes. [[Budgets]],
[[Reporting]] and banking auto-record stay as roadmap (author, 2026-12-13).
Pages: [[Model vs Code]], [[Transaction]], [[Domain Model Overview]],
[[Open Questions]], [[Budgets]], [[Reporting]], [[index]].

## [2026-12-13] compare | saved drawio: T7–T9 renumbered

The model adds T7 (a converted amount is in the `to` account's currency)
and draws Transaction → Category as a plain association: N27, N28
resolved. Renumbered [[Invariants]]: T7→T8, T8→T9, T10→T7. New N29: the
model numbers overdraft T9 too; the wiki calls it T10 for now. Pages:
[[Model vs Code]], [[Invariants]], [[Transaction]], [[Account]],
[[Money]], [[Multi-Currency Transfer]], [[Transaction Lifecycle]].

## [2026-12-13] compare | overdraft renumbered T10

The model now numbers the overdraft rule T10, as the wiki already did:
N29 resolved; T1–T10 match. Also restored N28's Related cell. Pages:
[[Model vs Code]], [[Invariants]], [[Account]].

## [2026-12-13] decision | what the drawio leaves out

Author: N10 is resolved, since the pseudo-code and note state L8 and C1
clearly; N8, N12 and N21 are omitted from the model by choice (the wiki
keeps them); N9 and N23 are deferred. Pages: [[Model vs Code]],
[[Account]], [[Invariants]].

## [2026-12-13] compare | Category rules and M2 in the drawio

The model adds Category `type` and `requireDeletable()`, numbers C1 ("Other"
can't be renamed) and C2 (always ANY), and adds M2: N16 and N20 resolved.
Renumbered the wiki's C rules to match; deleting a category is now C3,
wiki-only. Pages: [[Model vs Code]], [[Invariants]], [[Category]],
[[Money]].

## [2026-12-13] compare | requireValid() in the drawio

The model draws `requireValid()` on Transaction and each subclass, linked
to T2 (Expense), T3 (Income) and T4–T9 (Transfer), matching the code: N24
resolved. Only the deferred N9 / N23 and the omitted N8, N12, N21 remain.
Pages: [[Model vs Code]], [[Transaction]].
