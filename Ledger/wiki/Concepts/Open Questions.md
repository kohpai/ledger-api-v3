---
type: concept
status: draft
updated: 2026-12-04
tags: [concept, open-questions, roadmap]
---

# Open Questions

Aggregated from the individual pages. Resolve by writing the answer and its
reasoning into the owning page, then trimming it here and from that page's
"Open questions" section.

## From the compare against the original model (2026-09-02)

Full analysis in [[Model vs Code]]. Needing an author call:

- **M5 — currency set.** Original left `Currency` open-ended; code fixed it to
  `USD, THB, EUR, JPY`. Confirm that closed set is intended.
- **O4 — banking-API auto-record.** Integration backlog; feeds the same
  [[Transaction]] model.

## Decided, not yet implemented

- **Pre-T6 self-transfers** → if a database holds `TRANSFER` rows with
  `from_account_id = to_account_id`, a new migration removes them. Not yet
  checked. See [[Transfer]] open questions.
- **User deletion** → deleting an [[App User]] deletes all their data.
  Mechanism undecided (DB cascade vs explicit erasure). [[Model vs Code]] G5.
- **`RlsAspect` silent no-op** → recommendation: fail fast. See
  [[Model vs Code]] I3 — pending author confirmation there is no
  pre-provision `@Transactional` path.
- **`Money.hashCode`** → will be added, normalising `BigDecimal` scale to
  match the scale-insensitive `equals`. [[Model vs Code]] D2a.
- **Derived balances with balance checks** (2026-12-04) → an [[Account]]'s
  balance is no longer stored. A `BalanceCheck` (account, `balance`, `at`)
  records a counted balance; the opening balance is the first check, and
  `patchAccount(balance)` adds one dated now. Balance at T = latest check
  at or before T + transactions after it up to T. A check's `expected`
  and `adjustment` (`balance − expected`) are computed on read, so a
  backdated transaction before a check shrinks or grows its adjustment
  rather than today's balance. Checks are hidden from `transactions`;
  `Account.balanceChecks` lists them, newest first. Removes commit /
  reverse, snapshots and W1's locking, which resolves the two
  [[#Concurrency]] questions below. Details:
  - **Why stored balances go:** a transaction writing up to four
    accounts' balances is a write across aggregates, which forced lock
    ordering into every mutation. Why the adjustment is computed rather
    than stored: a count is the truth at its time, so a transaction
    dated before it was already in the count.
  - **Balance flow:** an expense subtracts from `from`; an income adds
    to `to`; a transfer subtracts `amount` from `from` and adds
    `coalesce(convertedAmount, amount)` to `to`.
  - **Ties:** a check is the balance after everything up to and
    including `at`; a transaction with `occurredAt = at` counts before
    it.
  - **`expected`** = previous check's `balance` + the flow after it, up
    to and including `at`. The opening check has `expected` and
    `adjustment` null. A zero adjustment is still listed.
  - **GraphQL:** `Account.balanceChecks(first: Int!, after: String):
    BalanceCheckConnection!` (same cursor style and row limit as
    `transactions`); `type BalanceCheck { id: ID!, at: String!,
    balance: Money!, expected: Money, adjustment: Money }`, `at` in the
    `occurredAt` format. `Account.balance` becomes computed.
    `createAccount` and `patchAccount` keep their signatures.
  - **Migration:** each account gets an opening check with `balance` =
    stored balance − the flow of all its transactions, dated before its
    first transaction (or now if it has none); then the stored balance
    column is dropped. Every current balance is unchanged.
  - **Indexes:** `(from_account_id, occurred_at)` and
    `(to_account_id, occurred_at)` including the amounts; checks
    `(account_id, at)`. Benchmarked 2026-12-04 without `occurred_at`
    (1 ms per account at 100k rows); re-measure.
  - **Build order:** (1) `BalanceCheck` + balance computation; (2)
    computed `Account.balance`, checks from `createAccount` /
    `patchAccount`; (3) migration; (4) `Account.balanceChecks`; (5)
    remove commit / reverse, snapshots, locking; (6) wiki pages and the
    domain-model review.

## Transactions

- **"Complex transactions"** (old roadmap): new [[Transaction]] subclass, or a
  composite? Undecided. — [[Domain Model Overview]]
- `convertedAmount` is not sanity-checked against `amount` (no rate bounds). —
  [[Multi-Currency Transfer]]

## Concurrency

- **One operation, several aggregates.** Every entity is its own aggregate,
  yet `commit()` / `reverse()` on a [[Transaction]] change the balances of
  up to two [[Account]]s in the same DB transaction. Should the model state
  this as a rule (beside A1: a transaction and its accounts' balances change
  atomically), or keep it implicit in W1's locking? Ties into implicit
  locking below. — [[Transaction]]

- **Implicit locking** (wanted, not scheduled). Today every balance-changing
  mutation is correct only because its controller remembers to lock the
  accounts / transaction row first ([[Invariants]] W1). Make locking
  implicit so a new mutation cannot forget it. Mechanism undecided.

## Accounts & balances

- Should overdraft be bounded (zero floor / per-account limit)? —
  [[Account]]
- Deleting a [[Category]] could later let the user pick which category
  its transactions move to, instead of always "Other". Possible future
  feature, not scheduled. — [[Category#Open questions]]
- Deleting an [[Account]] could later offer to move its expenses and
  incomes to another account instead of deleting them. Possible future
  feature, not scheduled. — [[Account#Open questions]]
- No account "type" concept (cash / bank / credit).
- A `note` on a balance check, recording why it was made (e.g. "counted
  after the trip"). Future improvement, not scheduled.
- `deleteBalanceCheck`: the next check's `expected` would then start from
  the one before it. Future improvement, not scheduled.

## Currency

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
