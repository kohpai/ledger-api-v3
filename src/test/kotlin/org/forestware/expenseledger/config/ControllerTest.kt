package org.forestware.expenseledger.config

import org.springframework.boot.graphql.test.autoconfigure.tester.AutoConfigureHttpGraphQlTester
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.ContextConfiguration

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    // Set here (not just application-test.yaml) because Spring Cloud
    // Vault's config-data import runs while resolving application.yaml,
    // before profile-specific YAML documents are guaranteed to be bound.
    properties = ["spring.cloud.vault.enabled=false"],
)
@AutoConfigureHttpGraphQlTester
@ContextConfiguration(initializers = [PostgresContainerInitializer::class])
@ActiveProfiles("test")
annotation class ControllerTest
