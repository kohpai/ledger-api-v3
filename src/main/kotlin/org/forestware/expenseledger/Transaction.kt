package org.forestware.expenseledger

interface Transaction {
    val amount: Money
}

data class Expense(
    override val amount: Money,
    val from: Account,
) : Transaction {
    init {
        if (amount.currency != from.balance.currency) {
            throw CurrencyMismatchException(
                expected = from.balance.currency,
                actual = amount.currency,
            )
        }
    }
}

data class Income(
    override val amount: Money,
    val to: Account,
) : Transaction {
    init {
        if (amount.currency != to.balance.currency) {
            throw CurrencyMismatchException(
                expected = to.balance.currency,
                actual = amount.currency,
            )
        }
    }
}

data class Transfer(
    override val amount: Money,
    val from: Account,
    val to: Account,
    val convertedAmount: Money? = null,
) : Transaction {
    init {
        if (amount.currency != from.balance.currency) {
            throw CurrencyMismatchException(
                expected = from.balance.currency,
                actual = amount.currency,
            )
        }

        if (from.balance.currency == to.balance.currency) {
            if (convertedAmount != null) {
                throw TransferException(
                    "convertedAmount is NOT null when transferring between " +
                        "same currencies. Transferring between " +
                        "same currencies requires NOT providing " +
                        "convertedAmount.",
                )
            }
        } else {
            if (convertedAmount == null) {
                throw TransferException(
                    "convertedAmount is null when transferring between " +
                        "different currencies. Transferring between " +
                        "different currencies requires providing " +
                        "convertedAmount.",
                )
            }

            if (convertedAmount.currency != to.balance.currency) {
                throw CurrencyMismatchException(
                    expected = to.balance.currency,
                    actual = convertedAmount.currency,
                )
            }
        }
    }
}
