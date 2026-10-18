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
    occurredAt: Instant = Instant.now(),
) : Cloneable {
    /** Whether balances reflect this transaction. Loaded ones always do. */
    @Transient
    private var committed = false

    /**
     * The committed version, taken on the first edit after a commit and kept
     * until [commit] or [reverse]. Null while nothing is applied.
     */
    @Transient
    private var snapshot: Transaction? = null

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
            requireValidAmount(requirePositive(value))
            edit { field = value }
        }

    @ManyToOne
    var category: Category = category
        set(value) = edit { field = value }

    var description: String? = description
        set(value) = edit { field = value }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty("id")
    val id: Long? = null

    @Column(name = "type", insertable = false, updatable = false)
    val dtype: String? = null

    @Column(name = "occurred_at")
    var occurredAt: Instant = occurredAt
        set(value) = edit { field = value }

    @PostLoad
    private fun markCommitted() {
        committed = true
    }

    /**
     * Applies the movement to balances, replacing the committed version's.
     * Does nothing if already applied.
     */
    fun commit() {
        if (committed) {
            return
        }
        snapshot?.reverseImpl()
        snapshot = null
        commitImpl()
        committed = true
    }

    /** Undoes the committed version's movement, e.g. before deleting. */
    fun reverse() {
        if (committed) {
            reverseImpl()
        } else {
            snapshot?.reverseImpl()
        }
        snapshot = null
        committed = false
    }

    /**
     * Applies [assign] to a field, snapshotting the committed version first
     * so [commit] and [reverse] can undo its movement.
     */
    protected fun edit(assign: () -> Unit) {
        if (committed) {
            snapshot = clone()
            committed = false
        }
        assign()
    }

    /** Throws if [amount] doesn't fit this transaction's accounts. */
    protected abstract fun requireValidAmount(amount: Money)

    protected abstract fun commitImpl()

    protected abstract fun reverseImpl()

    override fun clone(): Transaction =
        super.clone() as Transaction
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
