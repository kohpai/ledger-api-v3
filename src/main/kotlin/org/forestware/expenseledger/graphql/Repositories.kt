package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.Transaction
import org.forestware.expenseledger.domain.transaction.Transfer
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface CategoryRepository : JpaRepository<Category, Long>

interface ExpenseRepository : JpaRepository<Expense, Long> {
    @Query(
        """
        SELECT * FROM expense
        WHERE (:fromDate IS NULL OR committed_at::date >= CAST(:fromDate AS date))
          AND (:toDate IS NULL OR committed_at::date <= CAST(:toDate AS date))
          AND (:categoryId IS NULL OR category_id = :categoryId)
          AND (:accountId IS NULL OR from_account_id = :accountId)
        """,
        nativeQuery = true,
    )
    fun findByFilter(
        @Param("fromDate") fromDate: String?,
        @Param("toDate") toDate: String?,
        @Param("categoryId") categoryId: Long?,
        @Param("accountId") accountId: Long?,
    ): List<Expense>
}

interface IncomeRepository : JpaRepository<Income, Long> {
    @Query(
        """
        SELECT * FROM income
        WHERE (:fromDate IS NULL OR committed_at::date >= CAST(:fromDate AS date))
          AND (:toDate IS NULL OR committed_at::date <= CAST(:toDate AS date))
          AND (:categoryId IS NULL OR category_id = :categoryId)
          AND (:accountId IS NULL OR to_account_id = :accountId)
        """,
        nativeQuery = true,
    )
    fun findByFilter(
        @Param("fromDate") fromDate: String?,
        @Param("toDate") toDate: String?,
        @Param("categoryId") categoryId: Long?,
        @Param("accountId") accountId: Long?,
    ): List<Income>
}

interface TransferRepository : JpaRepository<Transfer, Long> {
    @Query(
        """
        SELECT * FROM transfer
        WHERE (:fromDate IS NULL OR committed_at::date >= CAST(:fromDate AS date))
          AND (:toDate IS NULL OR committed_at::date <= CAST(:toDate AS date))
          AND (:categoryId IS NULL OR category_id = :categoryId)
          AND (:accountId IS NULL OR from_account_id = :accountId OR to_account_id = :accountId)
        """,
        nativeQuery = true,
    )
    fun findByFilter(
        @Param("fromDate") fromDate: String?,
        @Param("toDate") toDate: String?,
        @Param("categoryId") categoryId: Long?,
        @Param("accountId") accountId: Long?,
    ): List<Transfer>
}

interface TransactionRepository : JpaRepository<Transaction, Long>

interface AccountRepository : JpaRepository<Account, Long>
