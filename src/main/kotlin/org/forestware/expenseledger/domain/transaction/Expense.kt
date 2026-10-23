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
    from: Account,
    category: Category = DefaultCategories.OTHER,
    description: String? = null,
    occurredAt: Instant = Instant.now(),
) : Transaction(amount, category, description, occurredAt) {
    @ManyToOne
    @JoinColumn(name = "from_account_id")
    var from: Account = from
        set(value) = edit { field = value }

    init {
        requireValid()
    }

    override fun requireValid() {
        requireCurrency(from.balance.currency, amount)
    }

    override fun withoutAccount(account: Account): Transaction? =
        if (from == account) null else this

    override fun commitImpl() {
        from.withdraw(amount)
    }

    override fun reverseImpl() {
        from.deposit(amount)
    }
}
