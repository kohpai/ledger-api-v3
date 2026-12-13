package org.forestware.expenseledger.config

import com.zaxxer.hikari.HikariDataSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

// OpenBao revokes a token's DB leases along with the token. These tests
// make both run out in seconds and check that the pool moves to fresh
// credentials, holding a single lease, each time.
abstract class VaultDatabaseCredentialsTest(
    private val dataSource: HikariDataSource,
    private val role: OpenBaoRole,
) {
    @MockitoBean
    private lateinit var jwtDecoder: JwtDecoder

    private val jdbc = JdbcTemplate(dataSource)

    protected fun `moves the pool to new credentials`() {
        val first = dataSource.credentials
        assertEquals(first.username, sessionUser())

        eventually { dataSource.credentials.username != first.username }
        val second = dataSource.credentials

        assertEquals(second.username, sessionUser())
        assertTrue(OpenBaoFixture.canLogIn(second.username, second.password))
        eventually { !OpenBaoFixture.canLogIn(first.username, first.password) }
        assertNotEquals(first.username, second.username)
        // At most the current lease and the one it replaced, which ends on
        // its own; requests for new credentials don't pile up.
        assertTrue(role.leaseCount() <= 2)
    }

    private fun sessionUser(): String? =
        jdbc.queryForObject("SELECT session_user", String::class.java)

    private fun eventually(condition: () -> Boolean) {
        val deadline = Instant.now().plusSeconds(60)
        while (!condition()) {
            assertFalse(Instant.now().isAfter(deadline), "timed out")
            Thread.sleep(500)
        }
    }
}

object ShortTokenRole : OpenBaoRole(
    "short-token",
    tokenMaxTtl = Duration.ofSeconds(20),
    credsMaxTtl = Duration.ofHours(1),
)

object ShortLeaseRole : OpenBaoRole(
    "short-lease",
    tokenMaxTtl = Duration.ofHours(1),
    credsMaxTtl = Duration.ofSeconds(20),
)

@SpringBootTest
@ContextConfiguration(initializers = [ShortTokenRole::class])
class TokenExpiryCredentialsTest(@Autowired dataSource: HikariDataSource) :
    VaultDatabaseCredentialsTest(dataSource, ShortTokenRole) {
    @Test
    fun `fetches new credentials when the login token expires`() =
        `moves the pool to new credentials`()
}

@SpringBootTest
@ContextConfiguration(initializers = [ShortLeaseRole::class])
class LeaseExpiryCredentialsTest(@Autowired dataSource: HikariDataSource) :
    VaultDatabaseCredentialsTest(dataSource, ShortLeaseRole) {
    @Test
    fun `fetches new credentials when the lease reaches its max TTL`() =
        `moves the pool to new credentials`()
}
