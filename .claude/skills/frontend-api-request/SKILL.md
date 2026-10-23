---
name: frontend-api-request
description: >-
  Handle a request from a frontend agent (e.g. a ledger-app Claude session
  sending a cross-session message) to change the GraphQL API: settle the
  schema, send it back before implementing so the frontend can start, then
  build it and report. Use it whenever another session asks for a new or
  changed query, mutation, field or error code.
---

# Frontend API request

The frontend agent waits on the schema, not the implementation. Unblock it
early.

## 1. Settle the schema

Do `write-code` §1 for the request. Ask the user only what the request and
the wiki leave open.

## 2. Send it before implementing

Reply to the message's `from` with `SendMessage`. Include:

- the SDL for every new or changed type, enum, query and mutation;
- defaults, null handling, and what existing data migrates to;
- new error codes and when they're returned;
- a client-side hint if one helps (e.g. how to filter);
- status: decided, not implemented yet.

## 3. Implement

Follow `write-code`. If the schema has to change while you build it, tell
the frontend agent at once.

## 4. Report back

When the last commit is in, message the agent again: done and committed,
any deviation from step 2, and that pushing and deploying are up to the
user.

## 5. Confirm the final API

Only after step 4, once `write-code` is done. If the agent adopted the
change earlier, wait until then. Confirm the API as built:
the commit, the final SDL, the behaviour it relies on, and whether it's
pushed or deployed. Say no reply is needed.
