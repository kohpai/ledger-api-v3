package org.forestware.expenseledger

import java.math.BigDecimal

class Account(
    balance: BigDecimal = BigDecimal.ZERO,
    transactions: List<Transaction> = emptyList(),
) {
    constructor(
        balance: Number,
        transactions: List<Transaction> = emptyList(),
    ) : this(BigDecimal(balance.toDouble()), transactions)

    private var _balance: BigDecimal = balance
    private val _transactions = transactions.toMutableList()

    val balance: BigDecimal
        get() = _balance

    val transactions: List<Transaction>
        get() = _transactions.toList()

    fun deposit(amount: BigDecimal) {
        _balance += amount
        _transactions.add(Income(amount, this))
    }

    fun deposit(amount: Number) {
        val amountDouble = amount.toDouble()
        _balance += BigDecimal(amountDouble)
        _transactions.add(Income(BigDecimal(amountDouble), this))
    }

    fun withdraw(amount: BigDecimal) {
        _balance -= amount
        _transactions.add(Expense(amount, this))
    }

    fun withdraw(amount: Number) {
        val amountDouble = amount.toDouble()
        _balance -= (BigDecimal(amountDouble))
        _transactions.add(Expense(BigDecimal(amountDouble), this))
    }
}