package org.forestware.expenseledger.domain

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReconciledBalanceCheckTest {
    private val at = Instant.parse("2026-01-02T03:04:05Z")

    @Test
    fun adjustment_expected_balanceMinusExpected() {
        val check = ReconciledBalanceCheck(
            1,
            at,
            Money(850, Currency.USD),
            expected = Money(900, Currency.USD),
        )

        assertEquals(Money(-50, Currency.USD), check.adjustment)
    }

    @Test
    fun adjustment_matchingExpected_zero() {
        val check = ReconciledBalanceCheck(
            1,
            at,
            Money(900, Currency.USD),
            expected = Money(900, Currency.USD),
        )

        assertEquals(Money(0, Currency.USD), check.adjustment)
    }

    @Test
    fun adjustment_openingCheck_null() {
        val check =
            ReconciledBalanceCheck(1, at, Money(900, Currency.USD), null)

        assertNull(check.adjustment)
    }
}
