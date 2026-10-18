package org.forestware.expenseledger.domain.transaction

import jakarta.persistence.AttributeOverride
import jakarta.persistence.AttributeOverrides
import jakarta.persistence.Column
import jakarta.persistence.DiscriminatorValue
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Money
import java.time.Instant

@Entity
@DiscriminatorValue("TRANSFER")
class Transfer(
    amount: Money,
    @ManyToOne
    @JoinColumn(name = "from_account_id")
    val from: Account,
    @ManyToOne
    @JoinColumn(name = "to_account_id")
    val to: Account,
    convertedAmount: Money? = null,
    category: Category = DefaultCategories.NONE,
    description: String? = null,
    occurredAt: Instant = Instant.now(),
) : Transaction(amount, category, description, occurredAt) {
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
    var convertedAmount: Money? = convertedAmount
        set(value) {
            requireValidConvertedAmount(value)
            edit { field = value }
        }

    init {
        requireValidAmount(amount)
        requireValidConvertedAmount(convertedAmount)
    }

    override fun requireValidAmount(amount: Money) {
        requireCurrency(from.balance.currency, amount)
    }

    private fun requireValidConvertedAmount(convertedAmount: Money?) {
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

            requirePositive(convertedAmount)
            requireCurrency(to.balance.currency, convertedAmount)
        }
    }

    override fun commitImpl() {
        from.withdraw(amount)
        to.deposit(convertedAmount ?: amount)
    }

    override fun reverseImpl() {
        to.withdraw(convertedAmount ?: amount)
        from.deposit(amount)
    }
}
