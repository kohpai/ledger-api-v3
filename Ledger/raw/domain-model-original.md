# Expense Ledger - Model

<a id="domain-model"></a>

# Domain Model

![](./attachments/untitled-diagram-1779547840584.drawio.png)

<a id="relations"></a>

# Relations

![](./attachments/untitled-diagram-1779562042090.drawio.png)

<a id="features"></a>

# Features

<a id="recording"></a>

## Recording

- Record expenses and incomes of a given account
- Account’s balance is adjusted automatically.
- Expenses and incomes have currency specified.
- Amount can be transferred between accounts.
- An account has a single currency.
- Transferring between accounts with different currencies is possible.
- Remove transaction (expenses, incomes, and transfers)
- Daily, weekly, and monthly budgets
- Auto record expenses (and income?) utilizing banking APIs

<a id="reporting"></a>

## Reporting

- Total expense OR income by category within a given time frame (days)
  - Can also be by week or date
  - Beside the given time frame, an account can be given too.
- Transferring money between accounts is not counted as either expense nor income.
  - Except when an account is specified, then a transfer is either counted toward the expense or income.
- A report can be examined down to the transaction level.
- “What if”, modify the report see an alternative present where the spending/receiving would have changed.

<a id="ux-ui"></a>

## UX/UI

- Show recent transactions in one of the first pages