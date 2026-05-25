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

class ExpenseTest {
    @Test
    fun commit_uncommittedExpense_accountBalanceDecreased() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)

        expense.commit()

        assertEquals(Money(-50, Currency.JPY), account.balance)
        assertTrue(expense.isCommitted)
        assertNotNull(expense.committedAt)
    }

    @Test
    fun commit_committedExpense_exceptionThrown() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        assertThrows<TransactionException> { expense.commit() }
    }

    @Test
    fun rollBack_committedExpense_accountBalanceRestored() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        expense.rollBack()

        assertEquals(Money(50, Currency.JPY), account.balance)
        assertFalse(expense.isCommitted)
        assertNull(expense.committedAt)
    }

    @Test
    fun rollBack_uncommittedExpense_exceptionThrown() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)

        assertThrows<TransactionException> { expense.rollBack() }
    }
}
