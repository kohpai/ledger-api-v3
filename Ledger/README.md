# Ledger — the LLM Wiki for ledger-api-v3

This folder is an [Obsidian](https://obsidian.md) vault. Open it as a vault
named **Ledger**. It is a persistent, compounding knowledge base about the
**domain model** of this GraphQL server, maintained by an LLM agent and read
by a human.

## Why this exists

The project is built with **DDD** (domain-driven design) and paced with
**TDD**. The domain model is the important artifact, and it currently lives
scattered across Kotlin classes, Flyway migrations, tests, git history, and
Confluence. This vault pulls that into one interlinked place that sits *next
to the code* so the model and the design stay in close proximity.

It is not RAG. The agent does not re-derive the model on every question. It
compiles the model once into pages here and then keeps them current as the
code and our design conversations evolve.

## Layers

| Layer           | Where                                                                                                                                                                                                                                       | Who owns it               |
|-----------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------|
| **Raw sources** | `raw/` — human-authored source documents (design notes, diagrams) that have no home in the codebase. Plus the codebase, migrations, tests, git log, GraphQL schema, and our design conversations. Immutable from the vault's point of view. | The human / the repo      |
| **The wiki**    | `wiki/` — every page here: domain pages, concept pages, `index.md`, `log.md`.                                                                                                                                                               | The LLM agent             |
| **The schema**  | `_schema.md` (at the vault root) — conventions and workflows the agent follows.                                                                                                                                                             | Human + agent, co-evolved |

```
Ledger/
  README.md        ← you are here
  _schema.md       ← agent conventions + workflows
  raw/             ← immutable source docs (your material)
    domain-model-original.md
    attachments/
  wiki/            ← everything the agent writes
    index.md  log.md
    Domain/  Concepts/  Questions/
```

## Where to start

- [[index]] — catalog of every page.
- [[Domain Model Overview]] — the big picture.
- [[log]] — what happened when.
- [[_schema]] — how the vault is organised and maintained.

## Ground rule

You (the human) curate sources, steer, and ask questions. The agent does the
writing, cross-referencing, filing, and bookkeeping. If you find yourself
hand-editing pages often, that is a signal to update [[_schema]] instead.
