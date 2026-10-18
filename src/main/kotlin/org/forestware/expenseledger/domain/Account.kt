package org.forestware.expenseledger.domain

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.persistence.AttributeOverride
import jakarta.persistence.AttributeOverrides
import jakarta.persistence.Column
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id

@Entity
class Account(
    name: String,
    @Embedded
    @AttributeOverrides(
        AttributeOverride(
            name = "amount",
            column = Column(name = "balance"),
        ),
        AttributeOverride(
            name = "currency",
            column = Column(name = "currency"),
        ),
    )
    @JsonProperty("balance")
    private var _balance: Money,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty("id")
    val id: Long? = null

    var name: String = name
        protected set

    val balance: Money
        get() = _balance

    fun rename(name: String) {
        this.name = name
    }

    /** Overwrites the balance, as a manual correction. */
    fun correctBalance(balance: Money) {
        if (balance.currency != _balance.currency) {
            throw CurrencyMismatchException(
                expected = _balance.currency,
                actual = balance.currency,
            )
        }
        _balance = balance
    }

    fun deposit(amount: Money) {
        if (amount.currency != _balance.currency) {
            throw CurrencyMismatchException(
                expected = _balance.currency,
                actual = amount.currency,
            )
        }
        _balance += amount
    }

    fun withdraw(amount: Money) {
        if (amount.currency != _balance.currency) {
            throw CurrencyMismatchException(
                expected = _balance.currency,
                actual = amount.currency,
            )
        }
        _balance -= amount
    }

    override fun toString(): String =
        "Account(name='$name', balance=$_balance)"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Account) return false

        return id == other.id &&
            name == other.name &&
            _balance == other._balance
    }
}
