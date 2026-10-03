package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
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
}
