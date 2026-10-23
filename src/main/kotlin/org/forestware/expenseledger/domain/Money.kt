package org.forestware.expenseledger.domain

import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import java.math.BigDecimal

/** [minorUnits]: digits after the decimal point in its smallest unit. */
enum class Currency(val minorUnits: Int) {
    USD(2),
    THB(2),
    EUR(2),
    JPY(0),
}

@Embeddable
data class Money(
    val amount: BigDecimal,
    @Enumerated(EnumType.STRING)
    val currency: Currency,
) {
    init {
        if (amount.stripTrailingZeros().scale() > currency.minorUnits) {
            throw SubMinorUnitAmountException(amount, currency)
        }
    }

    constructor(
        amount: Double,
        currency: Currency,
    ) : this(BigDecimal.valueOf(amount), currency)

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
