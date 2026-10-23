package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import java.math.BigDecimal

data class MoneyInput(val amount: Double, val currency: Currency) {
    fun toMoney() =
        Money(BigDecimal.valueOf(amount), currency)
}
