package org.forestware.expenseledger.domain.transaction

import jakarta.persistence.DiscriminatorValue
import jakarta.persistence.Entity
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Money

@Entity
@DiscriminatorValue("EXPENSE")
class Expense(
    amount: Money,
    @ManyToOne
    @JoinColumn(name = "from_account_id")
    val from: Account,
    category: Category = DefaultCategories.NONE,
    description: String? = null,
) : Transaction(amount, category, description) {
    init {
        requireCurrency(from.balance.currency, amount)
        execute()
    }

    fun amend(
        amount: Money = this.amount,
        category: Category = this.category,
        description: String? = this.description,
    ) {
        requirePositive(amount)
        requireCurrency(from.balance.currency, amount)
        reapply {
            this.amount = amount
            this.category = category
            this.description = description
        }
    }

    override fun execute() {
        from.withdraw(amount)
    }

    override fun reverse() {
        from.deposit(amount)
    }
}
