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
    from: Account,
    to: Account,
    convertedAmount: Money? = null,
    category: Category = DefaultCategories.OTHER,
    description: String? = null,
    occurredAt: Instant = Instant.now(),
) : Transaction(amount, category, description, occurredAt) {
    @ManyToOne
    @JoinColumn(name = "from_account_id")
    var from: Account = from

    @ManyToOne
    @JoinColumn(name = "to_account_id")
    var to: Account = to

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
            field = value?.let(::requirePositive)
        }

    init {
        requireValid()
    }

    override fun requireValid() {
        requireDistinctAccounts()
        requireCurrency(from.currency, amount)
        requireValidConvertedAmount()
    }

    private fun requireDistinctAccounts() {
        if (from == to) {
            throw TransferException(
                "from and to are the same account. Transferring requires " +
                    "two different accounts.",
            )
        }
    }

    private fun requireValidConvertedAmount() {
        val convertedAmount = convertedAmount
        if (from.currency == to.currency) {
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
            requireCurrency(to.currency, convertedAmount)
        }
    }

    private fun toExpense(): Expense =
        Expense(amount, from, category, description, occurredAt)

    private fun toIncome(): Income =
        Income(convertedAmount ?: amount, to, category, description, occurredAt)

    /**
     * Becomes a one-sided transaction on the account it keeps, in that
     * account's currency, so its balance still adds up.
     */
    override fun withoutAccount(account: Account): Transaction =
        when (account) {
            from -> toIncome()
            to -> toExpense()
            else -> this
        }
}
