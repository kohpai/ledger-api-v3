package org.forestware.expenseledger.graphql

import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.Transaction
import org.forestware.expenseledger.domain.transaction.Transfer
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.querydsl.QuerydslPredicateExecutor
import org.springframework.data.repository.NoRepositoryBean
import java.util.Optional

interface CategoryRepository : JpaRepository<Category, Long> {
    fun findCategoryByName(name: String): Optional<Category>
}

/** Transactions of type [T]; rows of other types are not found. */
@NoRepositoryBean
interface TransactionTypeRepository<T : Transaction> : JpaRepository<T, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findLockedById(id: Long): Optional<T>
}

interface TransactionRepository :
    TransactionTypeRepository<Transaction>,
    QuerydslPredicateExecutor<Transaction>,
    AccountDetacher {
    /** Moves every transaction in category [from] to [to]. */
    @Modifying
    @Query("UPDATE Transaction t SET t.category = :to WHERE t.category = :from")
    fun recategorize(from: Category, to: Category)
}

interface AccountDetacher {
    /**
     * Locks account [accountId] and rewrites each of its transactions as
     * what remains without it, so the account can be deleted.
     */
    fun detachAccount(accountId: Long): Account
}

class AccountDetacherImpl(private val entityManager: EntityManager) :
    AccountDetacher {
    override fun detachAccount(accountId: Long): Account {
        // Rows before the account, as patches lock them (W1). Rows created
        // while waiting for the account lock are caught by the second pass.
        lockTransactions(accountId)
        val account = entityManager.find(
            Account::class.java,
            accountId,
            LockModeType.PESSIMISTIC_WRITE,
        ) ?: throw ResourceNotFoundException("Account $accountId not found")

        lockTransactions(accountId).forEach { tx ->
            val remaining = tx.withoutAccount(account)
            if (remaining == null) {
                entityManager.remove(tx)
            } else if (remaining !== tx) {
                replace(tx, remaining)
            }
        }
        return account
    }

    /** Locks the transactions that touch account [accountId], in ID order. */
    @Suppress("UNCHECKED_CAST")
    private fun lockTransactions(accountId: Long): List<Transaction> =
        entityManager
            .createNativeQuery(
                """
                SELECT * FROM transaction
                WHERE from_account_id = :accountId
                   OR to_account_id = :accountId
                ORDER BY id
                FOR UPDATE
                """,
                Transaction::class.java,
            )
            .setParameter("accountId", accountId)
            .resultList as List<Transaction>

    /**
     * Rewrites [old]'s row as [replacement], keeping its ID.
     *
     * Hibernate can't change an entity's class, and the ID column is
     * `GENERATED ALWAYS`, so [replacement] is inserted as a row of its own
     * and copied onto [old]'s row, which is then reloaded on the next find.
     */
    private fun replace(old: Transaction, replacement: Transaction) {
        entityManager.persist(replacement)
        entityManager.flush()
        entityManager
            .createNativeQuery(
                """
                UPDATE transaction t SET
                  type = r.type,
                  amount = r.amount,
                  currency = r.currency,
                  converted_amount = r.converted_amount,
                  converted_currency = r.converted_currency,
                  from_account_id = r.from_account_id,
                  to_account_id = r.to_account_id,
                  category_id = r.category_id,
                  description = r.description,
                  occurred_at = r.occurred_at
                FROM transaction r
                WHERE t.id = :id AND r.id = :replacementId
                """,
            )
            .setParameter("id", old.id)
            .setParameter("replacementId", replacement.id)
            .executeUpdate()
        entityManager
            .createNativeQuery("DELETE FROM transaction WHERE id = :id")
            .setParameter("id", replacement.id)
            .executeUpdate()
        entityManager.detach(old)
        entityManager.detach(replacement)
    }
}

interface ExpenseRepository : TransactionTypeRepository<Expense>

interface IncomeRepository : TransactionTypeRepository<Income>

interface TransferRepository : TransactionTypeRepository<Transfer>

interface AccountRepository : JpaRepository<Account, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findLockedById(id: Long): Optional<Account>

    /**
     * Locks the transaction row, then its accounts and the given ones in ID
     * order. The row goes first so the accounts read are the ones it holds
     * once locked, even if a concurrent patch just moved it.
     */
    @Query(
        nativeQuery = true,
        value = """
            WITH t AS (
              SELECT from_account_id, to_account_id FROM transaction
              WHERE id = :transactionId
              FOR UPDATE
            )
            SELECT a.* FROM account a
            JOIN t ON a.id IN (
              t.from_account_id, t.to_account_id, :fromAccountId, :toAccountId
            )
            ORDER BY a.id
            FOR UPDATE OF a
        """,
    )
    fun lockByTransactionId(
        transactionId: Long,
        fromAccountId: Long?,
        toAccountId: Long?,
    ): List<Account>
}
