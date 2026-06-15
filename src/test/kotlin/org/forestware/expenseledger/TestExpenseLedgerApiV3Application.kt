package org.forestware.expenseledger

import org.springframework.boot.fromApplication
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.with
import org.springframework.context.annotation.Bean
import org.springframework.test.context.DynamicPropertyRegistrar
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName

fun main(args: Array<String>) {
    fromApplication<ExpenseLedgerApiV3Application>().with(
        TestcontainersConfiguration::class,
    ).run(*args)
}

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {
    @Bean
    fun postgresContainer(): PostgreSQLContainer =
        PostgreSQLContainer(DockerImageName.parse("postgres:18.4-alpine"))

    @Bean
    fun dynamicPropertyRegistrar(
        container: PostgreSQLContainer,
    ): DynamicPropertyRegistrar =
        { registry ->
            registry.add("spring.datasource.url") { container.jdbcUrl }
            registry.add("spring.datasource.username") { "expense_ledger" }
            registry.add("spring.datasource.password") { "expense_ledger" }
            registry.add("spring.flyway.url") { container.jdbcUrl }
            registry.add("spring.flyway.user") { container.username }
            registry.add("spring.flyway.password") { container.password }
        }
}
