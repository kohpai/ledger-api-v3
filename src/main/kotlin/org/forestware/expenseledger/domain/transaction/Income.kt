package org.forestware.expenseledger.domain.transaction

import jakarta.persistence.AttributeOverride
import jakarta.persistence.AttributeOverrides
import jakarta.persistence.Column
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.CurrencyMismatchException
import org.forestware.expenseledger.domain.Money
import java.time.Instant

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

    @Column(name = "is_committed")
    private var _isCommitted: Boolean = false
    override val isCommitted: Boolean
        get() = _isCommitted

    @Column(name = "committed_at")
    private var _committedAt: Instant? = null
    override val committedAt: Instant?
        get() = _committedAt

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
        _committedAt = Instant.now()
    }

    override fun rollBack() {
        if (!_isCommitted) {
            throw TransactionException(
                "Cannot roll back uncommitted transaction",
            )
        }

        to.withdraw(amount)
        _isCommitted = false
        _committedAt = null
    }
}
