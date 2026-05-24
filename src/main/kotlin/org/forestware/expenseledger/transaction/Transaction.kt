package org.forestware.expenseledger.transaction

import org.forestware.expenseledger.Money

interface Transaction {
    val id: Long?
    val amount: Money
    val category: Category?
    val isCommitted: Boolean

    fun commit()

    fun rollBack()
}
