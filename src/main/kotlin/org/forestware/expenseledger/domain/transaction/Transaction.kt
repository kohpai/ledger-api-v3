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
import jakarta.persistence.PostLoad
import jakarta.persistence.Transient
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.CurrencyMismatchException
import org.forestware.expenseledger.domain.Money
import java.time.Instant

@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(
    name = "type",
    discriminatorType = DiscriminatorType.STRING,
)
abstract class Transaction(
    amount: Money,
    category: Category = DefaultCategories.NONE,
    description: String? = null,
) {
    /** Whether balances reflect this transaction. Loaded ones always do. */
    @Transient
    private var committed = false

    @Embedded
    @AttributeOverrides(
        AttributeOverride(name = "amount", column = Column(name = "amount")),
        AttributeOverride(
            name = "currency",
            column = Column(name = "currency"),
        ),
    )
    var amount: Money = requirePositive(amount)
        protected set

    @ManyToOne
    var category: Category = category
        protected set

    var description: String? = description
        protected set

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty("id")
    val id: Long? = null

    @Column(name = "type", insertable = false, updatable = false)
    val dtype: String? = null

    @Column(name = "occurred_at")
    val occurredAt: Instant = Instant.now()

    @PostLoad
    private fun markCommitted() {
        committed = true
    }

    /** Applies the movement to balances. Does nothing if already applied. */
    fun commit() {
        if (committed) {
            return
        }
        commitImpl()
        committed = true
    }

    /** Undoes the movement before deleting. Does nothing if not applied. */
    fun reverse() {
        if (!committed) {
            return
        }
        reverseImpl()
        committed = false
    }

    protected abstract fun commitImpl()

    protected abstract fun reverseImpl()

    /**
     * Validates the new values, then shifts balances by the difference.
     * A null [convertedAmount] keeps the current one; only a [Transfer]
     * accepts a non-null one.
     */
    abstract fun amend(
        amount: Money = this.amount,
        category: Category = this.category,
        description: String? = this.description,
        convertedAmount: Money? = null,
    )

    /**
     * Reverses the movement, applies [change] to the fields, then re-applies
     * the movement, so balances shift by the difference.
     */
    protected fun reapply(change: () -> Unit) {
        reverse()
        change()
        commit()
    }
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
