package org.forestware.expenseledger.domain

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id

/**
 * Holds money in one [currency]. Its balance is not stored: it is derived
 * from its latest [BalanceCheck] and the transactions after it.
 */
@Entity
class Account(
    name: String,
    @Enumerated(EnumType.STRING)
    val currency: Currency,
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

    override fun toString(): String =
        "Account(name='$name', currency=$currency)"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Account) return false

        return id == other.id &&
            name == other.name &&
            currency == other.currency
    }
}

/** The starter accounts seeded when a user is initialized. */
object DefaultAccounts {
    private val names = listOf("Cash", "Bank")

    val size get() = names.size

    fun of(currency: Currency): List<Account> =
        names.map { Account(it, currency) }
}
