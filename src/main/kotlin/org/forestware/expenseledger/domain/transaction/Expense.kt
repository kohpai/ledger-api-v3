package org.forestware.expenseledger.domain.transaction

import jakarta.persistence.DiscriminatorValue
import jakarta.persistence.Entity
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Money
import java.time.Instant

@Entity
@DiscriminatorValue("EXPENSE")
class Expense(
    amount: Money,
    @ManyToOne
    @JoinColumn(name = "from_account_id")
    val from: Account,
    category: Category = DefaultCategories.NONE,
    description: String? = null,
    occurredAt: Instant = Instant.now(),
) : Transaction(amount, category, description, occurredAt) {
    init {
        requireValidAmount(amount)
    }

    override fun requireValidAmount(amount: Money) {
        requireCurrency(from.balance.currency, amount)
    }

    override fun commitImpl() {
        from.withdraw(amount)
    }

    override fun reverseImpl() {
        from.deposit(amount)
    }
}
