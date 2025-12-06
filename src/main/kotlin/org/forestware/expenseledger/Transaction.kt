package org.forestware.expenseledger

import java.math.BigDecimal

abstract class Transaction(open val amount: BigDecimal)

data class Income(override val amount: BigDecimal, val to: Account) :
    Transaction(amount)

data class Expense(override val amount: BigDecimal, val from: Account) :
    Transaction(amount)

data class Transfer(
    override val amount: BigDecimal,
    val from: Account,
    val to: Account
) : Transaction(amount)