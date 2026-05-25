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

class TransferTest {
    @Test
    fun commit_uncommittedTransfer_accountsUpdated() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer =
            Transfer(Money(50.0, Currency.USD), fromAccount, toAccount)

        transfer.commit()

        assertEquals(Money(50.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(50.0, Currency.USD), toAccount.balance)
        assertTrue(transfer.isCommitted)
        assertNotNull(transfer.committedAt)
    }

    @Test
    fun commit_committedTransfer_throwsException() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer =
            Transfer(Money(50.0, Currency.USD), fromAccount, toAccount)

        transfer.commit()

        assertThrows<TransactionException> { transfer.commit() }
    }

    @Test
    fun rollBack_committedTransfer_accountsRestored() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer =
            Transfer(Money(50.0, Currency.USD), fromAccount, toAccount)

        transfer.commit()
        transfer.rollBack()

        assertEquals(Money(100.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(0.0, Currency.USD), toAccount.balance)
        assertFalse(transfer.isCommitted)
        assertNull(transfer.committedAt)
    }

    @Test
    fun rollBack_uncommittedTransfer_throwsException() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer =
            Transfer(Money(50.0, Currency.USD), fromAccount, toAccount)

        assertThrows<TransactionException> { transfer.rollBack() }
    }
}
