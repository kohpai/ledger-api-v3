package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.transaction.Category
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.graphql.test.tester.entity

fun HttpGraphQlTester.createAccount(account: Account) =
    this
        .documentName("createAccount")
        .variable("name", account.name)
        .variable("amount", account.balance.amount)
        .variable("currency", account.balance.currency)
        .execute()
        .path("createAccount")
        .entity<Account>()
        .get()

fun HttpGraphQlTester.createCategory(name: String) =
    this
        .documentName("createCategory")
        .variable("name", name)
        .execute()
        .path("createCategory")
        .entity<Category>()
        .get()
