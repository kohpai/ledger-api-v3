package org.forestware.expenseledger.domain.transaction

import jakarta.persistence.DiscriminatorValue
import jakarta.persistence.Entity
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Money
import java.time.Instant

@Entity
@DiscriminatorValue("INCOME")
class Income(
    amount: Money,
    @ManyToOne
    @JoinColumn(name = "to_account_id")
    val to: Account,
    category: Category = DefaultCategories.NONE,
    description: String? = null,
    occurredAt: Instant = Instant.now(),
) : Transaction(amount, category, description, occurredAt) {
    init {
        requireValidAmount(amount)
    }

    override fun requireValidAmount(amount: Money) {
        requireCurrency(to.balance.currency, amount)
    }

    override fun commitImpl() {
        to.deposit(amount)
    }

    override fun reverseImpl() {
        to.withdraw(amount)
    }
}
