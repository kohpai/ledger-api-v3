package org.forestware.expenseledger

import java.math.BigDecimal

class Account(balance: BigDecimal) {
    constructor() : this(BigDecimal.ZERO)
    constructor(balance: Long) : this(BigDecimal(balance))
    constructor(balance: Double) : this(BigDecimal(balance))

    var balance: BigDecimal = balance
        private set

    fun deposit(amount: BigDecimal) {
        balance = balance.plus(amount)
    }

    fun deposit(amount: Long) {
        balance = balance.plus(BigDecimal(amount))
    }

    fun deposit(amount: Double) {
        balance = balance.plus(BigDecimal(amount))
    }
}