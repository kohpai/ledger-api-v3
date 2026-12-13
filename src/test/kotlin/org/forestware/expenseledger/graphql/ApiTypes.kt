package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.domain.transaction.Category

// The API's types as a client reads them. In this package they shadow the
// domain classes of the same name, which no longer match the API's shape
// (an account's balance is derived, not a field of the entity).

data class Account(val name: String, val balance: Money, val id: Long? = null)

sealed interface Transaction {
    val id: Long?
    val amount: Money
    val category: Category
    val description: String?
    val occurredAt: String?
}

data class Expense(
    override val id: Long? = null,
    override val amount: Money,
    val from: Account,
    override val category: Category,
    override val description: String? = null,
    override val occurredAt: String? = null,
) : Transaction

data class Income(
    override val id: Long? = null,
    override val amount: Money,
    val to: Account,
    override val category: Category,
    override val description: String? = null,
    override val occurredAt: String? = null,
) : Transaction

data class Transfer(
    override val id: Long? = null,
    override val amount: Money,
    val from: Account,
    val to: Account,
    val convertedAmount: Money? = null,
    override val category: Category,
    override val description: String? = null,
    override val occurredAt: String? = null,
) : Transaction
