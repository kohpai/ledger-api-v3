package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import org.junit.jupiter.api.assertThrows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IncomeTest {
    @Test
    fun commit_uncommittedIncome_accountBalanceIncreased() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)

        income.commit()

        assertEquals(Money(150, Currency.JPY), account.balance)
        assertTrue(income.isCommitted)
        assertNotNull(income.committedAt)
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
        assertNull(income.committedAt)
    }

    @Test
    fun rollBack_uncommittedIncome_exceptionThrown() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)

        assertThrows<TransactionException> { income.rollBack() }
    }
}
