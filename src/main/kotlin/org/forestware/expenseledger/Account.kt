package org.forestware.expenseledger

import java.math.BigDecimal

class Account(balance: BigDecimal) {
    constructor() : this(BigDecimal.ZERO)
    constructor(balance: Number) : this(BigDecimal(balance.toDouble()))

    var balance: BigDecimal = balance
        private set

    fun deposit(amount: BigDecimal) {
        balance = balance.plus(amount)
    }

    fun deposit(amount: Number) {
        balance = balance.plus(BigDecimal(amount.toDouble()))
    }

    fun withdraw(amount: BigDecimal) {
        balance = balance.minus(amount)
    }

    fun withdraw(amount: Number) {
        balance = balance.minus(BigDecimal(amount.toDouble()))
    }
}