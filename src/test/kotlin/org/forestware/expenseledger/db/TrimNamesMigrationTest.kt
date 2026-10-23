package org.forestware.expenseledger.db

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import kotlin.test.Test
import kotlin.test.assertEquals

/** Migrates a fresh database to V9, seeds it, then runs V10. */
class TrimNamesMigrationTest {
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
        flyway("9").migrate()
    }

    @AfterEach
    fun tearDown() {
        container.stop()
    }

    @Test
    fun migrate_paddedNames_trimmed() {
        val user = insertUser("user")
        val account = insertAccount(user, " \tWallet  ")
        insertCategory(user, "  Food\n")

        migrateToLatest()

        assertEquals("Wallet", accountName(account))
        assertEquals(listOf("Food"), categoriesOf(user))
    }

    @Test
    fun migrate_blankNames_renamedUnnamed() {
        val user = insertUser("user")
        val account = insertAccount(user, "   ")
        insertCategory(user, " ")

        migrateToLatest()

        assertEquals("Unnamed", accountName(account))
        assertEquals(listOf("Unnamed"), categoriesOf(user))
    }

    @Test
    fun migrate_categoryClashingOnceTrimmed_mergedIntoOldest() {
        val user = insertUser("user")
        val food = insertCategory(user, "Food")
        val padded = insertCategory(user, " food ")
        val tx = insertExpense(user, padded)

        migrateToLatest()

        assertEquals(listOf("Food"), categoriesOf(user))
        assertEquals(food, categoryIdOf(tx))
    }

    @Test
    fun migrate_accountsClashingOnceTrimmed_newerRenamed() {
        val user = insertUser("user")
        val wallet = insertAccount(user, "Wallet")
        val padded = insertAccount(user, " wallet")
        val blank1 = insertAccount(user, " ")
        val blank2 = insertAccount(user, "  ")

        migrateToLatest()

        assertEquals("Wallet", accountName(wallet))
        assertEquals("wallet (2)", accountName(padded))
        assertEquals("Unnamed", accountName(blank1))
        assertEquals("Unnamed (2)", accountName(blank2))
    }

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

    private fun insertCategory(user: Long, name: String): Long =
        jdbc.queryForObject(
            "INSERT INTO category (name, user_id) VALUES (?, ?) RETURNING id",
            Long::class.java,
            name,
            user,
        )!!

    private fun insertAccount(user: Long, name: String): Long =
        jdbc.queryForObject(
            "INSERT INTO account (name, balance, currency, user_id) " +
                "VALUES (?, 0, 'USD', ?) RETURNING id",
            Long::class.java,
            name,
            user,
        )!!

    private fun insertExpense(user: Long, category: Long): Long {
        val account = insertAccount(user, "Account $category")
        return jdbc.queryForObject(
            "INSERT INTO transaction " +
                "(type, amount, currency, from_account_id, user_id, " +
                "category_id) " +
                "VALUES ('EXPENSE', 1, 'USD', ?, ?, ?) RETURNING id",
            Long::class.java,
            account,
            user,
            category,
        )!!
    }

    private fun categoriesOf(user: Long): List<String> =
        jdbc.query(
            "SELECT name FROM category WHERE user_id = ? ORDER BY name",
            { rs, _ -> rs.getString("name") },
            user,
        )

    private fun categoryIdOf(tx: Long): Long =
        jdbc.queryForObject(
            "SELECT category_id FROM transaction WHERE id = ?",
            Long::class.java,
            tx,
        )!!

    private fun accountName(account: Long): String =
        jdbc.queryForObject(
            "SELECT name FROM account WHERE id = ?",
            String::class.java,
            account,
        )!!
}
