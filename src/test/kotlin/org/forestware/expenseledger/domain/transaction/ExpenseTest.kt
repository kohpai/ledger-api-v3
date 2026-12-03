package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.CurrencyMismatchException
import org.forestware.expenseledger.domain.Money
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class ExpenseTest {
    private val account = Account("Test Account", Currency.JPY)

    @Test
    fun create_expense_occurredAtNow() {
        val expense = Expense(Money(100, Currency.JPY), account)

        assertNotNull(expense.occurredAt)
    }

    @Test
    fun create_backdatedExpense_occurredAtKept() {
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")

        val expense = Expense(
            Money(100, Currency.JPY),
            account,
            occurredAt = occurredAt,
        )

        assertEquals(occurredAt, expense.occurredAt)
    }

    @Test
    fun requireValid_differentCurrency_exceptionThrown() {
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.amount = Money(250, Currency.USD)

        assertThrows<CurrencyMismatchException> { expense.requireValid() }
    }

    @Test
    fun requireValid_movedToAccountOfItsCurrency_noException() {
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.amount = Money(250, Currency.USD)
        expense.from = Account("Dollars", Currency.USD)

        expense.requireValid()
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun setAmount_nonPositiveAmount_exceptionThrownAndUnchanged(amount: Int) {
        val expense = Expense(Money(100, Currency.JPY), account)

        assertThrows<NonPositiveAmountException> {
            expense.amount = Money(amount, Currency.JPY)
        }

        assertEquals(Money(100, Currency.JPY), expense.amount)
    }

    @Test
    fun withoutAccount_itsAccount_returnsNull() {
        val expense = Expense(Money(100, Currency.JPY), account)

        assertNull(expense.withoutAccount(account))
    }

    @Test
    fun withoutAccount_otherAccount_returnsItself() {
        val deleted = Account("Deleted", Currency.JPY)
        val expense = Expense(Money(100, Currency.JPY), account)

        assertSame(expense, expense.withoutAccount(deleted))
    }
}
