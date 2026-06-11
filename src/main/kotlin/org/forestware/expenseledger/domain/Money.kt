package org.forestware.expenseledger.domain

import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import java.math.BigDecimal

enum class Currency {
    USD,
    THB,
    EUR,
    JPY,
}

@Embeddable
data class Money(
    val amount: BigDecimal,
    @Enumerated(EnumType.STRING)
    val currency: Currency,
) {
    constructor(
        amount: Double,
        currency: Currency,
    ) : this(BigDecimal(amount), currency)

    constructor(
        amount: Int,
        currency: Currency,
    ) : this(BigDecimal(amount), currency)

    operator fun plus(other: Money): Money {
        if (currency != other.currency) {
            throw CurrencyMismatchException(
                expected = currency,
                actual = other.currency,
            )
        }
        return Money(amount + other.amount, currency)
    }

    operator fun minus(other: Money): Money {
        if (currency != other.currency) {
            throw CurrencyMismatchException(
                expected = currency,
                actual = other.currency,
            )
        }
        return Money(amount - other.amount, currency)
    }

    override fun toString(): String =
        "$amount$currency"

    override fun equals(other: Any?): Boolean {
        if (other !is Money) {
            return false
        }
        return amount.compareTo(other.amount) == 0 && currency == other.currency
    }
}
