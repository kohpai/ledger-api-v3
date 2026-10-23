package org.forestware.expenseledger.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class MoneyTest {
    @Test
    fun plus_matchingCurrencies_addedMoneyReturned() {
        val amount1 = Money(100, Currency.USD)
        val amount2 = Money(50, Currency.USD)
        val expected = Money(150, Currency.USD)

        val result = amount1 + amount2

        assertEquals(expected, result)
    }

    @Test
    fun minus_matchingCurrencies_subtractedMoneyReturned() {
        val amount1 = Money(100, Currency.USD)
        val amount2 = Money(50, Currency.USD)
        val expected = Money(50, Currency.USD)

        val result = amount1 - amount2

        assertEquals(expected, result)
    }

    @Test
    fun minus_differentCurrencies_exceptionThrown() {
        val amount1 = Money(100, Currency.JPY)
        val amount2 = Money(50, Currency.THB)

        assertThrows(CurrencyMismatchException::class.java) {
            amount1 - amount2
        }
    }

    @Test
    fun init_subMinorUnitAmount_exceptionThrown() {
        assertThrows(SubMinorUnitAmountException::class.java) {
            Money(BigDecimal("0.005"), Currency.THB)
        }
    }

    @Test
    fun init_fractionalJpy_exceptionThrown() {
        assertThrows(SubMinorUnitAmountException::class.java) {
            Money(BigDecimal("0.5"), Currency.JPY)
        }
    }

    @Test
    fun init_trailingZerosPastMinorUnit_accepted() {
        assertEquals(
            Money(1, Currency.JPY),
            Money(BigDecimal("1.0000"), Currency.JPY),
        )
    }

    @Test
    fun init_decimalDouble_accepted() {
        assertEquals(
            Money(BigDecimal("0.1"), Currency.USD),
            Money(0.1, Currency.USD),
        )
    }

    @Test
    fun plus_differentCurrencies_exceptionThrown() {
        val amount1 = Money(100, Currency.JPY)
        val amount2 = Money(50, Currency.THB)

        assertThrows(CurrencyMismatchException::class.java) {
            amount1 + amount2
        }
    }
}
