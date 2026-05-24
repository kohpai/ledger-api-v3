package org.forestware.expenseledger.transaction

import org.forestware.expenseledger.Account
import org.forestware.expenseledger.CurrencyMismatchException
import org.forestware.expenseledger.Money

data class Income(
    override val amount: Money,
    val to: Account,
    override val category: Category? = null,
) : Transaction {
    private var _isCommitted: Boolean = false
    override val isCommitted: Boolean
        get() = _isCommitted

    init {
        if (amount.currency != to.balance.currency) {
            throw CurrencyMismatchException(
                expected = to.balance.currency,
                actual = amount.currency,
            )
        }
    }

    override fun commit() {
        if (_isCommitted) {
            throw TransactionException("Transaction already committed")
        }

        to.deposit(amount)
        _isCommitted = true
    }

    override fun rollBack() {
        if (!_isCommitted) {
            throw TransactionException(
                "Cannot roll back uncommitted transaction",
            )
        }

        to.withdraw(amount)
        _isCommitted = false
    }
}
