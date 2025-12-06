package org.forestware.expenseledger

import java.math.BigDecimal

abstract class Transaction(val amount: BigDecimal) {
    override fun equals(other: Any?): Boolean =
        other is Transaction && other.amount == amount
}

class Income(amount: BigDecimal, val to: Account) : Transaction(amount) {
    override fun equals(other: Any?): Boolean =
        other is Income && super.equals(other) && other.to == to
}

class Expense(amount: BigDecimal, val from: Account) : Transaction(amount) {
    override fun equals(other: Any?): Boolean =
        other is Expense && super.equals(other) && other.from == from
}

class Transfer(amount: BigDecimal, val from: Account, val to: Account) :
    Transaction(amount) {
    override fun equals(other: Any?): Boolean =
        other is Transfer &&
            super.equals(other) &&
            other.from == from &&
            other.to == to
}