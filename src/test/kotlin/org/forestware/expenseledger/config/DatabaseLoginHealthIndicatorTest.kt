package org.forestware.expenseledger.config

import org.springframework.boot.health.contributor.Status
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseLoginHealthIndicatorTest {
    @Test
    fun `is up before the first check`() {
        val indicator = DatabaseLoginHealthIndicator { }

        assertEquals(Status.UP, indicator.health().status)
    }

    @Test
    fun `is up when the login succeeds`() {
        val indicator = DatabaseLoginHealthIndicator { }

        indicator.check()

        assertEquals(Status.UP, indicator.health().status)
    }

    @Test
    fun `is down when the database rejects the credentials`() {
        val indicator =
            DatabaseLoginHealthIndicator {
                throw SQLException("password authentication failed", "28P01")
            }

        indicator.check()

        assertEquals(Status.DOWN, indicator.health().status)
    }

    @Test
    fun `stays up when the database is unreachable`() {
        val indicator =
            DatabaseLoginHealthIndicator {
                throw SQLException("Connection refused", "08001")
            }

        indicator.check()

        assertEquals(Status.UP, indicator.health().status)
    }

    @Test
    fun `recovers once a login succeeds again`() {
        var rejected = true
        val indicator =
            DatabaseLoginHealthIndicator {
                if (rejected) throw SQLException("rejected", "28P01")
            }
        indicator.check()

        rejected = false
        indicator.check()

        assertEquals(Status.UP, indicator.health().status)
    }
}
