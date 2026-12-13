package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.AccountRepository
import org.springframework.stereotype.Service

/**
 * Deletes an account, leaving every other account's balance and history
 * intact: each transaction touching it becomes what remains without it
 * (L8). Its balance checks go with it.
 */
@Service
class AccountDeletion(
    private val accounts: AccountRepository,
    private val transactions: TransactionRepository,
) {
    fun delete(account: Account) {
        transactions.findByAccountId(account.id!!).forEach { tx ->
            val remaining = tx.withoutAccount(account)
            if (remaining == null) {
                transactions.delete(tx)
            } else if (remaining !== tx) {
                transactions.replace(tx, remaining)
            }
        }
        accounts.delete(account)
    }
}
