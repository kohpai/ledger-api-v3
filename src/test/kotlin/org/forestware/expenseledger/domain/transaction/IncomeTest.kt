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
    @Test
    fun create_income_accountBalanceUnchanged() {
        val account = Account("Test Account", Money(50, Currency.JPY))

        val income = Income(Money(100, Currency.JPY), account)

        assertEquals(Money(50, Currency.JPY), account.balance)
        assertNotNull(income.occurredAt)
    }

    @Test
    fun create_backdatedIncome_occurredAtKept() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")

        val income = Income(
            Money(100, Currency.JPY),
            account,
            occurredAt = occurredAt,
        )

        assertEquals(occurredAt, income.occurredAt)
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
    fun reverse_editedUncommittedIncome_accountBalanceUnchanged() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.amount = Money(250, Currency.JPY)

        income.reverse()

        assertEquals(Money(50, Currency.JPY), account.balance)
    }

    @Test
    fun commit_editedUncommittedIncome_newAmountApplied() {
        val account = Account("Test Account", Money(50, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.amount = Money(250, Currency.JPY)

        income.commit()

        assertEquals(Money(300, Currency.JPY), account.balance)
    }

    @Test
    fun commit_editedIncome_accountBalanceAdjustedByDifference() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()
        val occurredAt = income.occurredAt
        val category = Category("Other")
        income.amount = Money(250, Currency.JPY)
        income.recategorize(category)
        income.description = "Edited"

        income.commit()

        assertEquals(Money(1250, Currency.JPY), account.balance)
        assertEquals(Money(250, Currency.JPY), income.amount)
        assertEquals(category, income.category)
        assertEquals("Edited", income.description)
        assertEquals(occurredAt, income.occurredAt)
    }

    @Test
    fun recategorize_committedIncome_categoryChangedAndBalanceUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()
        val category = Category("Other")

        income.recategorize(category)

        assertEquals(category, income.category)
        assertEquals(Money(1100, Currency.JPY), account.balance)
    }

    @Test
    fun commit_backdatedIncome_occurredAtChangedAndBalanceUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()
        val occurredAt = Instant.parse("2026-01-02T03:04:05Z")
        income.occurredAt = occurredAt

        income.commit()

        assertEquals(Money(1100, Currency.JPY), account.balance)
        assertEquals(occurredAt, income.occurredAt)
    }

    @Test
    fun commit_movedIncome_oldAccountRestoredAndNewApplied() {
        val oldAccount = Account("Old", Money(1000, Currency.JPY))
        val newAccount = Account("New", Money(50, Currency.USD))
        val income = Income(Money(100, Currency.JPY), oldAccount)
        income.commit()
        income.to = newAccount
        income.amount = Money(10, Currency.USD)

        income.commit()

        assertEquals(Money(1000, Currency.JPY), oldAccount.balance)
        assertEquals(Money(60, Currency.USD), newAccount.balance)
        assertEquals(newAccount, income.to)
    }

    @Test
    fun setAmount_committedIncome_balanceUnchangedUntilCommit() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        income.amount = Money(250, Currency.JPY)

        assertEquals(Money(1100, Currency.JPY), account.balance)
    }

    @Test
    fun commit_editedTwiceIncome_accountBalanceAdjustedOnce() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()
        income.amount = Money(250, Currency.JPY)
        income.amount = Money(300, Currency.JPY)

        income.commit()

        assertEquals(Money(1300, Currency.JPY), account.balance)
    }

    @Test
    fun reverse_editedIncome_committedVersionReversed() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()
        income.amount = Money(250, Currency.JPY)

        income.reverse()

        assertEquals(Money(1000, Currency.JPY), account.balance)
    }

    @Test
    fun commit_differentCurrency_exceptionThrownAndBalanceUnchanged() {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()
        income.amount = Money(250, Currency.USD)

        assertThrows<CurrencyMismatchException> { income.commit() }

        assertEquals(Money(1100, Currency.JPY), account.balance)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun setAmount_nonPositiveAmount_exceptionThrownAndUnchanged(amount: Int) {
        val account = Account("Test Account", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        assertThrows<NonPositiveAmountException> {
            income.amount = Money(amount, Currency.JPY)
        }
        income.commit()

        assertEquals(Money(1100, Currency.JPY), account.balance)
        assertEquals(Money(100, Currency.JPY), income.amount)
    }

    @Test
    fun withoutAccount_itsAccount_returnsNull() {
        val account = Account("Deleted", Money(1000, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        assertNull(income.withoutAccount(account))
    }

    @Test
    fun withoutAccount_otherAccount_returnsItself() {
        val account = Account("Kept", Money(1000, Currency.JPY))
        val deleted = Account("Deleted", Money(0, Currency.JPY))
        val income = Income(Money(100, Currency.JPY), account)
        income.commit()

        assertSame(income, income.withoutAccount(deleted))
    }
}
