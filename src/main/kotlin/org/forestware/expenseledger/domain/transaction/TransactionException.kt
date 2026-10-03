package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.Money

open class TransactionException(message: String) : RuntimeException(message)

class TransferException(message: String) : TransactionException(message)

class NonPositiveAmountException(amount: Money) :
    TransactionException("Transaction amount must be positive, got: $amount")

class UnknownTransactionTypeException(transaction: Transaction) :
    TransactionException(
        "Unknown transaction type ${transaction::class.simpleName}",
    )
