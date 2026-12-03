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

    /** Trimmed, never blank. */
    var name: String = name.toName()
        set(value) {
            field = value.toName()
        }

    val balance: Money
        get() = _balance

    /** Overwrites the balance, as a manual correction. */
    fun correctBalance(balance: Money) {
        requireCurrencyOf(balance)
        _balance = balance
    }

    fun deposit(amount: Money) {
        requireCurrencyOf(amount)
        _balance += amount
    }

    fun withdraw(amount: Money) {
        requireCurrencyOf(amount)
        _balance -= amount
    }

    private fun requireCurrencyOf(money: Money) {
        if (money.currency != _balance.currency) {
            throw CurrencyMismatchException(
                expected = _balance.currency,
                actual = money.currency,
            )
        }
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

/** The starter accounts seeded when a user is initialized. */
object DefaultAccounts {
    private val names = listOf("Cash", "Bank")

    val size get() = names.size

    fun of(currency: Currency): List<Account> =
        names.map { Account(it, Money(0, currency)) }
}
