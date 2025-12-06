package org.forestware.expenseledger

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.math.BigDecimal

class AccountTest {
    @Test
    fun emptyAccount_deposit_balanceIsUpdatedAndTransactionIsRecorded() {
        val account = Account()
        account.deposit(100)
        assertEquals(BigDecimal(100), account.balance)
        assertEquals(1, account.transactions.size)

        val lastTransaction = account.transactions.last()
        assertEquals(Income::class, lastTransaction::class)
        assertEquals(BigDecimal(100), lastTransaction.amount)
    }

    @ParameterizedTest
    @CsvSource(
        "109, 20",
        "-109, 30",
        "128.82, 18.56",
        "-128.82, -19.34",
    )
    fun numberAmount_deposit_amountIsUpdatedAndTransactionIsRecorded(
        amount: Double,
        balance: Double
    ) {
        val account = Account(balance)
        account.deposit(amount)
        assertEquals(
            BigDecimal(amount).plus(BigDecimal(balance)),
            account.balance,
        )
        assertEquals(1, account.transactions.size)

        val lastTransaction = account.transactions.last()
        assertEquals(Income::class, lastTransaction::class)
        assertEquals(BigDecimal(amount), lastTransaction.amount)
    }

    @ParameterizedTest
    @CsvSource(
        "360.60, 9",
        "-360.60, 10",
    )
    fun bigDecimalAmount_deposit_amountIsUpdatedAndTransactionIsRecorded(
        amount: BigDecimal,
        balance: BigDecimal
    ) {
        val account = Account(balance)
        account.deposit(amount)
        assertEquals(
            amount.plus(balance),
            account.balance,
        )

        assertEquals(1, account.transactions.size)

        val lastTransaction = account.transactions.last()
        assertEquals(Income::class, lastTransaction::class)
        assertEquals(amount, lastTransaction.amount)
    }

    @Test
    fun emptyAccount_withdraw_balanceIsUpdatedAndTransactionIsRecorded() {
        val account = Account()
        account.withdraw(100)
        assertEquals(BigDecimal(100).negate(), account.balance)

        assertEquals(1, account.transactions.size)

        val lastTransaction = account.transactions.last()
        assertEquals(Expense::class, lastTransaction::class)
        assertEquals(BigDecimal(100), lastTransaction.amount)
    }

    @ParameterizedTest
    @CsvSource(
        "109, 20",
        "-109, 30",
        "128.82, 18.56",
        "-128.82, -19.34",
    )
    fun numberAmount_withdraw_amountIsUpdatedAndTransactionIsRecorded(
        amount: Double,
        balance: Double,
    ) {
        val account = Account(balance)
        account.withdraw(amount)
        assertEquals(
            BigDecimal(balance).minus(BigDecimal(amount)),
            account.balance,
        )

        assertEquals(1, account.transactions.size)

        val lastTransaction = account.transactions.last()
        assertEquals(Expense::class, lastTransaction::class)
        assertEquals(BigDecimal(amount), lastTransaction.amount)
    }

    @ParameterizedTest
    @CsvSource(
        "360.60, 9",
        "-360.60, 10",
    )
    fun bigDecimalAmount_withdraw_amountIsUpdatedAndTransactionIsRecorded(
        amount: BigDecimal,
        balance: BigDecimal
    ) {
        val account = Account(balance)
        account.withdraw(amount)
        assertEquals(
            balance.minus(amount),
            account.balance,
        )

        assertEquals(1, account.transactions.size)

        val lastTransaction = account.transactions.last()
        assertEquals(Expense::class, lastTransaction::class)
        assertEquals(amount, lastTransaction.amount)
    }

    @Test
    fun preExistingTransactions_deposit_transactionsAreAppended() {
        val tmpAccount = Account(BigDecimal(100))
        val transactions = listOf(Expense(BigDecimal(10), tmpAccount))
        val account = Account(transactions = transactions)
        account.deposit(20)
        val recordedTransactions = account.transactions
        assertEquals(2, recordedTransactions.size)
        assertEquals(transactions.first(), recordedTransactions.first())
        assertEquals(
            Income(BigDecimal(20), account),
            recordedTransactions.last(),
        )
    }
}