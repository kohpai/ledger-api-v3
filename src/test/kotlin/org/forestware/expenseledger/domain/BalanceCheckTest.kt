package org.forestware.expenseledger.domain

import org.junit.jupiter.api.assertThrows
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class BalanceCheckTest {
    private val account = Account("Wallet", Money(0, Currency.USD))

    @Test
    fun create_matchingCurrency_balanceAndAtKept() {
        val at = Instant.parse("2026-01-02T03:04:05Z")

        val check = BalanceCheck(account, Money(42, Currency.USD), at)

        assertEquals(Money(42, Currency.USD), check.balance)
        assertEquals(at, check.at)
    }

    @Test
    fun create_differentCurrency_exceptionThrown() {
        assertThrows<CurrencyMismatchException> {
            BalanceCheck(account, Money(42, Currency.EUR))
        }
    }

    @Test
    fun create_noAt_atNowToTheMicrosecond() {
        val before = Instant.now()

        val check = BalanceCheck(account, Money(42, Currency.USD))

        assertEquals(0, check.at.nano % 1000)
        assertEquals(true, check.at >= before.minusNanos(1000))
    }
}
