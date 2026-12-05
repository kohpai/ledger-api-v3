---
type: entity
status: draft
updated: 2026-12-06
tags: [domain, account, aggregate-root]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/Account.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/AccountTest.kt
  - src/main/resources/db/migration/V1__init.sql
  - src/main/resources/db/migration/V13__drop_account_balance.sql
  - src/main/kotlin/org/forestware/expenseledger/graphql/AccountController.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/AccountRepository.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/AccountDeletion.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/TransactionRepositories.kt
  - src/test/kotlin/org/forestware/expenseledger/graphql/AccountControllerTest.kt
  - conversation 2026-10-18 (deleteAccount with history)
  - conversation 2026-10-18 (patchAccount)
  - src/main/kotlin/org/forestware/expenseledger/graphql/AppUserController.kt
  - src/test/kotlin/org/forestware/expenseledger/graphql/DefaultAccountsTest.kt
  - conversation 2026-10-24 (default accounts)
  - src/main/resources/db/migration/V9__case_insensitive_names.sql
  - conversation 2026-10-24 (case-insensitive names)
  - src/main/kotlin/org/forestware/expenseledger/domain/Name.kt
  - src/main/resources/db/migration/V10__trim_names.sql
  - conversation 2026-10-24 (trimmed, non-blank names)
  - conversation 2026-12-04 (properties over setter methods)
  - conversation 2026-12-04 (derived balances with balance checks)
---

# Account

## Definition

A named pot of money belonging to one [[App User]], denominated in a single
[[Currency]]. Money enters an account through [[Income]] or the receiving side
of a [[Transfer]], and leaves through [[Expense]] or the sending side of a
[[Transfer]]. Its balance is derived: the latest [[Balance Check]] plus the
transactions after it.

## Classification

Entity and aggregate root. Its identity is the generated `id`. Two
accounts are equal when `id`, `name` and `currency` match
(`Account.equals`, `Account.kt:35`).

> [!warning] Model vs code — open (low priority)
> `equals` is overridden (on `id` + `name` + `currency`) but `hashCode` is
> not, so the `equals`/`hashCode` contract is broken. For a JPA entity the
> fix is *not* `Objects.hash(id, ...)` — `id` is null before persist and
> changes on save, and `name` changes on rename, so no field is a stable
> key. Low real risk today — no `Set<Account>` mappings exist.
> [[Model vs Code]] D2b.

## State

| Attribute | Type | Notes |
|---|---|---|
| `id` | `Long?` | DB identity, null until persisted |
| `name` | `String` | Trimmed and never blank (`String.toName()`, `Name.kt`). Unique per user, ignoring case — unique index on `(lower(name), user_id)` (V9). Set directly; the setter trims it and rejects a blank one |
| `currency` | [[Currency]] | Fixed at creation. Column `currency` |

