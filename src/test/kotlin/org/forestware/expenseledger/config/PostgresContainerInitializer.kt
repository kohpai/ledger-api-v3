package org.forestware.expenseledger.config

import org.springframework.boot.test.util.TestPropertyValues
import org.springframework.context.ApplicationContextInitializer
import org.springframework.context.ConfigurableApplicationContext
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName

object PostgresContainerInitializer :
    ApplicationContextInitializer<ConfigurableApplicationContext> {
    val container =
        PostgreSQLContainer(DockerImageName.parse("postgres:18.4-alpine"))
            .also { it.start() }

    override fun initialize(ctx: ConfigurableApplicationContext) {
        TestPropertyValues.of(
            "spring.datasource.url=${container.jdbcUrl}",
            "spring.datasource.username=expense_ledger",
            "spring.datasource.password=expense_ledger",
            "spring.flyway.url=${container.jdbcUrl}",
            "spring.flyway.user=${container.username}",
            "spring.flyway.password=${container.password}",
        ).applyTo(ctx.environment)
    }
}
