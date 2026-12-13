package org.forestware.expenseledger.db

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.math.BigDecimal
import java.sql.Timestamp
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Migrates a fresh database to V11, seeds it, then runs V12. */
class OpenBalanceChecksMigrationTest {
    private val container =
        PostgreSQLContainer(DockerImageName.parse("postgres:18.4-alpine"))
    private lateinit var dataSource: DriverManagerDataSource
    private lateinit var jdbc: JdbcTemplate

    @BeforeEach
    fun setUp() {
        container.start()
        dataSource = DriverManagerDataSource(
            container.jdbcUrl,
            container.username,
            container.password,
        )
        jdbc = JdbcTemplate(dataSource)
        flyway("11").migrate()
    }

    @AfterEach
    fun tearDown() {
        container.stop()
    }

    @Test
    fun migrate_accountsWithTransactions_balancesUnchanged() {
        val user = insertUser("user")
        val usd = insertAccount(user, "870.50", "USD")
        val other = insertAccount(user, "-20", "USD")
        val jpy = insertAccount(user, "1500", "JPY")
        insertTransaction(user, "EXPENSE", "100", "USD", from = usd)
        insertTransaction(user, "INCOME", "50.50", "USD", to = usd)
        insertTransaction(user, "TRANSFER", "30", "USD", usd, other)
        insertTransaction(
            user,
            "TRANSFER",
            "50",
            "USD",
            usd,
            jpy,
            converted = "7500",
        )
        insertTransaction(user, "EXPENSE", "50", "USD", from = other)

        migrateToLatest()

        assertBalance("870.50", usd)
        assertBalance("-20", other)
        assertBalance("1500", jpy)
        assertOpeningBalance("1000", usd)
        assertOpeningBalance("0", other)
        assertOpeningBalance("-6000", jpy)
    }

    @Test
    fun migrate_account_openingCheckBeforeFirstTransaction() {
        val user = insertUser("user")
        val account = insertAccount(user, "900", "USD")
        val first = Instant.parse("2026-01-02T03:04:05.123456Z")
        insertTransaction(
            user,
            "EXPENSE",
            "100",
            "USD",
            from = account,
            occurredAt = first,
        )
        insertTransaction(
            user,
            "EXPENSE",
            "1",
            "USD",
            from = account,
            occurredAt = first.plusSeconds(60),
        )

        migrateToLatest()

        assertTrue(checkAt(account) < first)
        assertBalance("900", account)
    }

    @Test
    fun migrate_accountWithoutTransactions_openingCheckOfItsBalance() {
        val user = insertUser("user")
        val account = insertAccount(user, "42", "THB")
        val before = Instant.now().minusSeconds(60)

        migrateToLatest()

        assertOpeningBalance("42", account)
        assertTrue(checkAt(account) > before)
        assertEquals("THB", checkCurrency(account))
    }

    private fun assertAmount(expected: String, actual: BigDecimal) =
        assertEquals(0, BigDecimal(expected).compareTo(actual), "$actual")

    private fun assertOpeningBalance(expected: String, account: Long) =
        assertAmount(
            expected,
            jdbc.queryForObject(
                "SELECT balance FROM balance_check WHERE account_id = ?",
                BigDecimal::class.java,
                account,
            )!!,
        )

    /** The derived balance: opening check plus the flow after it. */
    private fun assertBalance(expected: String, account: Long) =
        assertAmount(
            expected,
            jdbc.queryForObject(
                """
                SELECT c.balance
                  + coalesce((SELECT sum(coalesce(converted_amount, amount))
                              FROM transaction
                              WHERE to_account_id = c.account_id
                                AND occurred_at > c.at), 0)
                  - coalesce((SELECT sum(amount) FROM transaction
                              WHERE from_account_id = c.account_id
                                AND occurred_at > c.at), 0)
                FROM balance_check c WHERE c.account_id = ?
                """,
                BigDecimal::class.java,
                account,
            )!!,
        )

    private fun checkAt(account: Long): Instant =
        jdbc.queryForObject(
            "SELECT at FROM balance_check WHERE account_id = ?",
            Timestamp::class.java,
            account,
        )!!.toInstant()

    private fun checkCurrency(account: Long): String =
        jdbc.queryForObject(
            "SELECT currency FROM balance_check WHERE account_id = ?",
            String::class.java,
            account,
        )!!

    private fun flyway(target: String = "latest"): Flyway =
        Flyway.configure()
            .dataSource(dataSource)
            .target(target)
            .load()

    private fun migrateToLatest() {
        flyway().migrate()
    }

    private fun insertUser(providerUserId: String): Long =
        jdbc.queryForObject(
            "INSERT INTO app_user (provider_user_id) VALUES (?) RETURNING id",
            Long::class.java,
            providerUserId,
        )!!

    private fun insertAccount(
        user: Long,
        balance: String,
        currency: String,
    ): Long =
        jdbc.queryForObject(
            "INSERT INTO account (name, balance, currency, user_id) " +
                "VALUES (gen_random_uuid()::TEXT, ?, ?, ?) RETURNING id",
            Long::class.java,
            BigDecimal(balance),
            currency,
            user,
        )!!

    private fun insertTransaction(
        user: Long,
        type: String,
        amount: String,
        currency: String,
        from: Long? = null,
        to: Long? = null,
        converted: String? = null,
        occurredAt: Instant = Instant.now(),
    ) {
        jdbc.update(
            "INSERT INTO transaction " +
                "(type, amount, currency, converted_amount, " +
                "converted_currency, from_account_id, to_account_id, " +
                "user_id, occurred_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
            type,
            BigDecimal(amount),
            currency,
            converted?.let(::BigDecimal),
            converted?.let { "JPY" },
            from,
            to,
            user,
            Timestamp.from(occurredAt),
        )
    }
}
