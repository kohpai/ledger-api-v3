package org.forestware.expenseledger

import java.math.BigDecimal

enum class Currency {
    USD,
    THB,
    EUR,
    JPY,
}

data class Money(
    val amount: BigDecimal,
    val currency: Currency,
) {
    constructor(amount: Double, currency: Currency) : this(BigDecimal(amount), currency)
    constructor(amount: Int, currency: Currency) : this(BigDecimal(amount), currency)

    operator fun plus(other: Money): Money {
        if (currency != other.currency) {
            throw CurrencyMismatchException(
                expected = currency,
                actual = other.currency
            )
        }
        return Money(amount + other.amount, currency)
    }

    operator fun minus(other: Money): Money {
        if (currency != other.currency) {
            throw CurrencyMismatchException(
                expected = currency,
                actual = other.currency
            )
        }
        return Money(amount - other.amount, currency)
    }

    override fun toString(): String {
        return "$amount$currency"
    }
}
