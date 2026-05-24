package org.forestware.expenseledger.transaction

import org.forestware.expenseledger.Money

interface Transaction {
    val amount: Money
    val isCommitted: Boolean

    fun commit()

    fun rollBack()
}
