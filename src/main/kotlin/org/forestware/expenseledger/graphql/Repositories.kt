package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.Transaction
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.querydsl.QuerydslPredicateExecutor
import java.util.Optional

interface CategoryRepository : JpaRepository<Category, Long> {
    fun findCategoryByName(name: String): Optional<Category>
}

interface TransactionRepository :
    JpaRepository<Transaction, Long>,
    QuerydslPredicateExecutor<Transaction>

interface AccountRepository : JpaRepository<Account, Long>
