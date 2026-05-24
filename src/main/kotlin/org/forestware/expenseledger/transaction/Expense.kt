package org.forestware.expenseledger.transaction

import org.forestware.expenseledger.Account
import org.forestware.expenseledger.CurrencyMismatchException
import org.forestware.expenseledger.Money

data class Expense(
    override val amount: Money,
    val from: Account,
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
    }

    override fun commit() {
        if (_isCommitted) {
            throw TransactionException("Transaction already committed")
        }

        from.withdraw(amount)
        _isCommitted = true
    }

    override fun rollBack() {
        if (!_isCommitted) {
            throw TransactionException(
                "Cannot roll back uncommitted transaction",
            )
        }

        from.deposit(amount)
        _isCommitted = false
    }
}
