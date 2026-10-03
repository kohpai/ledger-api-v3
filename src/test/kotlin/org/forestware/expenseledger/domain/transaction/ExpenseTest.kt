package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ExpenseTest {
    @Test
    fun create_expense_accountBalanceDecreased() {
        val account = Account("Test Account", Money(50, Currency.JPY))

        val expense = Expense(Money(100, Currency.JPY), account)

        assertEquals(Money(-50, Currency.JPY), account.balance)
        assertNotNull(expense.occurredAt)
    }

    @Test
    fun reverse_recordedExpense_accountBalanceRestored() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)

        expense.reverse()

        assertEquals(Money(50, Currency.JPY), account.balance)
    }
}
