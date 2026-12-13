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
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame

class TransferTest {
    private val fromAccount = Account("Source", Currency.USD)
    private val toAccount = Account("Destination", Currency.USD)
    private val thbAccount = Account("Baht", Currency.THB)

    @Test
    fun create_transfer_occurredAtNow() {
        val transfer = Transfer(Money(50, Currency.USD), fromAccount, toAccount)

        assertNotNull(transfer.occurredAt)
    }

    @Test
    fun create_backdatedTransfer_occurredAtKept() {
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")

        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
            occurredAt = occurredAt,
        )

        assertEquals(occurredAt, transfer.occurredAt)
    }

    @Test
    fun requireValid_differentCurrency_exceptionThrown() {
        val transfer =
            Transfer(Money(100, Currency.USD), fromAccount, toAccount)
        transfer.amount = Money(250, Currency.JPY)

        assertThrows<CurrencyMismatchException> { transfer.requireValid() }
    }

    @Test
    fun requireValid_movedToAccountOfOtherCurrencyWithConversion_noException() {
        val transfer =
            Transfer(Money(100, Currency.USD), fromAccount, toAccount)
        transfer.to = thbAccount
        transfer.convertedAmount = Money(3500, Currency.THB)

        transfer.requireValid()
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun setAmount_nonPositiveAmount_exceptionThrownAndUnchanged(amount: Int) {
        val transfer =
            Transfer(Money(100, Currency.USD), fromAccount, toAccount)

        assertThrows<NonPositiveAmountException> {
            transfer.amount = Money(amount, Currency.USD)
        }

        assertEquals(Money(100, Currency.USD), transfer.amount)
    }

    @Test
    fun requireValid_convertedAmountOnSameCurrency_exceptionThrown() {
        val transfer =
            Transfer(Money(100, Currency.USD), fromAccount, toAccount)
        transfer.convertedAmount = Money(100, Currency.USD)

        assertThrows<TransferException> { transfer.requireValid() }
    }

    @Test
    fun requireValid_toSameAccountAsFrom_exceptionThrown() {
        val transfer =
            Transfer(Money(100, Currency.USD), fromAccount, toAccount)
        transfer.to = fromAccount

        assertThrows<TransferException> { transfer.requireValid() }
    }

    @Test
    fun requireValid_nullConvertedAmountOnCrossCurrency_exceptionThrown() {
        val transfer = Transfer(
            Money(10, Currency.USD),
            fromAccount,
            thbAccount,
            Money(350, Currency.THB),
        )
        transfer.convertedAmount = null

        assertThrows<TransferException> { transfer.requireValid() }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun setConvertedAmount_nonPositive_exceptionThrownAndUnchanged(
        convertedAmount: Int,
    ) {
        val transfer = Transfer(
            Money(10, Currency.USD),
            fromAccount,
            thbAccount,
            Money(350, Currency.THB),
        )

        assertThrows<NonPositiveAmountException> {
            transfer.convertedAmount = Money(convertedAmount, Currency.THB)
        }

        assertEquals(Money(350, Currency.THB), transfer.convertedAmount)
    }

    @Test
    fun withoutAccount_toAccount_expenseOnFromAccountWithSameDetails() {
        val category = Category("Other")
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")
        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            thbAccount,
            Money(350.0, Currency.THB),
            category,
            "Moving out",
            occurredAt,
        )

        val expense = assertIs<Expense>(transfer.withoutAccount(thbAccount))

        assertEquals(Money(10.0, Currency.USD), expense.amount)
        assertSame(fromAccount, expense.from)
        assertEquals(category, expense.category)
        assertEquals("Moving out", expense.description)
        assertEquals(occurredAt, expense.occurredAt)
    }

    @Test
    fun withoutAccount_fromAccount_incomeOnToAccountWithConvertedAmount() {
        val category = Category("Other")
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")
        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            thbAccount,
            Money(350.0, Currency.THB),
            category,
            "Moving in",
            occurredAt,
        )

        val income = assertIs<Income>(transfer.withoutAccount(fromAccount))

        assertEquals(Money(350.0, Currency.THB), income.amount)
        assertSame(thbAccount, income.to)
        assertEquals(category, income.category)
        assertEquals("Moving in", income.description)
        assertEquals(occurredAt, income.occurredAt)
    }

    @Test
    fun withoutAccount_otherAccount_returnsItself() {
        val deleted = Account("Deleted", Currency.USD)
        val transfer =
            Transfer(Money(10.0, Currency.USD), fromAccount, toAccount)

        assertSame(transfer, transfer.withoutAccount(deleted))
    }
}
