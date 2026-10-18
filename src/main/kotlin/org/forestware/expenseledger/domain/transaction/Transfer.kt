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
    category: Category = DefaultCategories.NONE,
    description: String? = null,
    occurredAt: Instant = Instant.now(),
) : Transaction(amount, category, description, occurredAt) {
    @ManyToOne
    @JoinColumn(name = "from_account_id")
    var from: Account = from
        set(value) = edit { field = value }

    @ManyToOne
    @JoinColumn(name = "to_account_id")
    var to: Account = to
        set(value) = edit { field = value }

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
            value?.let(::requirePositive)
            edit { field = value }
        }

    init {
        requireValid()
    }

    override fun requireValid() {
        requireDistinctAccounts()
        requireCurrency(from.balance.currency, amount)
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

    private fun toExpense(): Expense =
        handOverTo(Expense(amount, from, category, description, occurredAt))

    private fun toIncome(): Income =
        handOverTo(
            Income(
                convertedAmount ?: amount,
                to,
                category,
                description,
                occurredAt,
            ),
        )

    /**
     * Becomes a one-sided transaction on the account it keeps, in that
     * account's currency, so its balance still adds up.
     */
    override fun withoutAccount(account: Account): Transaction? {
        val keepsFrom = from != account
        val keepsTo = to != account
        return when {
            keepsFrom && keepsTo -> this
            keepsFrom -> toExpense()
            keepsTo -> toIncome()
            else -> null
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
