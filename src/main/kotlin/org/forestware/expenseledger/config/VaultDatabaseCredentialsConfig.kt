package org.forestware.expenseledger.config

import com.zaxxer.hikari.HikariDataSource
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties
import org.springframework.cloud.context.config.annotation.RefreshScope
import org.springframework.cloud.context.refresh.ContextRefresher
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.vault.core.lease.SecretLeaseContainer
import org.springframework.vault.core.lease.event.SecretLeaseExpiredEvent
import javax.sql.DataSource

// The database secrets engine issues RENEW-mode leases: Vault keeps extending
// the same credentials' TTL but refuses once the role's max_ttl is hit, and
// Spring Cloud Vault does not auto-fetch a replacement at that point. So on
// expiry we force a full config refresh, which re-reads database/creds/<role>
// from OpenBao, and rebuild this @RefreshScope DataSource from the result.
// Gated on spring.cloud.vault.enabled: when Vault is disabled (see
// application-test.yaml) no SecretLeaseContainer bean exists to inject.
@Configuration
@ConditionalOnProperty(
    name = ["spring.cloud.vault.enabled"],
    matchIfMissing = true,
)
class VaultDatabaseCredentialsConfig(
    leaseContainer: SecretLeaseContainer,
    contextRefresher: ContextRefresher,
    @Value("\${spring.cloud.vault.database.backend}") backend: String,
    @Value("\${spring.cloud.vault.database.role}") role: String,
) {
    init {
        val credsPath = "$backend/creds/$role"
        leaseContainer.addLeaseListener { event ->
            val expired = event is SecretLeaseExpiredEvent
            if (expired && event.source.path == credsPath) {
                contextRefresher.refresh()
            }
        }
    }

    @Bean
    @RefreshScope
    fun dataSource(properties: DataSourceProperties): DataSource =
        properties
            .initializeDataSourceBuilder()
            .type(HikariDataSource::class.java)
            .build()
}
