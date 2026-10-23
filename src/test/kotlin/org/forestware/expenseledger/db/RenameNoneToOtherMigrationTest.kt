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

/** Migrates a fresh database to V6, seeds it, then runs V7. */
class RenameNoneToOtherMigrationTest {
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
        flyway("6").migrate()
    }

    @AfterEach
    fun tearDown() {
        container.stop()
    }

    @Test
    fun migrate_none_renamedToOtherKeepingTransactions() {
        val user = insertUser("user")
        val none = insertCategory(user, "None")
        val tx = insertExpense(user, none)

        migrateToLatest()

        assertEquals(listOf("Other" to "ANY"), categoriesOf(user))
        assertEquals(none, categoryIdOf(tx))
        assertEquals(none, categoryId(user, "Other"))
    }

    @Test
    fun migrate_ownOther_mergedIntoSentinel() {
        val user = insertUser("user")
        val none = insertCategory(user, "None")
        val own = insertCategory(user, "Other", "EXPENSE")
        val ownTx = insertExpense(user, own)
        val noneTx = insertExpense(user, none)

        migrateToLatest()

        assertEquals(listOf("Other" to "ANY"), categoriesOf(user))
        assertEquals(none, categoryIdOf(ownTx))
        assertEquals(none, categoryIdOf(noneTx))
    }

    @Test
    fun migrate_ownOtherWithoutNone_becomesSentinel() {
        val user = insertUser("user")
        val own = insertCategory(user, "Other", "EXPENSE")

        migrateToLatest()

        assertEquals(listOf("Other" to "ANY"), categoriesOf(user))
        assertEquals(own, categoryId(user, "Other"))
    }

    @Test
    fun migrate_2Users_eachMigratedOnItsOwn() {
        val user1 = insertUser("user1")
        val user2 = insertUser("user2")
        insertCategory(user1, "None")
        insertCategory(user1, "Food", "EXPENSE")
        insertCategory(user2, "None")
        insertCategory(user2, "Other", "INCOME")

        migrateToLatest()

        assertEquals(
            listOf("Food" to "EXPENSE", "Other" to "ANY"),
            categoriesOf(user1),
        )
        assertEquals(listOf("Other" to "ANY"), categoriesOf(user2))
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

    private fun insertCategory(
        user: Long,
        name: String,
        type: String = "ANY",
    ): Long =
        jdbc.queryForObject(
            "INSERT INTO category (name, type, user_id) VALUES (?, ?, ?) " +
                "RETURNING id",
            Long::class.java,
            name,
            type,
            user,
        )!!

    private fun insertExpense(user: Long, category: Long): Long {
        val account = jdbc.queryForObject(
            "INSERT INTO account (name, balance, currency, user_id) " +
                "VALUES (gen_random_uuid()::TEXT, 0, 'USD', ?) RETURNING id",
            Long::class.java,
            user,
        )!!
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

    private fun categoriesOf(user: Long): List<Pair<String, String>> =
        jdbc.query(
            "SELECT name, type FROM category WHERE user_id = ? ORDER BY name",
            { rs, _ -> rs.getString("name") to rs.getString("type") },
            user,
        )

    private fun categoryId(user: Long, name: String): Long =
        jdbc.queryForObject(
            "SELECT id FROM category WHERE user_id = ? AND name = ?",
            Long::class.java,
            user,
            name,
        )!!

    private fun categoryIdOf(tx: Long): Long =
        jdbc.queryForObject(
            "SELECT category_id FROM transaction WHERE id = ?",
            Long::class.java,
            tx,
        )!!
}
