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

class IncomeTest {
    private val account = Account("Test Account", Currency.JPY)

    @Test
    fun create_income_occurredAtNow() {
        val income = Income(Money(100, Currency.JPY), account)

        assertNotNull(income.occurredAt)
    }

    @Test
    fun create_backdatedIncome_occurredAtKept() {
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")

        val income = Income(
            Money(100, Currency.JPY),
            account,
            occurredAt = occurredAt,
        )

        assertEquals(occurredAt, income.occurredAt)
    }

    @Test
    fun requireValid_differentCurrency_exceptionThrown() {
        val income = Income(Money(100, Currency.JPY), account)
        income.amount = Money(250, Currency.USD)

        assertThrows<CurrencyMismatchException> { income.requireValid() }
    }

    @Test
    fun requireValid_movedToAccountOfItsCurrency_noException() {
        val income = Income(Money(100, Currency.JPY), account)
        income.amount = Money(250, Currency.USD)
        income.to = Account("Dollars", Currency.USD)

        income.requireValid()
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun setAmount_nonPositiveAmount_exceptionThrownAndUnchanged(amount: Int) {
        val income = Income(Money(100, Currency.JPY), account)

        assertThrows<NonPositiveAmountException> {
            income.amount = Money(amount, Currency.JPY)
        }

        assertEquals(Money(100, Currency.JPY), income.amount)
    }

    @Test
    fun withoutAccount_itsAccount_returnsNull() {
        val income = Income(Money(100, Currency.JPY), account)

        assertNull(income.withoutAccount(account))
    }

    @Test
    fun withoutAccount_otherAccount_returnsItself() {
        val deleted = Account("Deleted", Currency.JPY)
        val income = Income(Money(100, Currency.JPY), account)

        assertSame(income, income.withoutAccount(deleted))
    }
}
