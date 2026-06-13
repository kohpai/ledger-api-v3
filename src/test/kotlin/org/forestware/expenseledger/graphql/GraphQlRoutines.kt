package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.Transfer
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

fun HttpGraphQlTester.withdraw(
    fromAccountId: Long,
    amount: Double,
    currency: String,
): Expense =
    this.documentName("withdraw")
        .variable("fromAccountId", fromAccountId)
        .variable("amount", amount)
        .variable("currency", currency)
        .execute()
        .path("withdraw")
        .entity<Expense>()
        .get()

fun HttpGraphQlTester.deposit(
    toAccountId: Long,
    amount: Double,
    currency: String,
): Income =
    this.documentName("deposit")
        .variable("toAccountId", toAccountId)
        .variable("amount", amount)
        .variable("currency", currency)
        .execute()
        .path("deposit")
        .entity<Income>()
        .get()

fun HttpGraphQlTester.transfer(
    fromAccountId: Long,
    toAccountID: Long,
    amount: Double,
    currency: String,
    convertedAmount: Double? = null,
    convertedCurrency: String? = null,
): Transfer =
    this.documentName("transfer")
        .variable("fromAccountId", fromAccountId)
        .variable("toAccountID", toAccountID)
        .variable("amount", amount)
        .variable("currency", currency)
        .let {
            if (convertedAmount != null && convertedCurrency != null) {
                it.variable(
                    "convertedAmount",
                    mapOf(
                        "amount" to convertedAmount,
                        "currency" to convertedCurrency,
                    ),
                )
            } else {
                it
            }
        }
        .execute()
        .path("transfer")
        .entity<Transfer>()
        .get()
