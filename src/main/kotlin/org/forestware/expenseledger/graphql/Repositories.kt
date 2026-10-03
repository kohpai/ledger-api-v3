package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.Transaction
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.querydsl.QuerydslPredicateExecutor
import java.util.Optional

interface CategoryRepository : JpaRepository<Category, Long> {
    fun findCategoryByName(name: String): Optional<Category>
}

interface TransactionRepository :
    JpaRepository<Transaction, Long>,
    QuerydslPredicateExecutor<Transaction> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findLockedById(id: Long): Optional<Transaction>
}

interface AccountRepository : JpaRepository<Account, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findLockedById(id: Long): Optional<Account>
}
