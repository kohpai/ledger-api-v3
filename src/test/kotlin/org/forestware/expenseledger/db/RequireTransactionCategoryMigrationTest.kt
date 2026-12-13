package org.forestware.expenseledger.db

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Migrates a fresh database to V14, seeds it, then runs V15. */
class RequireTransactionCategoryMigrationTest {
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
        flyway("14").migrate()
    }

    @AfterEach
    fun tearDown() {
        container.stop()
    }

    @Test
    fun migrate_noCategory_movedToOther() {
        val user = insertUser("user")
        val other = insertCategory(user, "Other")
        val food = insertCategory(user, "Food")
        val uncategorized = insertExpense(user, null)
        val categorized = insertExpense(user, food)

        migrateToLatest()

        assertEquals(other, categoryIdOf(uncategorized))
        assertEquals(food, categoryIdOf(categorized))
    }

    @Test
    fun migrate_noCategoryAndNoOther_otherCreated() {
        val user = insertUser("user")
        val tx = insertExpense(user, null)

        migrateToLatest()

        assertEquals(listOf("Other" to "ANY"), categoriesOf(user))
        assertEquals(categoryId(user, "Other"), categoryIdOf(tx))
    }

    @Test
    fun migrate_2Users_eachMovedToTheirOwnOther() {
        val user1 = insertUser("user1")
        val user2 = insertUser("user2")
        val other1 = insertCategory(user1, "Other")
        val tx1 = insertExpense(user1, null)
        val tx2 = insertExpense(user2, null)

        migrateToLatest()

        assertEquals(other1, categoryIdOf(tx1))
        assertEquals(categoryId(user2, "Other"), categoryIdOf(tx2))
    }

    @Test
    fun migrate_thenInsertWithoutCategory_rejected() {
        val user = insertUser("user")

        migrateToLatest()

        assertFailsWith<DataIntegrityViolationException> {
            insertExpense(user, null)
        }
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

    private fun insertExpense(user: Long, category: Long?): Long {
        val account = jdbc.queryForObject(
            "INSERT INTO account (name, currency, user_id) " +
                "VALUES (gen_random_uuid()::TEXT, 'USD', ?) RETURNING id",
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
