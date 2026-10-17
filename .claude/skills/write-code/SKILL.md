---
name: write-code
description: >-
  How to write code in this repo: DDD design, TDD pacing, SOLID changes and
  refactors, and small gitmoji commits made as you go. Use it every time you
  are about to write or change code (production or test): features, bug
  fixes, refactors, schema changes, or "just a small tweak". Use it even when
  the user doesn't mention tests or commits.
---

# Write code

The project rules in `CLAUDE.md` still apply. This skill sets the pace.

## 1. Design (DDD)

Before any test, place the change in the domain model:

- Name it in the ubiquitous language of `Ledger/wiki`.
- Find its home: aggregate, entity, value object, domain service, or
  repository/query (infra). Behaviour goes on the domain object that owns
  the invariant, not in controllers or services.
- If the model has to change, design it with SOLID. Name the principle that
  drives the shape (e.g. OCP: a new transaction type adds a subclass, not a
  branch).
- If the change is non-trivial, offer options with a recommendation and wait
  for the user to pick.

## 2. Red–green–refactor

Work in the smallest slices that each add one behaviour:

1. **Red** — write one failing test. Run it and check that it fails for the
   expected reason.
2. **Green** — write the least code that passes it. Run the affected test
   classes.
3. **Commit** the slice: test and code together.
4. **Refactor** while green, with SOLID as the guide: SRP for classes
   doing two jobs, OCP/LSP for type branching, ISP/DIP for wide or concrete
   dependencies. Re-run tests, then commit the refactor on its own.

Skip a step that has nothing to do; don't invent a refactor.

## 3. Commit as you go

Each commit holds one intent, builds, and passes its tests and
`./gradlew ktlintCheck`. Run the full `./gradlew test` before the last
commit of the task.

- Lint the whole project, not only your files. Fix violations that were
  already there in their own `:rotating_light:` commit, before the task's
  first commit. If you rename a test, update its wiki references too.
- ktlint is incremental and can report stale results. If the output
  looks wrong, re-run with `--rerun-tasks`.

Message: `:gitmoji: summary` (gitmoji.dev shortcodes) — lowercase,
imperative, no period, like `git log`.

- Subject: at most 72 chars including the shortcode; aim for ~50.
- Detail goes in a body after a blank line, wrapped at 72 chars. Add a
  body only when the why isn't obvious from the subject.

- A slice's test ships in its `:sparkles:` / `:bug:` commit;
  `:white_check_mark:` is only for tests of behaviour that already exists.
- Run `git reset -q` before staging each commit, so nothing the user staged
  slips in. Then stage explicit paths only. The tree has untracked files
  (`.DS_Store`) that never belong in a commit.
- Commit the wiki update for a change as its own `:memo:` commit, right
  after the code it describes.
- Never push. The user reviews and pushes.

## 4. Check the domain model

After the task's last commit, run the `review-domain-model` skill.
