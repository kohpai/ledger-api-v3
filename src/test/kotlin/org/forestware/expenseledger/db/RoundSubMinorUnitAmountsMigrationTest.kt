package org.forestware.expenseledger.db

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals

/** Migrates a fresh database to V7, seeds it, then runs V8. */
class RoundSubMinorUnitAmountsMigrationTest {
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
        flyway("7").migrate()
    }

    @AfterEach
    fun tearDown() {
        container.stop()
    }

    @Test
    fun migrate_balances_roundedHalfEvenToMinorUnit() {
        val user = insertUser("user")
        val cases = mapOf(
            insertAccount(user, "10.125", "USD") to "10.12",
            insertAccount(user, "10.135", "USD") to "10.14",
            insertAccount(user, "-0.125", "EUR") to "-0.12",
            insertAccount(user, "29989.995", "THB") to "29990.00",
            insertAccount(user, "100.5", "JPY") to "100",
            insertAccount(user, "101.5", "JPY") to "102",
            insertAccount(user, "7.5", "USD") to "7.50",
        )

        migrateToV8()

        cases.forEach { (account, expected) ->
            assertAmount(expected, balanceOf(account))
        }
    }

    @Test
    fun migrate_amounts_roundedHalfEvenToMinorUnit() {
        val user = insertUser("user")
        val usd = insertAccount(user, "0", "USD")
        val jpy = insertAccount(user, "0", "JPY")
        val expense = insertExpense(user, usd, "10.125", "USD")
        val transfer = insertTransfer(user, usd, jpy, "10.005", "1500.5")

        migrateToV8()

        assertAmount("10.12", amountOf(expense))
        assertAmount("10.00", amountOf(transfer))
        assertAmount("1500", convertedAmountOf(transfer))
    }

    @Test
    fun migrate_amountRoundingToZero_keepsOneMinorUnit() {
        val user = insertUser("user")
        val thb = insertAccount(user, "0", "THB")
        val expense = insertExpense(user, thb, "0.005", "THB")

        migrateToV8()

        assertAmount("0.01", amountOf(expense))
    }

    private fun assertAmount(expected: String, actual: BigDecimal) =
        assertEquals(0, BigDecimal(expected).compareTo(actual), "$actual")

    private fun flyway(target: String = "latest"): Flyway =
        Flyway.configure()
            .dataSource(dataSource)
            .target(target)
            .load()

    /** Stops at V8: V13 drops the stored balance this test reads. */
    private fun migrateToV8() {
        flyway("8").migrate()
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

    private fun insertExpense(
        user: Long,
        account: Long,
        amount: String,
        currency: String,
    ): Long =
        jdbc.queryForObject(
            "INSERT INTO transaction " +
                "(type, amount, currency, from_account_id, user_id) " +
                "VALUES ('EXPENSE', ?, ?, ?, ?) RETURNING id",
            Long::class.java,
            BigDecimal(amount),
            currency,
            account,
            user,
        )!!

    private fun insertTransfer(
        user: Long,
        usd: Long,
        jpy: Long,
        amount: String,
        convertedAmount: String,
    ): Long =
        jdbc.queryForObject(
            "INSERT INTO transaction " +
                "(type, amount, currency, converted_amount, " +
                "converted_currency, from_account_id, to_account_id, " +
                "user_id) " +
                "VALUES ('TRANSFER', ?, 'USD', ?, 'JPY', ?, ?, ?) " +
                "RETURNING id",
            Long::class.java,
            BigDecimal(amount),
            BigDecimal(convertedAmount),
            usd,
            jpy,
            user,
        )!!

    private fun balanceOf(account: Long): BigDecimal =
        jdbc.queryForObject(
            "SELECT balance FROM account WHERE id = ?",
            BigDecimal::class.java,
            account,
        )!!

    private fun amountOf(tx: Long): BigDecimal =
        jdbc.queryForObject(
            "SELECT amount FROM transaction WHERE id = ?",
            BigDecimal::class.java,
            tx,
        )!!

    private fun convertedAmountOf(tx: Long): BigDecimal =
        jdbc.queryForObject(
            "SELECT converted_amount FROM transaction WHERE id = ?",
            BigDecimal::class.java,
            tx,
        )!!
}
