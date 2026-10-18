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
    @Test
    fun create_expense_accountBalanceUnchanged() {
        val account = Account("Test Account", Money(50, Currency.JPY))

        val expense = Expense(Money(100, Currency.JPY), account)

        assertEquals(Money(50, Currency.JPY), account.balance)
        assertNotNull(expense.occurredAt)
    }

    @Test
    fun create_backdatedExpense_occurredAtKept() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")

        val expense = Expense(
            Money(100, Currency.JPY),
            account,
            occurredAt = occurredAt,
        )

        assertEquals(occurredAt, expense.occurredAt)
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
    fun reverse_editedUncommittedExpense_accountBalanceUnchanged() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.amount = Money(250, Currency.JPY)

        expense.reverse()

        assertEquals(Money(50, Currency.JPY), account.balance)
    }

    @Test
    fun commit_editedUncommittedExpense_newAmountApplied() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.amount = Money(250, Currency.JPY)

        expense.commit()

        assertEquals(Money(-200, Currency.JPY), account.balance)
    }

    @Test
    fun commit_editedExpense_accountBalanceAdjustedByDifference() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()
        val occurredAt = expense.occurredAt
        val category = Category("Other")
        expense.amount = Money(250, Currency.JPY)
        expense.recategorize(category)
        expense.description = "Edited"

        expense.commit()

        assertEquals(Money(750, Currency.JPY), account.balance)
        assertEquals(Money(250, Currency.JPY), expense.amount)
        assertEquals(category, expense.category)
        assertEquals("Edited", expense.description)
        assertEquals(occurredAt, expense.occurredAt)
    }

    @Test
    fun recategorize_committedExpense_categoryChangedAndBalanceUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()
        val category = Category("Other")

        expense.recategorize(category)

        assertEquals(category, expense.category)
        assertEquals(Money(900, Currency.JPY), account.balance)
    }

    @Test
    fun commit_backdatedExpense_occurredAtChangedAndBalanceUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")
        expense.occurredAt = occurredAt

        expense.commit()

        assertEquals(Money(900, Currency.JPY), account.balance)
        assertEquals(occurredAt, expense.occurredAt)
    }

    @Test
    fun commit_movedExpense_oldAccountRestoredAndNewApplied() {
        val oldAccount = Account("Old", Money(1000, Currency.JPY))
        val newAccount = Account("New", Money(50, Currency.USD))
        val expense = Expense(Money(100, Currency.JPY), oldAccount)
        expense.commit()
        expense.from = newAccount
        expense.amount = Money(10, Currency.USD)

        expense.commit()

        assertEquals(Money(1000, Currency.JPY), oldAccount.balance)
        assertEquals(Money(40, Currency.USD), newAccount.balance)
        assertEquals(newAccount, expense.from)
    }

    @Test
    fun setAmount_committedExpense_balanceUnchangedUntilCommit() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        expense.amount = Money(250, Currency.JPY)

        assertEquals(Money(900, Currency.JPY), account.balance)
    }

    @Test
    fun commit_editedTwiceExpense_accountBalanceAdjustedOnce() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()
        expense.amount = Money(250, Currency.JPY)
        expense.amount = Money(300, Currency.JPY)

        expense.commit()

        assertEquals(Money(700, Currency.JPY), account.balance)
    }

    @Test
    fun reverse_editedExpense_committedVersionReversed() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()
        expense.amount = Money(250, Currency.JPY)

        expense.reverse()

        assertEquals(Money(1000, Currency.JPY), account.balance)
    }

    @Test
    fun commit_differentCurrency_exceptionThrownAndBalanceUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()
        expense.amount = Money(250, Currency.USD)

        assertThrows<CurrencyMismatchException> { expense.commit() }

        assertEquals(Money(900, Currency.JPY), account.balance)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun setAmount_nonPositiveAmount_exceptionThrownAndUnchanged(amount: Int) {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        assertThrows<NonPositiveAmountException> {
            expense.amount = Money(amount, Currency.JPY)
        }
        expense.commit()

        assertEquals(Money(900, Currency.JPY), account.balance)
        assertEquals(Money(100, Currency.JPY), expense.amount)
    }

    @Test
    fun withoutAccount_itsAccount_returnsNull() {
        val account = Account("Deleted", Money(1000, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        assertNull(expense.withoutAccount(account))
    }

    @Test
    fun withoutAccount_otherAccount_returnsItself() {
        val account = Account("Kept", Money(1000, Currency.JPY))
        val deleted = Account("Deleted", Money(0, Currency.JPY))
        val expense = Expense(Money(100, Currency.JPY), account)
        expense.commit()

        assertSame(expense, expense.withoutAccount(deleted))
    }
}
