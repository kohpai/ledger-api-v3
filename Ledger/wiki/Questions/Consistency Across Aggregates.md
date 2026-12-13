---
type: concept
status: draft
updated: 2026-12-04
tags: [question, aggregate, consistency, design]
sources:
  - conversation 2026-12-04
  - commit 8ba7c6a (drop the stored balance)
  - src/main/kotlin/org/forestware/expenseledger/domain/transaction/AccountDeletion.kt
  - src/main/kotlin/org/forestware/expenseledger/graphql/AccountController.kt
---

# Consistency Across Aggregates

**Question** (author, 2026-12-04): deriving the balance made the problem go
away, but that trick won't always be available. Then we end up with two
aggregates working closely together that need a single transaction, right?

**Answer:** partly. Two aggregates sometimes have to cooperate, but a
shared database transaction is only one way to handle it, and the last
one to reach for.

## Dissolve the coupling first

The derived balance ([[Balance Check#Rationale]]) worked because the
state both aggregates shared can be computed from data that already
exists. A [[Transaction]] now writes nothing to its [[Account]], so
nothing needs coordinating. Look for this first. It works whenever the
shared state is derivable, but not always.

## When it can't be dissolved

Ask: **must the rule hold the moment the command commits, or is it
enough that it holds soon after?**

1. **It must hold at commit (a true invariant).** Suspect the boundary
   first: an invariant enforced atomically usually belongs inside one
   aggregate, so move the rule or merge the aggregates. If two aggregates
   stay, changing both in one transaction is a deliberate rule-break.
   It is acceptable in a monolith on one Postgres, where the only cost is
   contention. That cost is what the stored balance had: lock ordering
   (the old W1), deadlock risk and lost-update races.
2. **It can hold eventually.** One aggregate commits and publishes a
   domain event, and a handler updates the other aggregate in its own
   transaction. Each transaction touches one aggregate. The price is a
   window where the two disagree, plus retries and idempotent handlers.

**Choosing between them** (Vernon's "whose job is it?"): if the user who
issued the command expects to see the other aggregate change at once,
use a transaction. If another user or the system is responsible for it,
use eventual consistency.

So the order is: dissolve the coupling, then question the boundary, then
consider eventual consistency. A shared transaction is a documented
exception.

## In this codebase

- **Dissolved:** balances ([[Balance Check]]). A transaction no longer
  writes across aggregates.
- **Deliberate exception:** deleting an account. `AccountDeletion.delete`
  rewrites or deletes the account's transactions and then deletes the
  account. It runs inside the single `@Transactional` `deleteAccount`
  mutation (`AccountController.kt:100`). That's the right choice for this
  case: the user who deletes the account expects its transfers to be
  rewritten at once, and the FKs need an account on every [[Expense]] /
  [[Income]] (see [[Account#Rationale]]).

## References

- Eric Evans, *Domain-Driven Design: Tackling Complexity in the Heart of
  Software* (2003), Part II, ch. 6 "The Life Cycle of a Domain Object",
  section **Aggregates** (about pp. 125–135 in the first edition). The
  key passage is near the start of the section: any rule that spans
  aggregates is not expected to be up to date at all times, and is
  resolved by event processing, batch processing or other update
  mechanisms within some specified time. Invariants inside an aggregate
  are enforced when each transaction completes.
- Vaughn Vernon, *Implementing Domain-Driven Design* (2013), ch. 10
  "Aggregates": "Model True Invariants in Consistency Boundaries", "Use
  Eventual Consistency Outside the Boundary", "Ask Whose Job It Is" and
  "Reasons to Break the Rules". The decision rule above and the accepted
  exceptions come from here, not from Evans. Evans' 2003 book predates
  domain events as a named pattern; they appear in his later *DDD
  Reference* (2015).
