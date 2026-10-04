package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.CurrencyMismatchException
import org.forestware.expenseledger.domain.Money
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ExpenseTest {
    @Test
    fun create_expense_accountBalanceUnchanged() {
        val account = Account("Test Account", Money(50, Currency.JPY))

        val expense = Expense(Money(100, Currency.JPY), account)

        assertEquals(Money(50, Currency.JPY), account.balance)
        assertNotNull(expense.occurredAt)
    }

    @Test
    fun commit_expense_accountBalanceDecreased() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)

        expense.commit()

        assertEquals(Money(-50, Currency.JPY), account.balance)
    }

    @Test
    fun commit_committedExpense_appliedOnce() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        expense.commit()

        assertEquals(Money(-50, Currency.JPY), account.balance)
    }

    @Test
    fun reverse_committedExpense_accountBalanceRestored() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        expense.reverse()

        assertEquals(Money(50, Currency.JPY), account.balance)
    }

    @Test
    fun reverse_reversedExpense_reversedOnce() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()
        expense.reverse()

        expense.reverse()

        assertEquals(Money(50, Currency.JPY), account.balance)
    }

    @Test
    fun reverse_uncommittedExpense_accountBalanceUnchanged() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)

        expense.reverse()

        assertEquals(Money(50, Currency.JPY), account.balance)
    }

    @Test
    fun amend_recordedExpense_accountBalanceAdjustedByDifference() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()
        val occurredAt = expense.occurredAt
        val category = Category("Other")

        expense.amend(Money(250, Currency.JPY), category, "Edited")

        assertEquals(Money(750, Currency.JPY), account.balance)
        assertEquals(Money(250, Currency.JPY), expense.amount)
        assertEquals(category, expense.category)
        assertEquals("Edited", expense.description)
        assertEquals(occurredAt, expense.occurredAt)
    }

    @Test
    fun amend_omittedArguments_fieldsUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val category = Category("Other")
        val expense = Expense(Money(100, Currency.JPY), account, category, "Kept")
        expense.commit()

        expense.amend(amount = Money(250, Currency.JPY))

        assertEquals(category, expense.category)
        assertEquals("Kept", expense.description)
    }

    @Test
    fun amend_differentCurrency_exceptionThrownAndBalanceUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        assertThrows<CurrencyMismatchException> {
            expense.amend(Money(250, Currency.USD))
        }
        assertEquals(Money(900, Currency.JPY), account.balance)
        assertEquals(Money(100, Currency.JPY), expense.amount)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun amend_nonPositiveAmount_exceptionThrownAndBalanceUnchanged(
        amount: Int,
    ) {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        assertThrows<NonPositiveAmountException> {
            expense.amend(Money(amount, Currency.JPY))
        }
        assertEquals(Money(900, Currency.JPY), account.balance)
        assertEquals(Money(100, Currency.JPY), expense.amount)
    }

    @Test
    fun amend_convertedAmount_exceptionThrownAndBalanceUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        assertThrows<TransactionException> {
            expense.amend(convertedAmount = Money(250, Currency.JPY))
        }
        assertEquals(Money(900, Currency.JPY), account.balance)
        assertEquals(Money(100, Currency.JPY), expense.amount)
    }
}
