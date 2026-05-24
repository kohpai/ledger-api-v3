package org.forestware.expenseledger.transaction

open class TransactionException(
    message: String,
) : RuntimeException(message)

class TransferException(
    message: String,
) : TransactionException(message)
