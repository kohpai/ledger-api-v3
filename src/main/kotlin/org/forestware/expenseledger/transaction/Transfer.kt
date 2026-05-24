package org.forestware.expenseledger.transaction

import org.forestware.expenseledger.Account
import org.forestware.expenseledger.CurrencyMismatchException
import org.forestware.expenseledger.Money

data class Transfer(
    override val amount: Money,
    val from: Account,
    val to: Account,
    val convertedAmount: Money? = null,
    override val category: Category? = null,
) : Transaction {
    private var _isCommitted: Boolean = false
    override val isCommitted: Boolean
        get() = _isCommitted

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

    override fun commit() {
        if (_isCommitted) {
            throw TransactionException("Transaction already committed")
        }

        from.withdraw(amount)
        to.deposit(convertedAmount ?: amount)

        _isCommitted = true
    }

    override fun rollBack() {
        if (!_isCommitted) {
            throw TransactionException(
                "Cannot roll back uncommitted transaction",
            )
        }

        to.withdraw(convertedAmount ?: amount)
        from.deposit(amount)

        _isCommitted = false
    }
}
