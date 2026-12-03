package org.forestware.expenseledger.domain

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.math.BigDecimal

interface BalanceCheckRepository : JpaRepository<BalanceCheck, Long> {
    /**
     * The balances of [accountIds]: each account's latest check plus the
     * flow of its transactions after it. A transaction at a check's time is
     * already in the check.
     */
    @Query(
        nativeQuery = true,
        value = """
            SELECT a.id AS accountId,
                   a.currency AS currency,
                   coalesce(c.balance, 0)
                     + coalesce((
                         SELECT sum(coalesce(t.converted_amount, t.amount))
                         FROM transaction t
                         WHERE t.to_account_id = a.id
                           AND (c.at IS NULL OR t.occurred_at > c.at)
                       ), 0)
                     - coalesce((
                         SELECT sum(t.amount)
                         FROM transaction t
                         WHERE t.from_account_id = a.id
                           AND (c.at IS NULL OR t.occurred_at > c.at)
                       ), 0) AS amount
            FROM account a
            LEFT JOIN LATERAL (
              SELECT bc.balance, bc.at FROM balance_check bc
              WHERE bc.account_id = a.id
              ORDER BY bc.at DESC, bc.id DESC
              LIMIT 1
            ) c ON TRUE
            WHERE a.id IN (:accountIds)
        """,
    )
    fun findBalances(accountIds: Collection<Long>): List<AccountBalance>
}

/** An account's derived balance. */
interface AccountBalance {
    val accountId: Long
    val currency: String
    val amount: BigDecimal
}

fun AccountBalance.toMoney(): Money =
    Money(amount, Currency.valueOf(currency))
