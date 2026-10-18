package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.AccountNotFoundException
import org.forestware.expenseledger.domain.AccountRepository
import org.springframework.stereotype.Service

/**
 * Deletes an account, leaving every other account's balance and history
 * intact: each transaction touching it becomes what remains without it
 * (L8).
 */
@Service
class AccountDeletion(
    private val accounts: AccountRepository,
    private val transactions: TransactionRepository,
) {
    fun delete(accountId: Long) {
        // Rows before the account, as patches lock them (W1). Rows created
        // while waiting for the account lock are caught by the second pass.
        transactions.lockByAccountId(accountId)
        val account = accounts.findLockedById(accountId).orElseThrow {
            AccountNotFoundException(accountId)
        }

        transactions.lockByAccountId(accountId).forEach { tx ->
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
