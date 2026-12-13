package org.forestware.expenseledger.domain

import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.math.BigDecimal
import java.time.Instant

interface BalanceCheckRepository :
    JpaRepository<BalanceCheck, Long>,
    AccountBalances {

    override fun of(accounts: List<Account>): List<Money> {
        val byId = findBalances(accounts.map { it.id!! })
            .associate { it.accountId to it.toMoney() }
        return accounts.map { byId.getValue(it.id!!) }
    }

    /**
     * The balances of [accountIds]: each account's latest check plus the
     * flow of its transactions after it. A transaction at a check's time is
     * already in the check. Every account has a check from its opening.
     *
     * Keep the time bound a bare `occurred_at > c.at`: under row-level
     * security, wrapping it (`coalesce`, `OR`) stops it being an index
     * condition and the sums scan all of an account's transactions.
     */
    @Query(
        nativeQuery = true,
        value = """
            SELECT a.id AS accountId,
                   a.currency AS currency,
                   c.balance
                     + coalesce((
                         SELECT sum(coalesce(t.converted_amount, t.amount))
                         FROM transaction t
                         WHERE t.to_account_id = a.id
                           AND t.occurred_at > c.at
                       ), 0)
                     - coalesce((
                         SELECT sum(t.amount)
                         FROM transaction t
                         WHERE t.from_account_id = a.id
                           AND t.occurred_at > c.at
                       ), 0) AS amount
            FROM account a
            JOIN LATERAL (
              SELECT bc.balance, bc.at FROM balance_check bc
              WHERE bc.account_id = a.id
              ORDER BY bc.at DESC, bc.id DESC
              LIMIT 1
            ) c ON TRUE
            WHERE a.id IN (:accountIds)
        """,
    )
    fun findBalances(accountIds: Collection<Long>): List<AccountBalance>

    /**
     * The checks of account [accountId], newest first, each with the
     * balance expected from the check before it and the flow in between.
     */
    @Query(
        nativeQuery = true,
        value = """
            SELECT c.id AS id,
                   c.at AS at,
                   c.balance AS balance,
                   c.currency AS currency,
                   c.prev_balance
                     + coalesce((
                         SELECT sum(coalesce(t.converted_amount, t.amount))
                         FROM transaction t
                         WHERE t.to_account_id = :accountId
                           AND t.occurred_at > c.prev_at
                           AND t.occurred_at <= c.at
                       ), 0)
                     - coalesce((
                         SELECT sum(t.amount)
                         FROM transaction t
                         WHERE t.from_account_id = :accountId
                           AND t.occurred_at > c.prev_at
                           AND t.occurred_at <= c.at
                       ), 0) AS expected
            FROM (
              SELECT bc.*,
                     lag(bc.at) OVER w AS prev_at,
                     lag(bc.balance) OVER w AS prev_balance
              FROM balance_check bc
              WHERE bc.account_id = :accountId
              WINDOW w AS (ORDER BY bc.at, bc.id)
            ) c
            ORDER BY c.at DESC, c.id DESC
        """,
    )
    fun findReconciled(
        accountId: Long,
        pageable: Pageable,
    ): Slice<ReconciledBalanceCheckRow>
}

interface ReconciledBalanceCheckRow {
    val id: Long
    val at: Instant
    val balance: BigDecimal
    val currency: String
    val expected: BigDecimal?
}

fun ReconciledBalanceCheckRow.toDomain(): ReconciledBalanceCheck {
    val currency = Currency.valueOf(currency)
    return ReconciledBalanceCheck(
        id,
        at,
        Money(balance, currency),
        expected?.let { Money(it, currency) },
    )
}

/** An account's derived balance. */
interface AccountBalance {
    val accountId: Long
    val currency: String
    val amount: BigDecimal
}

fun AccountBalance.toMoney(): Money =
    Money(amount, Currency.valueOf(currency))
