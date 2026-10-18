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
    @Test
    fun create_transfer_accountsUnchanged() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))

        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
        )

        assertEquals(Money(100.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(0.0, Currency.USD), toAccount.balance)
        assertNotNull(transfer.occurredAt)
    }

    @Test
    fun create_backdatedTransfer_occurredAtKept() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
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
    fun commit_transfer_accountsUpdated() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
        )

        transfer.commit()

        assertEquals(Money(50.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(50.0, Currency.USD), toAccount.balance)
    }

    @Test
    fun commit_committedTransfer_appliedOnce() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()

        transfer.commit()

        assertEquals(Money(50.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(50.0, Currency.USD), toAccount.balance)
    }

    @Test
    fun reverse_committedTransfer_accountsRestored() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()

        transfer.reverse()

        assertEquals(Money(100.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(0.0, Currency.USD), toAccount.balance)
    }

    @Test
    fun reverse_reversedTransfer_reversedOnce() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        transfer.reverse()

        transfer.reverse()

        assertEquals(Money(100.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(0.0, Currency.USD), toAccount.balance)
    }

    @Test
    fun reverse_uncommittedTransfer_accountsUnchanged() {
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
    fun reverse_editedUncommittedTransfer_accountsUnchanged() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.amount = Money(80.0, Currency.USD)

        transfer.reverse()

        assertEquals(Money(100.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(0.0, Currency.USD), toAccount.balance)
    }

    @Test
    fun commit_editedUncommittedTransfer_newAmountApplied() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.amount = Money(80.0, Currency.USD)

        transfer.commit()

        assertEquals(Money(20.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(80.0, Currency.USD), toAccount.balance)
    }

    @Test
    fun commit_transferCrossCurrency_accountsUpdated() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.THB))
        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            toAccount,
            Money(350.0, Currency.THB),
        )

        transfer.commit()

        assertEquals(Money(90.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(350.0, Currency.THB), toAccount.balance)
    }

    @Test
    fun reverse_committedTransferCrossCurrency_accountsRestored() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.THB))
        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            toAccount,
            Money(350.0, Currency.THB),
        )
        transfer.commit()

        transfer.reverse()

        assertEquals(Money(100.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(0.0, Currency.THB), toAccount.balance)
    }

    @Test
    fun commit_editedTransfer_accountsAdjustedByDifference() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(
            Money(100, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        val occurredAt = transfer.occurredAt
        val category = Category("Other")
        transfer.amount = Money(250, Currency.USD)
        transfer.recategorize(category)
        transfer.description = "Edited"

        transfer.commit()

        assertEquals(Money(750, Currency.USD), fromAccount.balance)
        assertEquals(Money(750, Currency.USD), toAccount.balance)
        assertEquals(Money(250, Currency.USD), transfer.amount)
        assertEquals(category, transfer.category)
        assertEquals("Edited", transfer.description)
        assertEquals(occurredAt, transfer.occurredAt)
    }

    @Test
    fun recategorize_committedTransfer_categoryChangedAndAccountsUnchanged() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(
            Money(100, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        val category = Category("Other")

        transfer.recategorize(category)

        assertEquals(category, transfer.category)
        assertEquals(Money(900, Currency.USD), fromAccount.balance)
        assertEquals(Money(600, Currency.USD), toAccount.balance)
    }

    @Test
    fun commit_backdatedTransfer_occurredAtChangedAndAccountsUnchanged() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(50.0, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")
        transfer.occurredAt = occurredAt

        transfer.commit()

        assertEquals(Money(50.0, Currency.USD), fromAccount.balance)
        assertEquals(Money(50.0, Currency.USD), toAccount.balance)
        assertEquals(occurredAt, transfer.occurredAt)
    }

    @Test
    fun commit_editedTransferCrossCurrency_accountsAdjustedByDifference() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(0, Currency.THB))
        val transfer = Transfer(
            Money(10, Currency.USD),
            fromAccount,
            toAccount,
            Money(350, Currency.THB),
        )
        transfer.commit()
        transfer.amount = Money(20, Currency.USD)
        transfer.convertedAmount = Money(700, Currency.THB)

        transfer.commit()

        assertEquals(Money(980, Currency.USD), fromAccount.balance)
        assertEquals(Money(700, Currency.THB), toAccount.balance)
        assertEquals(Money(700, Currency.THB), transfer.convertedAmount)
    }

    @Test
    fun commit_transferFromMoved_oldAccountRestoredAndNewApplied() {
        val oldFrom = Account("Old Source", Money(1000, Currency.USD))
        val newFrom = Account("New Source", Money(300, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(
            Money(100, Currency.USD),
            oldFrom,
            toAccount,
        )
        transfer.commit()
        transfer.from = newFrom

        transfer.commit()

        assertEquals(Money(1000, Currency.USD), oldFrom.balance)
        assertEquals(Money(200, Currency.USD), newFrom.balance)
        assertEquals(Money(600, Currency.USD), toAccount.balance)
        assertEquals(newFrom, transfer.from)
    }

    @Test
    fun commit_transferToMovedCrossCurrency_oldAccountRestoredAndNewApplied() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val oldTo = Account("Old Destination", Money(500, Currency.USD))
        val newTo = Account("New Destination", Money(0, Currency.THB))
        val transfer = Transfer(
            Money(100, Currency.USD),
            fromAccount,
            oldTo,
        )
        transfer.commit()
        transfer.to = newTo
        transfer.convertedAmount = Money(3500, Currency.THB)

        transfer.commit()

        assertEquals(Money(900, Currency.USD), fromAccount.balance)
        assertEquals(Money(500, Currency.USD), oldTo.balance)
        assertEquals(Money(3500, Currency.THB), newTo.balance)
        assertEquals(newTo, transfer.to)
    }

    @Test
    fun setAmount_committedTransfer_balancesUnchangedUntilCommit() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(
            Money(100, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()

        transfer.amount = Money(250, Currency.USD)

        assertEquals(Money(900, Currency.USD), fromAccount.balance)
        assertEquals(Money(600, Currency.USD), toAccount.balance)
    }

    @Test
    fun commit_editedTwiceTransfer_accountsAdjustedOnce() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(
            Money(100, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        transfer.amount = Money(250, Currency.USD)
        transfer.amount = Money(300, Currency.USD)

        transfer.commit()

        assertEquals(Money(700, Currency.USD), fromAccount.balance)
        assertEquals(Money(800, Currency.USD), toAccount.balance)
    }

    @Test
    fun reverse_editedTransfer_committedVersionReversed() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(
            Money(100, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        transfer.amount = Money(250, Currency.USD)

        transfer.reverse()

        assertEquals(Money(1000, Currency.USD), fromAccount.balance)
        assertEquals(Money(500, Currency.USD), toAccount.balance)
    }

    @Test
    fun commit_differentCurrency_exceptionThrownAndBalancesUnchanged() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(
            Money(100, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        transfer.amount = Money(250, Currency.JPY)

        assertThrows<CurrencyMismatchException> { transfer.commit() }

        assertEquals(Money(900, Currency.USD), fromAccount.balance)
        assertEquals(Money(600, Currency.USD), toAccount.balance)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun setAmount_nonPositiveAmount_exceptionThrownAndUnchanged(amount: Int) {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(
            Money(100, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()

        assertThrows<NonPositiveAmountException> {
            transfer.amount = Money(amount, Currency.USD)
        }
        transfer.commit()

        assertEquals(Money(900, Currency.USD), fromAccount.balance)
        assertEquals(Money(600, Currency.USD), toAccount.balance)
        assertEquals(Money(100, Currency.USD), transfer.amount)
    }

    @Test
    fun commit_convertedAmountOnSameCurrency_exceptionThrownAndUnchanged() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(
            Money(100, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        transfer.convertedAmount = Money(100, Currency.USD)

        assertThrows<TransferException> { transfer.commit() }

        assertEquals(Money(900, Currency.USD), fromAccount.balance)
        assertEquals(Money(600, Currency.USD), toAccount.balance)
    }

    @Test
    fun commit_toSameAccountAsFrom_exceptionThrownAndUnchanged() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(500, Currency.USD))
        val transfer = Transfer(
            Money(100, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        transfer.to = fromAccount

        assertThrows<TransferException> { transfer.commit() }

        assertEquals(Money(900, Currency.USD), fromAccount.balance)
        assertEquals(Money(600, Currency.USD), toAccount.balance)
    }

    @Test
    fun commit_nullConvertedAmountOnCrossCurrency_exceptionThrown() {
        val fromAccount = Account("Source", Money(1000, Currency.USD))
        val toAccount = Account("Destination", Money(0, Currency.THB))
        val transfer = Transfer(
            Money(10, Currency.USD),
            fromAccount,
            toAccount,
            Money(350, Currency.THB),
        )
        transfer.commit()
        transfer.convertedAmount = null

        assertThrows<TransferException> { transfer.commit() }

        assertEquals(Money(990, Currency.USD), fromAccount.balance)
        assertEquals(Money(350, Currency.THB), toAccount.balance)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun setConvertedAmount_nonPositive_exceptionThrownAndUnchanged(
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
        transfer.commit()

        assertThrows<NonPositiveAmountException> {
            transfer.convertedAmount = Money(convertedAmount, Currency.THB)
        }
        transfer.commit()

        assertEquals(Money(990, Currency.USD), fromAccount.balance)
        assertEquals(Money(350, Currency.THB), toAccount.balance)
        assertEquals(Money(350, Currency.THB), transfer.convertedAmount)
    }

    @Test
    fun withoutAccount_toAccount_expenseOnFromAccountWithSameDetails() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Deleted", Money(0.0, Currency.THB))
        val category = Category("Other")
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")
        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            toAccount,
            Money(350.0, Currency.THB),
            category,
            "Moving out",
            occurredAt,
        )
        transfer.commit()

        val expense = assertIs<Expense>(transfer.withoutAccount(toAccount))

        assertEquals(Money(10.0, Currency.USD), expense.amount)
        assertSame(fromAccount, expense.from)
        assertEquals(category, expense.category)
        assertEquals("Moving out", expense.description)
        assertEquals(occurredAt, expense.occurredAt)
        assertEquals(Money(90.0, Currency.USD), fromAccount.balance)
    }

    @Test
    fun withoutAccount_fromAccount_incomeOnToAccountWithConvertedAmount() {
        val fromAccount = Account("Deleted", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.THB))
        val category = Category("Other")
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")
        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            toAccount,
            Money(350.0, Currency.THB),
            category,
            "Moving in",
            occurredAt,
        )
        transfer.commit()

        val income = assertIs<Income>(transfer.withoutAccount(fromAccount))

        assertEquals(Money(350.0, Currency.THB), income.amount)
        assertSame(toAccount, income.to)
        assertEquals(category, income.category)
        assertEquals("Moving in", income.description)
        assertEquals(occurredAt, income.occurredAt)
        assertEquals(Money(350.0, Currency.THB), toAccount.balance)
    }

    @Test
    fun reverse_withoutToAccount_fromAccountRestored() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Deleted", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        val expense = transfer.withoutAccount(toAccount)!!

        expense.reverse()

        assertEquals(Money(100.0, Currency.USD), fromAccount.balance)
    }

    @Test
    fun reverse_withoutFromAccount_toAccountRestored() {
        val fromAccount = Account("Deleted", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()
        val income = transfer.withoutAccount(fromAccount)!!

        income.reverse()

        assertEquals(Money(0.0, Currency.USD), toAccount.balance)
    }

    @Test
    fun withoutAccount_otherAccount_returnsItself() {
        val fromAccount = Account("Source", Money(100.0, Currency.USD))
        val toAccount = Account("Destination", Money(0.0, Currency.USD))
        val deleted = Account("Deleted", Money(0.0, Currency.USD))
        val transfer = Transfer(
            Money(10.0, Currency.USD),
            fromAccount,
            toAccount,
        )
        transfer.commit()

        assertSame(transfer, transfer.withoutAccount(deleted))
    }
}
