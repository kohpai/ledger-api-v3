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
import jakarta.persistence.ManyToOne
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * A counted [balance] of [account] at [at]: the balance after everything
 * up to and including [at]. An account's first check is its opening
 * balance.
 */
@Entity
class BalanceCheck(
    @ManyToOne
    val account: Account,
    @Embedded
    @AttributeOverrides(
        AttributeOverride(name = "amount", column = Column(name = "balance")),
        AttributeOverride(
            name = "currency",
            column = Column(name = "currency"),
        ),
    )
    val balance: Money,
    /** Kept to the microsecond, as the database stores it. */
    val at: Instant = Instant.now().truncatedTo(ChronoUnit.MICROS),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty("id")
    val id: Long? = null

    init {
        if (balance.currency != account.balance.currency) {
            throw CurrencyMismatchException(
                expected = account.balance.currency,
                actual = balance.currency,
            )
        }
    }

    override fun toString(): String =
        "BalanceCheck(id=$id, balance=$balance, at=$at)"
}
