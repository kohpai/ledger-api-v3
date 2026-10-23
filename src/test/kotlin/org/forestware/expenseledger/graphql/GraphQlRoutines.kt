package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.CategoryType
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.Transfer
import org.springframework.graphql.test.tester.GraphQlTester
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.graphql.test.tester.entity

fun HttpGraphQlTester.initializeUser(currency: Currency? = null) =
    this
        .documentName("initializeUser")
        .apply { currency?.let { variable("currency", it) } }
        .execute()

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

fun HttpGraphQlTester.getAccount(id: Long): Account =
    this.documentName("getAccount")
        .variable("id", id)
        .execute()
        .path("account")
        .entity<Account>()
        .get()

fun HttpGraphQlTester.createCategory(
    name: String,
    type: CategoryType? = null,
) =
    this
        .documentName("createCategory")
        .variable("name", name)
        .variable("type", type)
        .execute()
        .path("createCategory")
        .entity<Category>()
        .get()

fun HttpGraphQlTester.withdraw(
    fromAccountId: Long,
    amount: Double,
    currency: String,
    categoryId: Long? = null,
    description: String? = null,
    occurredAt: String? = null,
): Expense =
    this.documentName("withdraw")
        .variable("fromAccountId", fromAccountId)
        .variable("amount", amount)
        .variable("currency", currency)
        .variable("categoryId", categoryId)
        .variable("description", description)
        .variable("occurredAt", occurredAt)
        .execute()
        .path("withdraw")
        .entity<Expense>()
        .get()

fun HttpGraphQlTester.deposit(
    toAccountId: Long,
    amount: Double,
    currency: String,
    categoryId: Long? = null,
    description: String? = null,
    occurredAt: String? = null,
): Income =
    this.documentName("deposit")
        .variable("toAccountId", toAccountId)
        .variable("amount", amount)
        .variable("currency", currency)
        .variable("categoryId", categoryId)
        .variable("description", description)
        .variable("occurredAt", occurredAt)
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
    categoryId: Long? = null,
    description: String? = null,
    occurredAt: String? = null,
): Transfer =
    this.documentName("transfer")
        .variable("fromAccountId", fromAccountId)
        .variable("toAccountID", toAccountID)
        .variable("amount", amount)
        .variable("currency", currency)
        .variable("categoryId", categoryId)
        .variable("description", description)
        .variable("occurredAt", occurredAt)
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

/**
 * Runs the [mutation] document, sending only the [variables] given, so an
 * absent key reaches the server as an omitted argument and a `null` value
 * as an explicit null.
 */
fun HttpGraphQlTester.patch(
    mutation: String,
    id: Long,
    vararg variables: Pair<String, Any?>,
): GraphQlTester.Response =
    variables
        .fold(this.documentName(mutation).variable("id", id)) {
                request,
                (name, value),
            ->
            request.variable(name, value)
        }
        .execute()

fun money(amount: Number, currency: String) =
    mapOf("amount" to amount, "currency" to currency)

fun HttpGraphQlTester.setupTransactions(
    fromAccountId: Long,
    toAccountId: Long,
) {
    repeat(3) {
        this.withdraw(fromAccountId, 10.0, "USD")
    }
    repeat(3) {
        this.deposit(toAccountId, 20.0, "USD")
    }
    repeat(4) {
        this.transfer(fromAccountId, toAccountId, 5.0, "USD")
    }
}
