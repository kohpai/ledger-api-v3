package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.Money
import java.time.Instant

interface Transaction {
    val id: Long?
    val amount: Money
    val category: Category?
    val isCommitted: Boolean
    val committedAt: Instant?

    fun commit()

    fun rollBack()
}
