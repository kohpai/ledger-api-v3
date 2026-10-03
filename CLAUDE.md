# ledger-api-v3

Kotlin / Spring Boot / JPA / GraphQL expense ledger, built DDD + TDD.

## Commands

- `./gradlew test` — full suite; integration tests need Docker
  (Testcontainers Postgres).
- `./gradlew ktlintCheck` — lint (80-column limit).

## Domain knowledge base

`Ledger/` is an Obsidian wiki of the domain model and design decisions.
Read `Ledger/_schema.md` before editing it. Update it as part of every
domain or design change (affected pages, `index.md`, `log.md`, an ADR for
decisions) — not as a follow-up.

## Design conventions

- Behaviour that varies by transaction type is polymorphic. No
  `when (tx) { is Expense -> … }` / `is` checks in controllers or services.
- Domain classes hold domain behaviour only. Persistence and infra concerns
  (locking, loading, mapping) live in repositories and queries, even at the
  cost of coupling to the schema.

## Testing

- TDD: write the failing test first.
- Mirror every test case across Expense, Income and Transfer — in the
  domain tests and in `TransactionControllerTest`.
