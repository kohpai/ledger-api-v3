package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Currency

data class MoneyInput(
    val amount: Double,
    val currency: Currency,
)
