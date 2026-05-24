package org.forestware.expenseledger.transaction

import jakarta.persistence.AttributeOverride
import jakarta.persistence.AttributeOverrides
import jakarta.persistence.Column
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import org.forestware.expenseledger.Account
import org.forestware.expenseledger.CurrencyMismatchException
import org.forestware.expenseledger.Money

@Entity
class Income(
    @Embedded
    @AttributeOverrides(
        AttributeOverride(
            name = "amount",
            column = Column(name = "amount"),
        ),
        AttributeOverride(
            name = "currency",
            column = Column(name = "currency"),
        ),
    )
    override val amount: Money,
    @ManyToOne
    @JoinColumn(name = "to_account_id")
    val to: Account,
    @ManyToOne
    override val category: Category? = null,
) : Transaction {
    @Id
    override val id: Long? = null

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
