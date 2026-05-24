package org.forestware.expenseledger

import org.junit.jupiter.api.assertThrows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IncomeTest {
    @Test
    fun commit_uncommittedIncome_accountBalanceIncreased() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)

        income.commit()

        assertEquals(Money(150, Currency.JPY), account.balance)
        assertTrue(income.isCommitted)
    }

    @Test
    fun commit_committedIncome_exceptionThrown() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        assertThrows<TransactionException> { income.commit() }
    }

    @Test
    fun rollBack_committedIncome_accountBalanceRestored() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        income.rollBack()

        assertEquals(Money(50, Currency.JPY), account.balance)
        assertFalse(income.isCommitted)
    }

    @Test
    fun rollBack_uncommittedIncome_exceptionThrown() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)

        assertThrows<TransactionException> { income.rollBack() }
    }
}
