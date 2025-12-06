package org.forestware.expenseledger

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.math.BigDecimal

class AccountTest {
    @Test
    fun depositEmptyAccount_deposit_balanceIsUpdated() {
        val account = Account()
        account.deposit(100)
        assertEquals(BigDecimal(100), account.balance)
    }

    @ParameterizedTest
    @CsvSource(
        "109, 20",
        "-109, 30",
        "128.82, 18.56",
        "-128.82, -19.34",
    )
    fun depositNumberAmount_deposit_amountIsUpdated(
        amount: Double,
        balance: Double
    ) {
        val account = Account(balance)
        account.deposit(amount)
        assertEquals(
            BigDecimal(amount).plus(BigDecimal(balance)),
            account.balance,
        )
    }

    @ParameterizedTest
    @CsvSource(
        "360.60, 9",
        "-360.60, 10",
    )
    fun depositBigDecimalAmount_deposit_amountIsUpdated(
        amount: BigDecimal,
        balance: BigDecimal
    ) {
        val account = Account(balance)
        account.deposit(amount)
        assertEquals(
            amount.plus(balance),
            account.balance,
        )
    }

    @Test
    fun withdrawEmptyAccount_withdraw_balanceIsUpdated() {
        val account = Account()
        account.withdraw(100)
        assertEquals(BigDecimal(100).negate(), account.balance)
    }

    @ParameterizedTest
    @CsvSource(
        "109, 20",
        "-109, 30",
        "128.82, 18.56",
        "-128.82, -19.34",
    )
    fun withdrawNumberAmount_withdraw_amountIsUpdated(
        amount: Double,
        balance: Double,
    ) {
        val account = Account(balance)
        account.withdraw(amount)
        assertEquals(
            BigDecimal(balance).minus(BigDecimal(amount)),
            account.balance,
        )
    }

    @ParameterizedTest
    @CsvSource(
        "360.60, 9",
        "-360.60, 10",
    )
    fun withdrawBigDecimalAmount_withdraw_amountIsUpdated(
        amount: BigDecimal,
        balance: BigDecimal
    ) {
        val account = Account(balance)
        account.withdraw(amount)
        assertEquals(
            balance.minus(amount),
            account.balance,
        )
    }
}