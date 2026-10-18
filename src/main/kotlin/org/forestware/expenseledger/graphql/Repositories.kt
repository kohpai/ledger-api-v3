package org.forestware.expenseledger.graphql

import jakarta.persistence.LockModeType
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.Transaction
import org.forestware.expenseledger.domain.transaction.Transfer
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.querydsl.QuerydslPredicateExecutor
import org.springframework.data.repository.NoRepositoryBean
import java.util.Optional

interface CategoryRepository : JpaRepository<Category, Long> {
    fun findCategoryByName(name: String): Optional<Category>
}

/** Transactions of type [T]; rows of other types are not found. */
@NoRepositoryBean
interface TransactionTypeRepository<T : Transaction> : JpaRepository<T, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findLockedById(id: Long): Optional<T>
}

interface TransactionRepository :
    TransactionTypeRepository<Transaction>,
    QuerydslPredicateExecutor<Transaction>

interface ExpenseRepository : TransactionTypeRepository<Expense>

interface IncomeRepository : TransactionTypeRepository<Income>

interface TransferRepository : TransactionTypeRepository<Transfer>

interface AccountRepository : JpaRepository<Account, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findLockedById(id: Long): Optional<Account>

    /**
     * Locks the transaction row, then its accounts and the given ones in ID
     * order. The row goes first so the accounts read are the ones it holds
     * once locked, even if a concurrent patch just moved it.
     */
    @Query(
        nativeQuery = true,
        value = """
            WITH t AS (
              SELECT from_account_id, to_account_id FROM transaction
              WHERE id = :transactionId
              FOR UPDATE
            )
            SELECT a.* FROM account a
            JOIN t ON a.id IN (
              t.from_account_id, t.to_account_id, :fromAccountId, :toAccountId
            )
            ORDER BY a.id
            FOR UPDATE OF a
        """,
    )
    fun lockByTransactionId(
        transactionId: Long,
        fromAccountId: Long?,
        toAccountId: Long?,
    ): List<Account>
}
