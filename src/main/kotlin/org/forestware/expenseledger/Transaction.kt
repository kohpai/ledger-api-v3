package org.forestware.expenseledger

interface Transaction {
    val amount: Money
    val isCommitted: Boolean

    fun commit()

    fun rollBack()
}

data class Expense(
    override val amount: Money,
    val from: Account,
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

data class Income(
    override val amount: Money,
    val to: Account,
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

data class Transfer(
    override val amount: Money,
    val from: Account,
    val to: Account,
    val convertedAmount: Money? = null,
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
