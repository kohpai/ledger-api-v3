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
class Transfer(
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
    @JoinColumn(name = "from_account_id")
    val from: Account,
    @ManyToOne
    @JoinColumn(name = "to_account_id")
    val to: Account,
    @Embedded
    @AttributeOverrides(
        AttributeOverride(
            name = "amount",
            column = Column(name = "converted_amount"),
        ),
        AttributeOverride(
            name = "currency",
            column = Column(name = "converted_currency"),
        ),
    )
    val convertedAmount: Money? = null,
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
            val convertedAmount =
                this.convertedAmount ?: throw TransferException(
                    "convertedAmount is null when transferring between " +
                        "different currencies. Transferring between " +
                        "different currencies requires providing " +
                        "convertedAmount.",
                )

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
        _committedAt = Instant.now()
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
        _committedAt = null
    }
}
