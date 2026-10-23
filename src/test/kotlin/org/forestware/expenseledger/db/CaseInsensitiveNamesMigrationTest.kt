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

/** Migrates a fresh database to V8, seeds it, then runs V9. */
class CaseInsensitiveNamesMigrationTest {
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
        flyway("8").migrate()
    }

    @AfterEach
    fun tearDown() {
        container.stop()
    }

    @Test
    fun migrate_categoriesDifferingInCase_mergedIntoOldest() {
        val user = insertUser("user")
        val food = insertCategory(user, "Food")
        val lower = insertCategory(user, "food")
        val upper = insertCategory(user, "FOOD")
        val lowerTx = insertExpense(user, lower)
        val upperTx = insertExpense(user, upper)

        migrateToLatest()

        assertEquals(listOf("Food"), categoriesOf(user))
        assertEquals(food, categoryIdOf(lowerTx))
        assertEquals(food, categoryIdOf(upperTx))
    }

    @Test
    fun migrate_ownOtherDifferingInCase_mergedIntoSentinel() {
        val user = insertUser("user")
        val own = insertCategory(user, "other")
        val sentinel = insertCategory(user, "Other")
        val tx = insertExpense(user, own)

        migrateToLatest()

        assertEquals(listOf("Other"), categoriesOf(user))
        assertEquals(sentinel, categoryIdOf(tx))
    }

    @Test
    fun migrate_accountsDifferingInCase_newerRenamed() {
        val user = insertUser("user")
        val cash = insertAccount(user, "Cash")
        val lower = insertAccount(user, "cash")
        val upper = insertAccount(user, "CASH")

        migrateToLatest()

        assertEquals("Cash", accountName(cash))
        assertEquals("cash (2)", accountName(lower))
        assertEquals("CASH (3)", accountName(upper))
    }

    @Test
    fun migrate_2Users_sameNameKept() {
        val user1 = insertUser("user1")
        val user2 = insertUser("user2")
        insertCategory(user1, "Food")
        insertCategory(user2, "food")
        val cash1 = insertAccount(user1, "Cash")
        val cash2 = insertAccount(user2, "cash")

        migrateToLatest()

        assertEquals(listOf("Food"), categoriesOf(user1))
        assertEquals(listOf("food"), categoriesOf(user2))
        assertEquals("Cash", accountName(cash1))
        assertEquals("cash", accountName(cash2))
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
