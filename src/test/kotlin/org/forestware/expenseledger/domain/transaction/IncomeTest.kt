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

class IncomeTest {
    @Test
    fun create_income_accountBalanceUnchanged() {
        val account = Account("Test Account", Money(50, Currency.JPY))

        val income = Income(Money(100, Currency.JPY), account)

        assertEquals(Money(50, Currency.JPY), account.balance)
        assertNotNull(income.occurredAt)
    }

    @Test
    fun commit_income_accountBalanceIncreased() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)

        income.commit()

        assertEquals(Money(150, Currency.JPY), account.balance)
    }

    @Test
    fun commit_committedIncome_appliedOnce() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        income.commit()

        assertEquals(Money(150, Currency.JPY), account.balance)
    }

    @Test
    fun reverse_committedIncome_accountBalanceRestored() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        income.reverse()

        assertEquals(Money(50, Currency.JPY), account.balance)
    }

    @Test
    fun reverse_reversedIncome_reversedOnce() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()
        income.reverse()

        income.reverse()

        assertEquals(Money(50, Currency.JPY), account.balance)
    }

    @Test
    fun reverse_uncommittedIncome_accountBalanceUnchanged() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)

        income.reverse()

        assertEquals(Money(50, Currency.JPY), account.balance)
    }

    @Test
    fun amend_recordedIncome_accountBalanceAdjustedByDifference() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()
        val occurredAt = income.occurredAt
        val category = Category("Other")

        income.amend(Money(250, Currency.JPY), category, "Edited")

        assertEquals(Money(1250, Currency.JPY), account.balance)
        assertEquals(Money(250, Currency.JPY), income.amount)
        assertEquals(category, income.category)
        assertEquals("Edited", income.description)
        assertEquals(occurredAt, income.occurredAt)
    }

    @Test
    fun amend_omittedArguments_fieldsUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val category = Category("Other")
        val income = Income(Money(100, Currency.JPY), account, category, "Kept")
        income.commit()

        income.amend(amount = Money(250, Currency.JPY))

        assertEquals(category, income.category)
        assertEquals("Kept", income.description)
    }

    @Test
    fun amend_differentCurrency_exceptionThrownAndBalanceUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        assertThrows<CurrencyMismatchException> {
            income.amend(Money(250, Currency.USD))
        }
        assertEquals(Money(1100, Currency.JPY), account.balance)
        assertEquals(Money(100, Currency.JPY), income.amount)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun amend_nonPositiveAmount_exceptionThrownAndBalanceUnchanged(
        amount: Int,
    ) {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        assertThrows<NonPositiveAmountException> {
            income.amend(Money(amount, Currency.JPY))
        }
        assertEquals(Money(1100, Currency.JPY), account.balance)
        assertEquals(Money(100, Currency.JPY), income.amount)
    }

    @Test
    fun amend_convertedAmount_exceptionThrownAndBalanceUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        assertThrows<TransactionException> {
            income.amend(convertedAmount = Money(250, Currency.JPY))
        }
        assertEquals(Money(1100, Currency.JPY), account.balance)
        assertEquals(Money(100, Currency.JPY), income.amount)
    }
}
