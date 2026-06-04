package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.Transaction
import org.forestware.expenseledger.domain.transaction.Transfer
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.querydsl.QuerydslPredicateExecutor
import org.springframework.graphql.data.GraphQlRepository

@GraphQlRepository
interface CategoryRepository :
    JpaRepository<Category, Long>,
    QuerydslPredicateExecutor<Category>

@GraphQlRepository
interface ExpenseRepository :
    JpaRepository<Expense, Long>,
    QuerydslPredicateExecutor<Expense>

@GraphQlRepository
interface IncomeRepository :
    JpaRepository<Income, Long>,
    QuerydslPredicateExecutor<Income>

@GraphQlRepository
interface TransferRepository :
    JpaRepository<Transfer, Long>,
    QuerydslPredicateExecutor<Transfer>

@GraphQlRepository
interface TransactionRepository :
    JpaRepository<Transaction, Long>,
    QuerydslPredicateExecutor<Transaction>

@GraphQlRepository
interface AccountRepository :
    JpaRepository<Account, Long>,
    QuerydslPredicateExecutor<Account>
