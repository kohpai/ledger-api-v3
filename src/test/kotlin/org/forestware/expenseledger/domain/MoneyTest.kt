package org.forestware.expenseledger.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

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
    fun plus_differentCurrencies_exceptionThrown() {
        val amount1 = Money(100, Currency.JPY)
        val amount2 = Money(50, Currency.THB)

        assertThrows(CurrencyMismatchException::class.java) {
            amount1 + amount2
        }
    }
}
