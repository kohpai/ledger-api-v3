# Overview

A personal, multi-currency expense ledger. A user keeps money in named
**accounts** and records money movements as **transactions**: an
**expense**, an **income** or a **transfer**. Recording a transaction moves
money between account balances; deleting it moves the money back. Each
transaction has a **category** for later reporting. A user sees only their
own data.

# How to Read the Class Diagram

1. Blue-ish classes are entity.
2. If exists an aggregate, there will be an entity marked with
  `<<aggregate root>>`, and the whole aggregate will be inside a drawn boundary.
   1. An aggregate is only shown when it consists of more than one class.
   2. Otherwise, each entity is its own aggregate and serving as the aggregate root.
3. Red-ish classes are value objects.
4. Each diagram shown here has the corresponding original `.drawio` diagram with the same name.
5. The original diagram has 3 layers: Classes, Invariants, and Code, which you can toggle on or off to make reading easier.
6. If some information is not clear from a diagram, a text description is written below it.

# Transaction

![[Transaction.svg]]

## Snapshots

A transaction takes a snapshot of itself on the first edit of its properties ,
e.g. a client edits the amount of a transaction.
The snapshot is stored in `snapshot` object. This object is shown in the pseudo
code of both `commit()` and `reverse()` methods.

# AppUser

![[AppUser.svg]]

# Money

![[Money.svg]]

## Transaction lifecycle

```mermaid
stateDiagram-v2
    [*] --> Pending : create
    [*] --> Committed : load
    Pending --> Pending : set …
    Pending --> Committed : commit()
    Committed --> Edited : set amount / category / description / convertedAmount
    Edited --> Edited : set …
    Edited --> Committed : commit()
    Edited --> Pending : reverse()
    Committed --> Pending : reverse()
    Pending --> [*] : delete
```

- **Creating** a transaction validates it but moves no money.
- **Loading** a stored transaction gives a committed one: a stored
  transaction has always moved its money. `Pending` and `Edited` exist only
  in memory, between a change and the `commit()` that saves it.
- **`commit()`** moves the money. For an edited transaction it first undoes
  the previously committed version, so balances change by the difference.
- **Editing** changes amount, category, description or (transfer only)
  converted amount. Balances still reflect the previously committed version
  until the next `commit()`. Editing a pending transaction just changes it.
  Accounts, type and `occurredAt` never change.
- **`reverse()`** undoes whatever the balances reflect. It is done before
  deleting. Deleting leaves no trace.

|          | commit                                              | reverse         |
|----------|-----------------------------------------------------|-----------------|
| Expense  | `from` − amount                                     | `from` + amount |
| Income   | `to` + amount                                       | `to` − amount   |
| Transfer | `from` − amount, `to` + (convertedAmount or amount) | the opposite    |
