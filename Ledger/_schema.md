---
type: meta
status: authoritative
updated: 2026-12-13
tags: [meta, schema]
---

# _schema — how this vault works

This is the configuration file for the LLM agent maintaining the Ledger vault.
It is the equivalent of the schema document described in the LLM Wiki pattern.
Human and agent co-evolve it. When a workflow keeps going wrong, fix it here.

## Purpose and scope

The vault documents the **domain model** of `ledger-api-v3` as it is now:
its concepts, its invariants, the reasoning behind its current shape, and
how it maps to the code. It is a companion to the code, not a replacement
for it. It is not a history: when the model changes, rewrite the affected
pages; git keeps the old versions. Runtime/infra concerns (Helm charts, CI, Containerfile)
are out of scope unless they shape the domain.

The reader is a developer who knows Kotlin, Spring, JPA, and GraphQL. Pages do
not need to re-explain those. They explain *this* model: its concepts, its
invariants, and the reasoning.

## Directory layout

```
Ledger/
  README.md        — what the vault is (for humans)
  _schema.md       — this file
  raw/             — RAW SOURCES: human-authored. Immutable. The agent
                     reads, never edits.
    domain-models.drawio — the author's domain model; the only source of
                     truth for intent
  wiki/            — THE WIKI: everything the agent writes
    index.md         — catalog of every page, grouped by kind
    log.md           — append-only chronological record
    Domain/          — one page per domain concept (entity / value object / aggregate)
    Concepts/        — cross-cutting ideas, invariants, lifecycles, glossary
    Questions/       — filed answers to questions worth keeping
    assets/          — images the agent creates (on demand)
```

**`raw/` vs `wiki/`** is the hard line: `raw/` is what the human brings in and
the agent must not touch; `wiki/` is agent-owned and rewritten freely.
`README.md` and `_schema.md` sit at the vault root because they describe the
whole setup. Obsidian resolves `[[Wikilinks]]` by basename, so pages link
across folders without paths.

## Page conventions

- **One concept per page.** Page titles are Title Case. Filenames match the
  title (Obsidian resolves `[[Wikilinks]]` by title).
- **Every page starts with YAML frontmatter:**

  ```yaml
  ---
  type: entity | value-object | aggregate | concept | overview | index | log | meta
  status: draft | reviewed | authoritative
  updated: YYYY-MM-DD
  tags: [domain, ...]
  sources:
    - src/main/kotlin/.../Foo.kt
    - src/test/.../FooTest.kt
    - commit <sha> / conversation 2026-09-02 / confluence <link>
  ---
  ```

  `status` meaning:
  - `draft` — written by the agent from code alone, not yet checked by a human.
  - `reviewed` — a human has read it and it matches their intent.
  - `authoritative` — reviewed *and* it is the reference the team defers to.
- **Cross-reference liberally** with `[[Page Name]]`. A link to a page that
  does not exist yet is fine — it is a to-do marker.
- **Cite the code.** Reference implementation as `path:line`. These render as
  plain text here but stay greppable and are clickable in the agent's editor.
- **Flag divergence.** Where the model as designed differs from the code as
  written, add a `> [!warning] Model vs code` callout on the page *and* a row
  in [[Model vs Code]]. Never silently paper over a mismatch.
- **Prose wraps at ~80 columns** where it does not get ugly.

### Domain page shape

Use these sections (drop the ones that do not apply):

1. **Definition** — one paragraph: what this concept is in the ubiquitous
   language.
2. **Classification** — entity / value object / aggregate root, and which
   aggregate it belongs to.
3. **State** — attributes and what each means. Note persistence mapping only
   when it is surprising.
4. **Behavior** — the operations it exposes and what they guarantee.
5. **Invariants** — rules that must always hold. Link to [[Invariants]].
6. **Relationships** — links to other domain pages, with cardinality.
7. **Rationale** — why the current design, and any rejected alternative a
   reader would otherwise propose. Current state only; no change history.
8. **Open questions** — unknowns, suspected gaps, roadmap items.
9. **Sources** — already in frontmatter; repeat inline only for precise
   `path:line` pointers.

## Operations

### Ingest

Trigger: a code change lands, a migration is added, or we have a design
conversation that settles something.

1. Read the source(s) fully.
2. Discuss the key takeaways with the human (short).
3. Create or update the affected Domain/Concepts pages. A single change often
   touches several pages — follow the `[[links]]`. Put the reasoning for a
   decision in the owning page's **Rationale**, replacing what it supersedes.
4. Update [[index]].
5. Append one entry to [[log]].
6. Bump `updated:` and, if a human confirmed intent, `status:` on every page
   touched.

### Query

Trigger: the human asks a question.

1. Read [[index]] first, then drill into the relevant pages.
2. Answer with citations: `[[Page]]` for model claims, `path:line` for code.
3. If the answer is non-trivial and worth keeping, file it as a page under
   `Questions/` (or promote it to a Concepts page) and add it to [[index]]
   and [[log]]. Explorations should compound, not vanish into chat.

### Lint

Trigger: the human asks for a health check, or every ~10 ingests.

Look for: contradictions between pages; claims a newer commit has made stale;
orphan pages (no inbound links); concepts referenced but with no page;
missing cross-references; domain rules present in code but absent from
[[Invariants]]. Report findings; do not fix silently. Log the pass.

### Compare  *(special)*

Trigger: the human pastes their own hand-written domain model, or a design
change touches a concept in `raw/domain-models.drawio` (scoped to that
change; see the `review-domain-model` skill).

1. Their document lives in `raw/` verbatim — never edit it.
2. Diff it against the `wiki/Domain/` pages concept by concept.
3. Record the result in [[Model vs Code]] — three buckets: **agree**,
   **diverge** (we disagree, or code disagrees with both), **gap** (they have
   it, we do not, or vice versa).
4. Propose reconciliations. Do not overwrite the human's wording; integrate.
5. Log a `compare` entry.

## log.md format

Append-only. One entry per operation. Each entry starts with a fixed prefix
so the log is greppable:

```
## [YYYY-MM-DD] <op> | <short summary>
```

`<op>` is one of: `bootstrap`, `ingest`, `query`, `lint`, `decision`,
`compare`. Body is 1–5 lines: what changed, which pages, why.

`grep '^## \[' log.md | tail -10` gives the recent history.

## Conventions the agent must not drift on

- The code is the source of truth for *what the system does*. The human is the
  source of truth for *what it should do*. When they conflict, that is a
  finding, not something to resolve unilaterally.
- Do not document speculative features as if they exist.
- Keep `status: draft` until a human says otherwise.
