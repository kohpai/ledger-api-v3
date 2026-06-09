package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.Transaction
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.querydsl.QuerydslPredicateExecutor
import org.springframework.graphql.data.GraphQlRepository

@GraphQlRepository
interface CategoryRepository :
    JpaRepository<Category, Long>,
    QuerydslPredicateExecutor<Category>

@GraphQlRepository
interface TransactionRepository :
    JpaRepository<Transaction, Long>,
    QuerydslPredicateExecutor<Transaction>

@GraphQlRepository
interface AccountRepository :
    JpaRepository<Account, Long>,
    QuerydslPredicateExecutor<Account>

@GraphQlRepository
interface AppUserRepository :
    JpaRepository<AppUser, Long>,
    QuerydslPredicateExecutor<AppUser> {
    fun findAppUserByProviderUserId(providerUserId: String): AppUser?
}
