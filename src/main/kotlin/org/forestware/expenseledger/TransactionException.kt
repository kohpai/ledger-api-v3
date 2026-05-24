package org.forestware.expenseledger

open class TransactionException(
    message: String,
) : RuntimeException(message)

class TransferException(
    message: String,
) : TransactionException(message)
