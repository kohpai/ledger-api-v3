---
type: entity
status: draft
updated: 2026-12-04
tags: [domain, account, aggregate-root]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/Account.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/AccountTest.kt
  - src/main/resources/db/migration/V1__init.sql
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
---

# Account

## Definition

A named pot of money belonging to one [[App User]], denominated in a single
[[Currency]]. Money enters an account through [[Income]] or the receiving side
of a [[Transfer]], and leaves through [[Expense]] or the sending side of a
[[Transfer]].

## Classification

Entity, and the aggregate root for balance changes. Its identity is the
generated `id`. Two accounts are equal when `id`, `name`, and balance all
match (`Account.equals`, `Account.kt:61`).

> [!warning] Model vs code — open (low priority)
> `equals` is overridden (on `id` + `name` + `_balance`) but `hashCode` is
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
| `balance` | [[Money]] | Exposed read-only; backed by private `_balance` |

The `balance` column is `NUMERIC(19, 4)`; the currency is stored as text
alongside it (embedded [[Money]]).

`user_id` exists in the table but not on the Kotlin class — it is set by a DB
trigger and enforced by RLS. See [[Tenant Isolation]].

## Default accounts

`DefaultAccounts` (an `object` in `Account.kt`) defines the starter set
seeded when a user calls `initializeUser(currency)`: `Cash` and `Bank`,
both with a zero balance in that currency (`THB` when omitted).

Unlike the default [[Category]] "Other", nothing depends on them: they are
plain accounts the user can rename, correct or delete. Users initialized
before 2026-10-24 have none (`initializeUser` is a no-op for them).

## Behavior

| Operation | Guarantee |
|---|---|
| `deposit(amount: Money)` | Adds `amount` to the balance. Throws `CurrencyMismatchException` if `amount.currency` differs from the account's currency. |
| `withdraw(amount: Money)` | Subtracts `amount`. Same currency check. **Does not** check for sufficient funds — the balance can go negative. |
| `correctBalance(balance: Money)` | Overwrites the balance, as a manual correction. Same currency check, so the currency still never changes. |

`deposit` / `withdraw` mutate in place. Callers are the [[Transaction]]
subclasses during `commit()` / `reverse()`, never GraphQL controllers
directly. `patchAccount` sets `name` and calls `correctBalance`.

`name` has no setter method (see [[Transaction#Rationale]]); the balance
does, because a balance normally changes only through `deposit` /
`withdraw`, so overwriting it is its own domain action.

### Patching

> [!warning] Model vs code
> `correctBalance()` is not in Transaction.drawio's Account box, nor is
> the balance-correction rule. [[Model vs Code]] N17.

`patchAccount(id, name, balance): Account!` renames the account and/or
corrects its balance; omitted arguments stay unchanged. It locks the
account first (W1): Hibernate writes every column, so an unlocked rename
would write back the balance it read, losing concurrent withdraws
(`TransactionConcurrencyTest.patchAccount_renameConcurrentWithWithdraws_noLostUpdates`).
A `balance` in another currency is `CURRENCY_MISMATCH`; a name already in
use is `NAME_TAKEN` (as on `createAccount`). Either error leaves the account
unchanged. `AccountController.patchAccount`.

### Deletion

`deleteAccount(id)` is a hard delete, allowed even when transactions
reference the account. In one DB transaction, each transaction touching
the account is replaced by what `withoutAccount(account)` returns
([[Transaction]]):

- [[Expense]] / [[Income]] on it → deleted. No balance is reversed: the
  only balance involved is the one being deleted.
- [[Transfer]] with the other account R → rewritten in place as an
  [[Expense]] (R was `from`) or [[Income]] (R was `to`) on R, in R's
  currency (`convertedAmount` when R was a cross-currency `to`). It keeps
  its `id`, category, description and `occurredAt`. R's balance is
  unchanged, and its history still adds up to it (L8).

It returns the deleted `id`. Locking: the rows that reference the
account, then the account, then those rows again to catch any created
while waiting (W1). The `AccountDeletion` domain service runs it; an
unknown or foreign account is `AccountNotFoundException`
(`RESOURCE_NOT_FOUND`).

> [!warning] Model vs code
> The `AccountDeletion` domain service is not in Transaction.drawio,
> which draws no services. [[Model vs Code]] N18.

## Invariants

- An account's currency never changes after creation. (No operation sets
  it; `correctBalance` refuses another currency.)
- Every deposit/withdraw must match the account's currency. See
  [[Invariants#Currency consistency]].
- Balance may be negative (overdraft). The ledger records reality even when
  it goes below zero — expenses entered out of order, credit-like accounts,
  genuine overdrafts — so the API has no "insufficient funds" failure.
  Reporting must handle negative balances. Locked in by
  `AccountTest.withdraw_insufficientBalance_negativeBalance`.

> [!warning] Model vs code
> The drawio models don't say a name is trimmed and never blank.
> [[Model vs Code]] N21.

## Relationships

- [[App User]] `1 ──< owns >──* ` Account.
- Account `1 ──< is source/target of >──* ` [[Transaction]] (via `from` / `to`
  on [[Expense]], [[Income]], [[Transfer]]).
- Account holds one [[Money]] as its balance.

## Rationale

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
  either change R's balance (reverse) or leave R's history not adding up
  to its balance (no reverse). One-sided on R keeps both: the money really
  moved.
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

- **Balance corrections are allowed** (author's decision, 2026-10-18), so
  a balance is the opening balance plus history only until the first
  correction. A correction leaves no transaction behind; reports can't
  tell it apart from history.

## Open questions

- Should `withdraw` enforce a floor (zero, or a per-account overdraft limit)?
  Currently unbounded.
- **Moving transactions on delete** (possible future feature): let the user
  pick an account X to receive the deleted account's expenses and incomes
  instead of deleting them, X's balance changing by their net effect. It
  would need X in the same currency. Not built (author's decision,
  2026-10-18).
- No concept of account "type" (cash, bank, credit). Out of scope for now.
