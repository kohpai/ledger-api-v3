package org.forestware.expenseledger.config

import com.zaxxer.hikari.HikariDataSource
import com.zaxxer.hikari.util.Credentials
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties
import org.springframework.cloud.vault.config.VaultAutoConfiguration.TaskSchedulerWrapper
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.vault.authentication.SessionManager
import org.springframework.vault.authentication.event.AuthenticationEventMulticaster
import org.springframework.vault.core.VaultOperations
import org.springframework.vault.core.lease.SecretLeaseContainer
import org.springframework.vault.core.lease.domain.RequestedSecret
import org.springframework.vault.core.lease.event.LeaseListener
import org.springframework.vault.core.lease.event.SecretLeaseCreatedEvent
import org.springframework.vault.core.lease.event.SecretLeaseEvent

// The pool logs in with dynamic credentials from OpenBao's database secrets
// engine. One rotating lease backs them: the container renews it until the
// role's max_ttl, then fetches new credentials. It also fetches new ones
// when the login token is replaced, because OpenBao revokes a token's
// leases with it. Every new pair is swapped into the live pool; idle
// connections close at once, busy ones when returned.
// Gated on spring.cloud.vault.enabled: tests turn Vault off and use a
// plain datasource.
@Configuration
@ConditionalOnProperty(
    name = ["spring.cloud.vault.enabled"],
    matchIfMissing = true,
)
class VaultDatabaseCredentialsConfig {
    @Bean
    fun databaseCredentialsLeases(
        vault: VaultOperations,
        sessionManager: SessionManager,
        scheduler: TaskSchedulerWrapper,
    ): SecretLeaseContainer =
        SecretLeaseContainer(vault, scheduler.taskScheduler).also {
            // Lets the container fetch new secrets when the token changes.
            if (sessionManager is AuthenticationEventMulticaster) {
                sessionManager.addAuthenticationListener(
                    it.authenticationListener,
                )
                sessionManager.addErrorListener(it.authenticationErrorListener)
            }
        }

    @Bean
    @ConfigurationProperties("spring.datasource.hikari")
    fun dataSource(
        properties: DataSourceProperties,
        leases: SecretLeaseContainer,
        @Value("\${ledger.vault.database.backend}") backend: String,
        @Value("\${ledger.vault.database.role}") role: String,
    ): HikariDataSource {
        val dataSource =
            properties
                .initializeDataSourceBuilder()
                .type(HikariDataSource::class.java)
                .build()
        val secret = RequestedSecret.rotating("$backend/creds/$role")
        leases.addLeaseListener(PoolCredentialsSwap(secret, dataSource))
        leases.addRequestedSecret(secret)
        leases.start()
        checkNotNull(dataSource.username) {
            "No database credentials from ${secret.path}"
        }
        return dataSource
    }
}

class PoolCredentialsSwap(
    private val secret: RequestedSecret,
    private val dataSource: HikariDataSource,
) : LeaseListener {
    override fun onLeaseEvent(event: SecretLeaseEvent) {
        if (event.source != secret || event !is SecretLeaseCreatedEvent) return
        val username = event.secrets["username"] as String
        dataSource.credentials =
            Credentials.of(username, event.secrets["password"] as String)
        dataSource.hikariPoolMXBean?.softEvictConnections()
        logger.info("Database pool now logs in as {}", username)
    }

    private companion object {
        val logger = LoggerFactory.getLogger(PoolCredentialsSwap::class.java)
    }
}
