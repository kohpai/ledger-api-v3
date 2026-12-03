package org.forestware.expenseledger.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class AccountTest {
    @Test
    fun deposit_matchingCurrencies_balanceIncreases() {
        val account = Account("Test Account", Money(100, Currency.USD))
        val depositAmount = Money(50, Currency.USD)

        account.deposit(depositAmount)
        assertEquals(Money(150, Currency.USD), account.balance)
    }

    @Test
    fun withdraw_matchingCurrencies_balanceDecrease() {
        val account = Account("Test Account", Money(100, Currency.USD))
        val withdrawalAmount = Money(50, Currency.USD)

        account.withdraw(withdrawalAmount)
        assertEquals(Money(50, Currency.USD), account.balance)
    }

    @Test
    fun withdraw_insufficientBalance_negativeBalance() {
        val account = Account("Test Account", Money(100, Currency.USD))
        val withdrawalAmount = Money(150, Currency.USD)

        account.withdraw(withdrawalAmount)
        assertEquals(Money(-50, Currency.USD), account.balance)
    }

    @Test
    fun deposit_differentCurrency_exceptionThrown() {
        val account = Account("Test Account", Money(100, Currency.USD))
        val depositAmount = Money(50, Currency.EUR)

        assertThrows(CurrencyMismatchException::class.java) {
            account.deposit(depositAmount)
        }
    }

    @Test
    fun withdraw_differentCurrency_exceptionThrown() {
        val account = Account("Test Account", Money(100, Currency.USD))
        val withdrawalAmount = Money(50, Currency.EUR)

        assertThrows(CurrencyMismatchException::class.java) {
            account.withdraw(withdrawalAmount)
        }
    }

    @Test
    fun setName_newName_nameChanged() {
        val account = Account("Test Account", Money(100, Currency.USD))

        account.name = "Renamed"
        assertEquals("Renamed", account.name)
    }

    @Test
    fun constructor_paddedName_nameTrimmed() {
        val account = Account("  Wallet ", Money(100, Currency.USD))

        assertEquals("Wallet", account.name)
    }

    @Test
    fun constructor_blankName_exceptionThrown() {
        assertThrows(BlankNameException::class.java) {
            Account(" \t ", Money(100, Currency.USD))
        }
    }

    @Test
    fun setName_paddedName_nameTrimmed() {
        val account = Account("Test Account", Money(100, Currency.USD))

        account.name = " Renamed  "
        assertEquals("Renamed", account.name)
    }

    @Test
    fun setName_blankName_exceptionThrown() {
        val account = Account("Test Account", Money(100, Currency.USD))

        assertThrows(BlankNameException::class.java) { account.name = "  " }
        assertEquals("Test Account", account.name)
    }

    @Test
    fun correctBalance_matchingCurrency_balanceReplaced() {
        val account = Account("Test Account", Money(100, Currency.USD))

        account.correctBalance(Money(42, Currency.USD))
        assertEquals(Money(42, Currency.USD), account.balance)
    }

    @Test
    fun correctBalance_differentCurrency_exceptionThrown() {
        val account = Account("Test Account", Money(100, Currency.USD))

        assertThrows(CurrencyMismatchException::class.java) {
            account.correctBalance(Money(42, Currency.EUR))
        }
        assertEquals(Money(100, Currency.USD), account.balance)
    }
}
