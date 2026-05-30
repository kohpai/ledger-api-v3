package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.transaction.Transaction
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional

data class TransactionFilter(
    val fromDate: String? = null,
    val toDate: String? = null,
    val categoryId: Long? = null,
    val accountId: Long? = null,
)

@Controller
class TransactionController(
    private val transactionRepository: TransactionRepository,
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository,
    private val transferRepository: TransferRepository,
) {
    @MutationMapping
    @Transactional
    fun rollBack(@Argument transactionId: Long): Transaction {
        val tx = transactionRepository.findById(transactionId)
            .orElseThrow { NoSuchElementException("Transaction $transactionId not found") }
        tx.rollBack()
        return transactionRepository.save(tx)
    }

    @QueryMapping
    @Transactional(readOnly = true)
    fun transaction(@Argument id: Long): Transaction? =
        transactionRepository.findById(id).orElse(null)

    @QueryMapping
    @Transactional(readOnly = true)
    fun transactions(@Argument filter: TransactionFilter?): List<Transaction> {
        val fromDate = filter?.fromDate
        val toDate = filter?.toDate
        val categoryId = filter?.categoryId
        val accountId = filter?.accountId

        return (
            expenseRepository.findByFilter(fromDate, toDate, categoryId, accountId) +
                incomeRepository.findByFilter(fromDate, toDate, categoryId, accountId) +
                transferRepository.findByFilter(fromDate, toDate, categoryId, accountId)
        ).sortedWith(compareBy(nullsLast()) { it.committedAt })
    }
}
