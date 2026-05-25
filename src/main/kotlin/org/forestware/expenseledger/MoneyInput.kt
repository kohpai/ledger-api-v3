package org.forestware.expenseledger

import org.forestware.expenseledger.domain.Currency

data class MoneyInput(
    val amount: Double,
    val currency: Currency,
)
