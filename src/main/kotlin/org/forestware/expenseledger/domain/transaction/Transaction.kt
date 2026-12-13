package org.forestware.expenseledger.domain.transaction

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.persistence.AttributeOverride
import jakarta.persistence.AttributeOverrides
import jakarta.persistence.Column
import jakarta.persistence.DiscriminatorColumn
import jakarta.persistence.DiscriminatorType
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Inheritance
import jakarta.persistence.InheritanceType
import jakarta.persistence.ManyToOne
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.CurrencyMismatchException
import org.forestware.expenseledger.domain.Money
import java.time.Instant

/**
 * A movement of money at [occurredAt]. It writes no balance: an account's
 * balance is derived from its balance checks and its transactions.
 */
@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(
    name = "type",
    discriminatorType = DiscriminatorType.STRING,
)
abstract class Transaction(
    amount: Money,
    category: Category = DefaultCategories.OTHER,
    description: String? = null,
    occurredAt: Instant = Instant.now(),
) {
    @Embedded
    @AttributeOverrides(
        AttributeOverride(name = "amount", column = Column(name = "amount")),
        AttributeOverride(
            name = "currency",
            column = Column(name = "currency"),
        ),
    )
    var amount: Money = requirePositive(amount)
        set(value) {
            field = requirePositive(value)
        }

    @ManyToOne(optional = false)
    var category: Category = category

    var description: String? = description

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty("id")
    val id: Long? = null

    @Column(name = "type", insertable = false, updatable = false)
    val dtype: String? = null

    @Column(name = "occurred_at")
    var occurredAt: Instant = occurredAt

    /**
     * What remains of this transaction once [account] is deleted: itself if
     * it doesn't touch [account], null if nothing remains. What remains
     * moves the kept accounts' balances as this one did.
     */
    abstract fun withoutAccount(account: Account): Transaction?

    /**
     * Throws if the fields don't fit together, e.g. amount and accounts.
     * Checked at construction, and after a patch sets several fields.
     */
    abstract fun requireValid()
}

fun requirePositive(amount: Money): Money {
    if (amount.amount.signum() <= 0) {
        throw NonPositiveAmountException(amount)
    }
    return amount
}

fun requireCurrency(expected: Currency, amount: Money) {
    if (amount.currency != expected) {
        throw CurrencyMismatchException(
            expected = expected,
            actual = amount.currency,
        )
    }
}
