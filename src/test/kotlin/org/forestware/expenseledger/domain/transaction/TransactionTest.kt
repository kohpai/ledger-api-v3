package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.CurrencyMismatchException
import org.forestware.expenseledger.domain.Money
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class TransactionTest {
    private val fromAccount = Account("From Account", Money(0, Currency.USD))
    private val toAccount = Account("To Account", Money(0, Currency.JPY))

    @Test
    fun createExpense_differentCurrencies_exceptionThrown() {
        val amount = Money(100, Currency.THB)

        assertThrows(CurrencyMismatchException::class.java) {
            Expense(amount, fromAccount)
        }
    }

    @Test
    fun createIncome_differentCurrencies_exceptionThrown() {
        val amount = Money(100, Currency.EUR)

        assertThrows(CurrencyMismatchException::class.java) {
            Income(amount, toAccount)
        }
    }

    @Test
    fun createTransfer_differentCurrenciesFromAccount_exceptionThrown() {
        val amount = Money(100, Currency.THB)

        assertThrows(CurrencyMismatchException::class.java) {
            Transfer(amount, fromAccount, toAccount)
        }
    }

    @Test
    fun createTransfer_sameCurrenciesButWithConvertedAmount_exceptionThrown() {
        val fromAccount = Account("From Account", Money(0, Currency.JPY))
        val toAccount = Account("To Account", Money(0, Currency.JPY))
        val amount = Money(100, Currency.JPY)
        val convertedAmount = Money(100, Currency.JPY)

        assertThrows(TransferException::class.java) {
            Transfer(amount, fromAccount, toAccount, convertedAmount)
        }
    }

    @Test
    fun createTransfer_sameAccount_exceptionThrown() {
        val amount = Money(100, Currency.USD)

        assertThrows(TransferException::class.java) {
            Transfer(amount, fromAccount, fromAccount)
        }
    }

    @Test
    fun createTransfer_differentCurrenciesToAccount_exceptionThrown() {
        val amount = Money(100, Currency.USD)
        val convertedAmount = Money(100, Currency.USD)

        assertThrows(CurrencyMismatchException::class.java) {
            Transfer(amount, fromAccount, toAccount, convertedAmount)
        }
    }

    @Test
    fun createTransfer_differentCurrenciesNoConvertedAmount_exceptionThrown() {
        val amount = Money(100, Currency.USD)

        assertThrows(TransferException::class.java) {
            Transfer(amount, fromAccount, toAccount)
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun createExpense_nonPositiveAmount_exceptionThrown(amount: Int) {
        assertThrows(NonPositiveAmountException::class.java) {
            Expense(Money(amount, Currency.USD), fromAccount)
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun createIncome_nonPositiveAmount_exceptionThrown(amount: Int) {
        assertThrows(NonPositiveAmountException::class.java) {
            Income(Money(amount, Currency.JPY), toAccount)
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun createTransfer_nonPositiveAmount_exceptionThrown(amount: Int) {
        assertThrows(NonPositiveAmountException::class.java) {
            Transfer(
                Money(amount, Currency.USD),
                fromAccount,
                toAccount,
                Money(100, Currency.JPY),
            )
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -100])
    fun createTransfer_nonPositiveConvertedAmount_exceptionThrown(
        convertedAmount: Int,
    ) {
        assertThrows(NonPositiveAmountException::class.java) {
            Transfer(
                Money(100, Currency.USD),
                fromAccount,
                toAccount,
                Money(convertedAmount, Currency.JPY),
            )
        }
    }
}
