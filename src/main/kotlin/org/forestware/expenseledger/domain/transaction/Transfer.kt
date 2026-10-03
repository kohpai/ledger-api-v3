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
import org.forestware.expenseledger.domain.CurrencyMismatchException
import org.forestware.expenseledger.domain.Money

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
    category: Category = DefaultCategories.NONE,
    description: String? = null,
) : Transaction(amount, category, description) {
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

        execute()
    }

    override fun execute() {
        from.withdraw(amount)
        to.deposit(convertedAmount ?: amount)
    }

    override fun reverse() {
        to.withdraw(convertedAmount ?: amount)
        from.deposit(amount)
    }
}
