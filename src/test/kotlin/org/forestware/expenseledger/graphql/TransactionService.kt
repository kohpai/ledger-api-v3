package org.forestware.expenseledger.graphql

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class TransactionService(
    private val transactionRepository: TransactionRepository,
) {
    @Transactional
    fun deleteAll() {
        transactionRepository.deleteAll()
    }
}
