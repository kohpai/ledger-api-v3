package org.forestware.expenseledger.domain.transaction

import jakarta.persistence.DiscriminatorValue
import jakarta.persistence.Entity
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Money
import java.time.Instant

/** Brings [amount] into [to]. */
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

    init {
        requireValid()
    }

    override fun requireValid() {
        requireCurrency(to.currency, amount)
    }

    override fun withoutAccount(account: Account): Transaction? =
        if (to == account) null else this
}
