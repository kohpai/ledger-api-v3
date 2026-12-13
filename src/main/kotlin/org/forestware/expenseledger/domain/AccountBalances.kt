package org.forestware.expenseledger.domain

/**
 * The derived balances of accounts: each one's latest [BalanceCheck] plus
 * the flow of its transactions after it.
 */
fun interface AccountBalances {
    /** The balances of [accounts], in their order. */
    fun of(accounts: List<Account>): List<Money>
}
