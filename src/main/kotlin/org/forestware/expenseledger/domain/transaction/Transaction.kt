package org.forestware.expenseledger.domain.transaction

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
import jakarta.persistence.SequenceGenerator
import org.forestware.expenseledger.domain.Money
import java.time.Instant

@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "type", discriminatorType = DiscriminatorType.STRING)
abstract class Transaction(
    @Embedded
    @AttributeOverrides(
        AttributeOverride(name = "amount", column = Column(name = "amount")),
        AttributeOverride(name = "currency", column = Column(name = "currency")),
    )
    val amount: Money,
    @ManyToOne
    val category: Category? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "transaction_seq")
    @SequenceGenerator(name = "transaction_seq", sequenceName = "transaction_id_seq", allocationSize = 1)
    val id: Long? = null

    @Column(name = "type", insertable = false, updatable = false)
    val dtype: String? = null

    @Column(name = "is_committed")
    private var _isCommitted: Boolean = false
    val isCommitted: Boolean
        get() = _isCommitted

    @Column(name = "committed_at")
    private var _committedAt: Instant? = null
    val committedAt: Instant?
        get() = _committedAt

    abstract fun execute()

    abstract fun undo()

    fun commit() {
        execute()
        markCommitted()
    }

    fun rollBack() {
        undo()
        markRolledBack()
    }

    private fun markCommitted() {
        if (_isCommitted) {
            throw TransactionException("Transaction already committed")
        }
        _isCommitted = true
        _committedAt = Instant.now()
    }

    private fun markRolledBack() {
        if (!_isCommitted) {
            throw TransactionException("Cannot roll back uncommitted transaction")
        }
        _isCommitted = false
        _committedAt = null
    }
}
