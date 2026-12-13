package org.forestware.expenseledger.config

import com.zaxxer.hikari.HikariDataSource
import org.springframework.boot.health.contributor.Health
import org.springframework.boot.health.contributor.HealthIndicator
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import java.sql.DriverManager
import java.sql.SQLException
import java.util.Properties
import java.util.concurrent.TimeUnit

// Liveness safety net: if Postgres keeps rejecting the pool's credentials,
// the pod is stuck, and a restart fetches fresh ones. Only a rejected
// login (SQLState class 28) counts. An unreachable database is not this
// pod's fault, and restarting it would not help. Logins run in the
// background, so a slow database never stalls the probe.
class DatabaseLoginHealthIndicator(private val logIn: () -> Unit) :
    HealthIndicator {
    @Volatile
    private var rejected = false

    @Scheduled(fixedDelay = 15, timeUnit = TimeUnit.SECONDS)
    fun check() {
        rejected =
            try {
                logIn()
                false
            } catch (e: SQLException) {
                e.sqlState?.startsWith(INVALID_AUTHORIZATION) == true
            }
    }

    override fun health(): Health =
        if (rejected) {
            Health
                .down()
                .withDetail("reason", "database rejects the credentials")
                .build()
        } else {
            Health.up().build()
        }

    private companion object {
        const val INVALID_AUTHORIZATION = "28"
    }
}

@Configuration
@EnableScheduling
class DatabaseLoginHealthConfig {
    @Bean
    fun databaseLoginHealthIndicator(dataSource: HikariDataSource) =
        DatabaseLoginHealthIndicator {
            val credentials = dataSource.credentials
            val properties =
                Properties().apply {
                    credentials.username?.let { setProperty("user", it) }
                    credentials.password?.let { setProperty("password", it) }
                    setProperty("loginTimeout", "5")
                    setProperty("connectTimeout", "5")
                }
            DriverManager.getConnection(dataSource.jdbcUrl, properties).close()
        }
}
