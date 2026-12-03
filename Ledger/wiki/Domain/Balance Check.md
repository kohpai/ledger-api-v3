---
type: entity
status: draft
updated: 2026-12-04
tags: [domain, account, balance]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/BalanceCheck.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/ReconciledBalanceCheck.kt
  - src/main/kotlin/org/forestware/expenseledger/domain/BalanceCheckRepository.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/AccountController.kt
  - src/main/resources/db/migration/V11__add_balance_check.sql
  - src/main/resources/db/migration/V12__open_balance_checks.sql
  - src/main/resources/db/migration/V14__cover_user_id_in_flow_indexes.sql
  - src/test/kotlin/org/forestware/expenseledger/domain/BalanceCheckTest.kt
  - src/test/kotlin/org/forestware/expenseledger/domain/ReconciledBalanceCheckTest.kt
  - src/test/kotlin/org/forestware/expenseledger/db/OpenBalanceChecksMigrationTest.kt
  - conversation 2026-12-04 (derived balances with balance checks)
---

# Balance Check

## Definition

A counted balance of an [[Account]] at a time: "on `at`, this account held
`balance`". It is the balance after everything up to and including `at`.
An account's first check is its **opening balance**; a later one is a
**correction**. The name is provisional (author, 2026-12-04).

An account's balance is not stored. It is its latest check plus the
transactions after it — see [[#Balance]].

> [!warning] Model vs code
> Neither diagram has a Balance Check or B1–B4. [[Model vs Code]] N23.

## Classification

Entity (`BalanceCheck`), identity the generated `id`. It belongs to one
account and is part of the account's history, like a [[Transaction]], but
moves no money. It is never edited. It is deleted only with its account
(`ON DELETE CASCADE`, V11).

`ReconciledBalanceCheck` is a value object: a check as read, beside the
balance the history `expected` at its time.

## State

| Attribute | Type | Notes |
|---|---|---|
| `id` | `Long?` | DB identity |
| `account` | [[Account]] | Column `account_id` |
| `balance` | [[Money]] | The counted balance, in the account's currency. Columns `balance` / `currency` |
| `at` | `Instant` | Defaults to now, truncated to the microsecond as Postgres stores it. Column `at TIMESTAMPTZ` |

`ReconciledBalanceCheck` adds, computed on read:

| Attribute | Type | Notes |
|---|---|---|
| `expected` | [[Money]]? | The previous check's `balance` plus the flow after it, up to and including `at`. Null for the opening check |
| `adjustment` | [[Money]]? | `balance − expected`: what the count corrected. Null for the opening check; zero when nothing was missing, and still listed |

`user_id` is on the table (trigger-set, RLS-enforced), not on the class.
See [[Tenant Isolation]].

## Balance

**Balance flow.** An [[Expense]] subtracts `amount` from `from`; an
[[Income]] adds `amount` to `to`; a [[Transfer]] subtracts `amount` from
`from` and adds `convertedAmount ?: amount` to `to`. With single-table
inheritance this is one rule over the columns, with no branch on the type:
`to_account_id` receives `coalesce(converted_amount, amount)`,
`from_account_id` gives `amount`.

**Account balance** (`Account.balance`) = the latest check (by `at`, then
`id`) + the flow of the account's transactions with `occurredAt > at`. No
upper bound: a future-dated transaction counts as soon as it is recorded.

**Ties.** A transaction with `occurredAt = at` is already in the check: it
counts before it. Covered by `TransactionControllerTest.*_atBalanceCheck_alreadyInTheCheck`.

**Backdating.** A transaction dated before the latest check doesn't move
`Account.balance`: the count already included it. It changes the
`expected` and `adjustment` of the check after it instead
(`TransactionControllerTest.*_beforeOpeningBalance*`).

Both are computed in SQL by `BalanceCheckRepository`
(`BalanceCheckRepository.kt:48`, `:87`), not loaded into the domain: an
account's history can be long, and the sums run as index-only scans on
`(from_account_id, occurred_at)` and `(to_account_id, occurred_at)`
covering the amounts and `user_id` (V11, V14). Measured 2026-12-04 at
100k transactions over 20 accounts, as an RLS-bound role: 2.5 ms for 20
balances, 1.6 ms for one account's 13 checks with adjustments.

## Behavior

| Operation | Guarantee |
|---|---|
| constructor | Throws `CurrencyMismatchException` if `balance` is not in the account's currency (`BalanceCheck.kt:42`) |
| `ReconciledBalanceCheck.adjustment` | `balance − expected`, null without `expected` |

GraphQL:

- `createAccount(name, balance)` saves the account and its opening check,
  dated now. `initializeUser` opens each default account with a zero
  check.
- `patchAccount(id, balance)` adds a check dated now. It is the only way
  to record one; there is no separate mutation.
- `Account.balance: Money!` is resolved for a whole page of accounts in
  one query (`@BatchMapping`, `AccountController.kt:52`).
- `Account.balanceChecks(first: Int!, after: String):
  BalanceCheckConnection!` lists the checks newest first, with the cursor
  style and row limit of `transactions` (`AccountController.kt:61`).
  `type BalanceCheck { id, at, balance, expected, adjustment }`; `at` is
  in the `occurredAt` format.

Checks are not transactions: `transactions` never lists them.

## Invariants

- **B1** A check's `balance` is in its account's currency.
- **B2** Every account has a check: `createAccount` and `initializeUser`
  open one, V12 opened one for every account that existed. The balance
  query joins on it.
- **B3** `Account.balance` = latest check + the flow after it; a
  transaction at a check's time is in the check.
- **B4** `expected` and `adjustment` are computed on read, never stored.

See [[Invariants#Balances]].

## Relationships

- [[Account]] `1 ──< has >──1..*` Balance Check.
- [[App User]] `1 ──< owns >──*` Balance Check.

## Rationale

- **Why stored balances went** (author's decision, 2026-12-04): a
  transaction writing up to four accounts' balances (two before a patch,
  two after) is a write across aggregates. It forced lock ordering into
  every mutation (the old W1) and a commit / reverse protocol with
  snapshots into [[Transaction]]. A derived balance has nothing to race
  on and nothing to undo. What to do when such coupling can't be
  dissolved: [[Consistency Across Aggregates]].
- **Why the adjustment is computed, not stored** (author's decision,
  2026-12-04): a count is the truth at its time, so a transaction dated
  before it was already in the count. Backdating one shrinks or grows the
  adjustment of the check after it rather than today's balance. The
  author chose this knowing that a backdated transaction changes an
  earlier check's adjustment instead of the current balance.
- **`patchAccount(balance)` records a check** instead of overwriting a
  balance, so a correction keeps its history: reports can tell the
  counted correction (the adjustment) apart from recorded transactions.
- **Computed in SQL, not in the domain.** Loading an account's whole
  history to fold it in Kotlin would cost a page of accounts a full
  history read each. The rule is short (above) and sits in the
  repository, coupled to the schema, as the design conventions allow.
- **No upper bound on `Account.balance`.** Today's balance includes a
  future-dated transaction, as it did when balances were stored.
  Bounding it at now would hide a recorded payment until its date.
  Implementer's reading of the design; not confirmed by the author.
- **Keep the time bound a bare `occurred_at > c.at`.** Under row-level
  security Postgres won't apply a wrapped bound (`coalesce`, `OR`) as an
  index condition ahead of the policy, so the sum scans the account's
  whole history (31 ms instead of 2.5 ms in the benchmark above). That is
  why B2 is relied on instead of a left join.

## Open questions

- A `note` on a check ("counted after the trip"). Future improvement, not
  scheduled.
- `deleteBalanceCheck`: the next check's `expected` would then start from
  the one before it. Future improvement, not scheduled.
- See also [[Open Questions#Accounts & balances]].
