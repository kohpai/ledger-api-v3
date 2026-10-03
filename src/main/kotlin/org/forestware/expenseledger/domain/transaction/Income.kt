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

    fun amend(
        amount: Money = this.amount,
        category: Category = this.category,
        description: String? = this.description,
    ) {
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
