package org.forestware.expenseledger.domain.transaction

import jakarta.persistence.DiscriminatorValue
import jakarta.persistence.Entity
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Money

@Entity
@DiscriminatorValue("INCOME")
class Income(
    amount: Money,
    @ManyToOne
    @JoinColumn(name = "to_account_id")
    val to: Account,
    category: Category = DefaultCategories.NONE,
    description: String? = null,
) : Transaction(amount, category, description) {
    init {
        requireCurrency(to.balance.currency, amount)
        execute()
    }

    override fun amend(
        amount: Money,
        category: Category,
        description: String?,
        convertedAmount: Money?,
    ) {
        if (convertedAmount != null) {
            throw TransactionException(
                "convertedAmount only applies to a Transfer",
            )
        }
        requirePositive(amount)
        requireCurrency(to.balance.currency, amount)
        reapply {
            this.amount = amount
            this.category = category
            this.description = description
        }
    }

    override fun execute() {
        to.deposit(amount)
    }

    override fun reverse() {
        to.withdraw(amount)
    }
}
