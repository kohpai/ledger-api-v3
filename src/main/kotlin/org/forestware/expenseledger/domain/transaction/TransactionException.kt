package org.forestware.expenseledger.domain.transaction

open class TransactionException(
    message: String,
) : RuntimeException(message)

class TransferException(
    message: String,
) : TransactionException(message)
