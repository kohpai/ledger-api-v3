---
type: decision
decision: 3
outcome: accepted
status: reviewed
updated: 2026-10-04
tags: [decision, transaction, lifecycle]
sources:
  - src/main/kotlin/org/forestware/expenseledger/graphql/TransactionController.kt
  - src/test/kotlin/org/forestware/expenseledger/graphql/TransactionControllerTest.kt
  - conversation 2026-09-02
---

# 0003 — Roll back deletes the transaction row

**Outcome:** accepted. Confirmed intentional by the author on 2026-09-02.

> [!note] Renamed 2026-10-04
> [[0008-transactions-apply-on-record]] removed the commit/rollback lifecycle.
> The mutation is now `deleteTransaction(id): ID!` (`reverse()` then
> delete). The decision below — no record survives — is unchanged; the
> context describes the code as it was.

## Context

The domain [[Transaction Lifecycle]] models `rollBack()` as returning a
committed transaction to the UNCOMMITTED state (`committedAt` back to `null`).
The GraphQL `rollBack(transactionId)` resolver goes further:

```kotlin
tx.rollBack()            // reverse balances, clear committedAt
val saved = repo.save(tx)
repo.delete(saved)       // remove the row entirely
return saved
```

After a rollback there is **no persisted record** that the transaction ever
existed. `transaction(id)` afterwards returns `RESOURCE_NOT_FOUND`
(tests `rollBack_existing*_*Balance*` + `assertNotExist`).

## Decision

A rolled-back transaction is deleted, not retained. The only durable effect
of a rollback is the corrected [[Account]] balance(s).

**Rationale (author, 2026-09-02):** this is a personal expense ledger and may
not gain enough traction to justify the cost of an audit trail. A mistaken
entry should simply disappear once reversed.

## Consequences

- No audit trail: you cannot later see that money moved and was reversed.
- Balances are corrected, which is the user-visible essential.
- The value returned by the mutation (`committedAt == null`, row already
  removed) is a transient object — callers should treat the mutation as
  "reversed and gone", not "here is the updated transaction".
- [[Transaction Lifecycle]] carries a note that the persisted model
  deliberately stops short of the domain state machine here.

## Revisit if

- The product gains traction and users need reversal history, or
- regulatory / accounting requirements appear.

Then reconsider: soft rollback (`rolledBackAt`, excluded from balance
projections) or a linked reversing entry.

## Alternatives considered

1. **Soft rollback** — keep the row, add `rolledBackAt`, exclude from balance
   projections. Preserves history. Deferred (see "Revisit if").
2. **Reversing entry** — leave the original, append an inverse transaction
   linked to it (classic double-entry style). Deferred.
