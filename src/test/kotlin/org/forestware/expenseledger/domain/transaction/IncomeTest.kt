package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class IncomeTest {
    @Test
    fun create_income_accountBalanceIncreased() {
        val account = Account("Test Account", Money(50, Currency.JPY))

        val income = Income(Money(100, Currency.JPY), account)

        assertEquals(Money(150, Currency.JPY), account.balance)
        assertNotNull(income.occurredAt)
    }

    @Test
    fun reverse_recordedIncome_accountBalanceRestored() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)

        income.reverse()

        assertEquals(Money(50, Currency.JPY), account.balance)
    }
}