**Balance** is not an attribute. GraphQL's `Account.balance` is computed
on read from the account's latest [[Balance Check]] and the transactions
after it, through the `AccountBalances` port; V13 dropped the stored
column. See [[Balance Check#Balance]].

`user_id` exists in the table but not on the Kotlin class — it is set by a DB
trigger and enforced by RLS. See [[Tenant Isolation]].

## Default accounts

`DefaultAccounts` (an `object` in `Account.kt`) defines the starter set
seeded when a user calls `initializeUser(currency)`: `Cash` and `Bank`,
in that currency (`THB` when omitted), each opened with a zero
[[Balance Check]].

Unlike the default [[Category]] "Other", nothing depends on them: they are
plain accounts the user can rename, correct or delete. Users initialized
before 2026-10-24 have none (`initializeUser` is a no-op for them).

## Behavior

The entity's only behavior is its `name` setter. What used to be
`deposit` / `withdraw` / `correctBalance` is gone: no operation writes a
balance.

- **Opening.** `createAccount(name, balance)` saves the account in
  `balance`'s currency and its opening [[Balance Check]], dated now.
- **Correcting.** `patchAccount(balance)` records a new [[Balance Check]]
  dated now. The balance is then that count; the difference from what
  the history expected is the check's `adjustment`.
- **History.** `Account.balanceChecks` lists the checks newest first.

### Patching

> [!warning] Model vs code
> Both diagrams' Account box still holds a stored `balance` with
> `deposit` / `withdraw`, and T1; the code derives the balance from
> balance checks. [[Model vs Code]] N22.

`patchAccount(id, name, balance): Account!` renames the account and/or
records a [[Balance Check]]; omitted arguments stay unchanged. A
`balance` in another currency is `CURRENCY_MISMATCH`; a name already in
use is `NAME_TAKEN` (as on `createAccount`). Either error leaves the
account unchanged. It takes no lock: it writes the name and inserts a
check, and nothing else writes either. `AccountController.patchAccount`.

### Deletion

`deleteAccount(id)` is a hard delete, allowed even when transactions
reference the account. In one DB transaction, each transaction touching
the account is replaced by what `withoutAccount(account)` returns
([[Transaction]]):

- [[Expense]] / [[Income]] on it → deleted.
- [[Transfer]] with the other account R → rewritten in place as an
  [[Expense]] (R was `from`) or [[Income]] (R was `to`) on R, in R's
  currency (`convertedAmount` when R was a cross-currency `to`). It keeps
  its `id`, category, description and `occurredAt`, so it moves R's
  balance exactly as the transfer did (L8).

Its [[Balance Check]]s go with it (`ON DELETE CASCADE`). It returns the
deleted `id`. The `AccountDeletion` domain service runs it; an unknown or
foreign account is `AccountNotFoundException` (`RESOURCE_NOT_FOUND`). It
takes no locks: a transaction created on the account concurrently makes
one of the two fail on the foreign key, and neither leaves a balance
wrong.

> [!warning] Model vs code
> The `AccountDeletion` domain service is not in Transaction.drawio,
> which draws no services. [[Model vs Code]] N18.

## Invariants

- An account's currency never changes after creation. (No operation sets
  it; a [[Balance Check]] in another currency is refused, B1.)
- Every transaction amount on it matches its currency (T2–T4). See
  [[Invariants#Currency consistency]].
- It always has a [[Balance Check]] (B2).
- Balance may be negative (overdraft, T8). The ledger records reality even
  when it goes below zero — expenses entered out of order, credit-like
  accounts, genuine overdrafts — so the API has no "insufficient funds"
  failure. Reporting must handle negative balances. Locked in by
  `TransactionControllerTest.*_moreThanBalance_*`.

> [!warning] Model vs code
> The drawio models don't say a name is trimmed and never blank.
> [[Model vs Code]] N21.

## Relationships

- [[App User]] `1 ──< owns >──* ` Account.
- Account `1 ──< is source/target of >──* ` [[Transaction]] (via `from` / `to`
  on [[Expense]], [[Income]], [[Transfer]]).
- Account `1 ──< has >──1..*` [[Balance Check]].

## Rationale

- **Derived balance** (author's decision, 2026-12-04). Full reasoning on
  [[Balance Check#Rationale]]: a stored balance made every transaction
  write across aggregates and needed locks and commit / reverse.
- **Default accounts are a convenience** (author's decision, 2026-10-24):
  a new user can record a transaction without first creating an account.
  The currency is an argument, not fixed, because an account's currency
  never changes; `THB` is the default so callers that don't pass one keep
  working. It is `Currency!` with a default, so an explicit `null` is a
  validation error rather than a server error.
- **Hard delete, no archived flag.** An archived account would still hold
  its name, blocking a new account of the same name.
- **Names are unique ignoring case** (author's decision, 2026-10-24):
  "cash" next to "Cash" is almost always a typo, not a second account.
  Recasing an account's own name is allowed. V9 renamed accounts that
  already clashed — the oldest keeps its name, the rest get a ` (n)`
  suffix — because accounts hold balances and can't be merged.
- **Names are trimmed and never blank** (bug found by ledger-app,
  2026-10-24). Surrounding whitespace is invisible in the app, so
  " Wallet " next to "Wallet" looked like a duplicate. The rule is shared
  with [[Category]] and runs on construction and in the `name` setter; a blank name
  is `BAD_REQUEST` / `BLANK_NAME`. V10 trimmed stored names, renamed
  blank ones to "Unnamed" and resolved the clashes as V9 does.
- **Transfers are rewritten, not cascaded.** Deleting a transfer would
  change R's balance. One-sided on R keeps it: the money really moved.
- **Rewritten in place, keeping `id`**, like patches (see
  [[Transaction Lifecycle#Rationale]]). Hibernate can't change an entity's
  class and the ID is `GENERATED ALWAYS`, so
  `TransactionReplacerImpl.replace` inserts the replacement as its own row,
  copies its columns onto the old row with native SQL, and deletes the
  temporary row (each rewrite uses up one sequence value). The "which side
  survives" rule stays in the domain (`Transfer.withoutAccount`).
- **A domain service, in the transaction module.** Deletion spans the
  account and its transactions, so neither entity owns it, and entities
  stay free of repositories. `AccountDeletion` sits in
  `domain/transaction/` because that module already depends on
  `domain/`; putting it beside `Account` would make the two modules
  depend on each other.
- **Leaving the transactions without an account was rejected.** The FKs and
  CHECK constraints need an account on every [[Expense]] / [[Income]], and
  such a row would belong to no balance.

## Open questions

- Should overdraft be bounded (zero floor or a per-account limit)?
  Currently unbounded.
- **Moving transactions on delete** (possible future feature): let the user
  pick an account X to receive the deleted account's expenses and incomes
  instead of deleting them, X's balance changing by their net effect. It
  would need X in the same currency. Not built (author's decision,
  2026-10-18).
- No concept of account "type" (cash, bank, credit). Out of scope for now.
