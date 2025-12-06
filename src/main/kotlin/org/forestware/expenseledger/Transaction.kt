package org.forestware.expenseledger

import java.math.BigDecimal

abstract class Transaction(val amount: BigDecimal)

class Income(amount: BigDecimal, val to: Account) : Transaction(amount)
class Expense(amount: BigDecimal, val from: Account) : Transaction(amount)
class Transfer(amount: BigDecimal, val from: Account, val to: Account) :
    Transaction(amount)