---
type: concept
status: draft
updated: 2026-10-24
tags: [concept, glossary, ubiquitous-language]
sources:
  - src/main/kotlin/org/forestware/expenseledger/domain/
  - src/main/resources/graphql/schema.graphqls
---

# Ubiquitous Language

The vocabulary of the ledger domain. Terms used in code, GraphQL, and these
pages should match this list. If a synonym creeps in, resolve it here.

| Term | Meaning | Not to be confused with |
|---|---|---|
| **Account** | A named pot of money in one currency, owned by a user. [[Account]] | A bank account (no external linkage); an [[App User]] |
| **Balance** | The current [[Money]] held in an [[Account]]. Can be negative. | |
| **Money** | An amount + a [[Currency]]. Value object. [[Money]] | A bare number / `BigDecimal` |
| **Currency** | One of USD, THB, EUR, JPY. [[Currency]] | Locale, country |
| **Transaction** | A recorded, reversible money movement. [[Transaction]] | A database/JPA transaction — unfortunate name clash, see note below |
| **Expense** | Money leaving one account. [[Expense]] | "Withdrawal" (the GraphQL verb is `withdraw`) |
| **Income** | Money entering one account. [[Income]] | "Deposit" (the GraphQL verb is `deposit`) |
| **Transfer** | Money moving between two accounts, converting if needed. [[Transfer]] | A same-currency-only move — cross-currency is in scope |
| **Converted amount** | The receiving-side [[Money]] of a cross-currency [[Transfer]]. | The source `amount` |
| **Commit** | Apply a transaction's movement to balances. Idempotent. [[Transaction Lifecycle]] | A DB commit, or persisting (`save`) |
| **Reverse** | Undo a transaction's movement; done right before deleting it. [[Transaction Lifecycle]] | DB rollback |
| **Occurred at** | When the money moved. [[Transaction]] | Entry time (differs when back-dated) |
| **Category** | A per-user label on a transaction. [[Category]] | Account type (does not exist) |
| **Category type** | Which transaction types a [[Category]] suits: `ANY`, `EXPENSE`, `INCOME`, `TRANSFER`. A picker hint, never validated. | [[Transaction]] type (what a transaction *is*) |
| **Other** | The sentinel default [[Category]] for uncategorised transactions. | `null` — the model uses the "Other" row, not null |
| **App User** | The tenant; owns all data. [[App User]] | The OIDC identity provider's user (that is `providerUserId`) |
| **Initialize (a user)** | Seed the default categories and accounts, flip `isInitialized`. [[App User]] | Auto-provisioning the `AppUser` row (happens earlier, in a filter) |
| **Overdraft** | A negative [[Account]] balance. Allowed. | An error condition — it is not one here |

## Name clash: "transaction"

`Transaction` is a domain entity **and** the code leans heavily on Spring's
`@Transactional`. In these pages, "transaction" unqualified means the domain
entity. Database/framework transactions are always called "DB transaction" or
"`@Transactional` boundary".
