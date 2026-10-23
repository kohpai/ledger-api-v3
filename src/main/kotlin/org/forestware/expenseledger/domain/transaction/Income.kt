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
    to: Account,
    category: Category = DefaultCategories.OTHER,
    description: String? = null,
    occurredAt: Instant = Instant.now(),
) : Transaction(amount, category, description, occurredAt) {
    @ManyToOne
    @JoinColumn(name = "to_account_id")
    var to: Account = to
        set(value) = edit { field = value }

    init {
        requireValid()
    }

    override fun requireValid() {
        requireCurrency(to.balance.currency, amount)
    }

    override fun withoutAccount(account: Account): Transaction? =
        if (to == account) null else this

    override fun commitImpl() {
        to.deposit(amount)
    }

    override fun reverseImpl() {
        to.withdraw(amount)
    }
}
