# ledger-api-v3

**ledger-api-v3** is the backend for Forestware Ledger, a personal finance
tracker. It serves a GraphQL API where authenticated users can:

- manage **accounts** (with balances) and **categories**
- record **expenses**, **incomes** and **transfers** between accounts,
  including currency conversion on transfers
- page, sort and filter their transaction history (cursor-based connections)

Built with Kotlin, Spring Boot, Spring for GraphQL, JPA and PostgreSQL.
Flyway manages the schema migrations. Requests are authenticated with OAuth2
JWTs, and OpenBao (a Vault-compatible secrets manager) issues the database
credentials. The code follows domain-driven design and test-driven
development, and an Obsidian wiki in `Ledger/` documents the domain model.

## Development

- `./gradlew test` runs the full test suite. The integration tests need
  Docker (Testcontainers Postgres).
- `./gradlew ktlintCheck` runs the linter.

The GraphQL schema is in `src/main/resources/graphql/schema.graphqls`.

## License

[MIT](LICENSE)
