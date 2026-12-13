package org.forestware.expenseledger.domain

import java.time.Instant

/**
 * A [BalanceCheck] beside the balance its account's history [expected]:
 * the previous check plus the flow after it, up to and including [at].
 * Computed on read, so a backdated transaction changes it. Null for the
 * opening check.
 */
data class ReconciledBalanceCheck(
    val id: Long,
    val at: Instant,
    val balance: Money,
    val expected: Money?,
) {
    /** What the count corrected; zero when nothing was missing. */
    val adjustment: Money?
        get() = expected?.let { balance - it }
}
