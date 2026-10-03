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

class TransferTest {
    @Test
    fun create_transfer_accountsUpdated() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))

        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
        )

        assertEquals(Money(50.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(50.0, Currency.USD), toAccount.balance)
        assertNotNull(transfer.occurredAt)
    }

    @Test
    fun reverse_recordedTransfer_accountsRestored() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
        )

        transfer.reverse()

        assertEquals(Money(100.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(0.0, Currency.USD), toAccount.balance)
    }

    @Test
    fun create_transferCrossCurrency_accountsUpdated() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.THB))

        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            toAccount,
            Money(350.0, Currency.THB),
        )

        assertEquals(Money(90.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(350.0, Currency.THB), toAccount.balance)
        assertNotNull(transfer.occurredAt)
    }

    @Test
    fun reverse_recordedTransferCrossCurrency_accountsRestored() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.THB))
        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            toAccount,
            Money(350.0, Currency.THB),
        )

        transfer.reverse()

        assertEquals(Money(100.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(0.0, Currency.THB), toAccount.balance)
    }

    @Test
    fun amend_recordedTransfer_accountsAdjustedByDifference() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(Money(100, Currency.USD), fromAccount, toAccount)
        val occurredAt = transfer.occurredAt
        val category = Category("Other")

        transfer.amend(
            Money(250, Currency.USD),
            category = category,
            description = "Edited",
        )

        assertEquals(Money(750, Currency.USD), fromAccount.balance)
        assertEquals(Money(750, Currency.USD), toAccount.balance)
        assertEquals(Money(250, Currency.USD), transfer.amount)
        assertEquals(category, transfer.category)
        assertEquals("Edited", transfer.description)
        assertEquals(occurredAt, transfer.occurredAt)
    }

    @Test
    fun amend_omittedArguments_fieldsUnchanged() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(0, Currency.THB))
        val category = Category("Other")
        val transfer = Transfer(
            Money(10, Currency.USD),
            fromAccount,
            toAccount,
            Money(350, Currency.THB),
            category,
            "Kept",
        )

        transfer.amend(amount = Money(20, Currency.USD))

        assertEquals(Money(350, Currency.THB), transfer.convertedAmount)
        assertEquals(category, transfer.category)
        assertEquals("Kept", transfer.description)
    }

    @Test
    fun amend_recordedTransferCrossCurrency_accountsAdjustedByDifference() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(0, Currency.THB))
        val transfer = Transfer(
            Money(10, Currency.USD),
            fromAccount,
            toAccount,
            Money(350, Currency.THB),
        )

        transfer.amend(
            Money(20, Currency.USD),
            convertedAmount = Money(700, Currency.THB),
        )

        assertEquals(Money(980, Currency.USD), fromAccount.balance)
        assertEquals(Money(700, Currency.THB), toAccount.balance)
        assertEquals(Money(700, Currency.THB), transfer.convertedAmount)
    }

    @Test
    fun amend_differentCurrency_exceptionThrownAndBalancesUnchanged() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(Money(100, Currency.USD), fromAccount, toAccount)

        assertThrows<CurrencyMismatchException> {
            transfer.amend(Money(250, Currency.JPY))
        }
        assertEquals(Money(900, Currency.USD), fromAccount.balance)
        assertEquals(Money(600, Currency.USD), toAccount.balance)
        assertEquals(Money(100, Currency.USD), transfer.amount)
    }

    @Test
    fun amend_convertedAmountOnSameCurrency_exceptionThrown() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(Money(100, Currency.USD), fromAccount, toAccount)

        assertThrows<TransferException> {
            transfer.amend(convertedAmount = Money(100, Currency.USD))
        }
        assertEquals(Money(900, Currency.USD), fromAccount.balance)
        assertEquals(Money(600, Currency.USD), toAccount.balance)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun amend_nonPositiveAmount_exceptionThrownAndBalancesUnchanged(
        amount: Int,
    ) {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(Money(100, Currency.USD), fromAccount, toAccount)

        assertThrows<NonPositiveAmountException> {
            transfer.amend(Money(amount, Currency.USD))
        }
        assertEquals(Money(900, Currency.USD), fromAccount.balance)
        assertEquals(Money(600, Currency.USD), toAccount.balance)
        assertEquals(Money(100, Currency.USD), transfer.amount)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun amend_nonPositiveConvertedAmount_exceptionThrown(
        convertedAmount: Int,
    ) {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(0, Currency.THB))
        val transfer = Transfer(
            Money(10, Currency.USD),
            fromAccount,
            toAccount,
            Money(350, Currency.THB),
        )

        assertThrows<NonPositiveAmountException> {
            transfer.amend(convertedAmount = Money(convertedAmount, Currency.THB))
        }
        assertEquals(Money(350, Currency.THB), toAccount.balance)
    }
}
