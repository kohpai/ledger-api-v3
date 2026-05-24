package org.forestware.expenseledger

class Account(
    val name: String,
    private var _balance: Money,
) {
    val balance: Money
        get() = _balance

    fun deposit(amount: Money) {
        if (amount.currency != _balance.currency) {
            throw CurrencyMismatchException(
                expected = _balance.currency,
                actual = amount.currency,
            )
        }
        _balance += amount
    }

    fun withdraw(amount: Money) {
        if (amount.currency != _balance.currency) {
            throw CurrencyMismatchException(
                expected = _balance.currency,
                actual = amount.currency,
            )
        }
        _balance -= amount
    }

    override fun toString(): String = "Account(name='$name', balance=$_balance)"
}
