package org.forestware.expenseledger.config

import org.springframework.boot.test.util.TestPropertyValues
import org.springframework.context.ApplicationContextInitializer
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.vault.authentication.TokenAuthentication
import org.springframework.vault.client.VaultEndpoint
import org.springframework.vault.core.VaultTemplate
import org.springframework.vault.support.VaultMount
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.Network
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.net.URI
import java.sql.DriverManager
import java.time.Duration

// A dev-mode OpenBao with the database secrets engine wired to its own
// Postgres. Each OpenBaoRole is a database role plus an AppRole login, with
// its own TTLs, so test classes share the containers but not their leases.
object OpenBaoFixture {
    private val network = Network.newNetwork()

    val postgres: PostgreSQLContainer =
        PostgreSQLContainer(DockerImageName.parse("postgres:18.4-alpine"))
            .withNetwork(network)
            .withNetworkAliases("postgres")
            .also { it.start() }

    private val openBao: GenericContainer<*> =
        GenericContainer(DockerImageName.parse("openbao/openbao:2.6.2"))
            .withNetwork(network)
            .withExposedPorts(8200)
            .withCommand(
                "server",
                "-dev",
                "-dev-root-token-id=root",
                "-dev-listen-address=0.0.0.0:8200",
            ).waitingFor(Wait.forHttp("/v1/sys/health").forStatusCode(200))
            .also { it.start() }

    val root =
        VaultTemplate(
            VaultEndpoint.from(
                URI("http://${openBao.host}:${openBao.getMappedPort(8200)}"),
            ),
            TokenAuthentication("root"),
        )

    init {
        root.opsForSys().mount("database", VaultMount.create("database"))
        root.write(
            "database/config/ledger",
            mapOf(
                "plugin_name" to "postgresql-database-plugin",
                "connection_url" to
                    "postgresql://{{username}}:{{password}}@postgres:5432/" +
                    "${postgres.databaseName}?sslmode=disable",
                "username" to postgres.username,
                "password" to postgres.password,
                "allowed_roles" to "*",
            ),
        )
        root.opsForSys().authMount("approle", VaultMount.create("approle"))
    }

    fun properties(): Array<String> =
        arrayOf(
            "spring.cloud.vault.enabled=true",
            "spring.cloud.vault.scheme=http",
            "spring.cloud.vault.host=${openBao.host}",
            "spring.cloud.vault.port=${openBao.getMappedPort(8200)}",
            "spring.cloud.vault.authentication=APPROLE",
            "spring.datasource.url=${postgres.jdbcUrl}",
            "spring.flyway.url=${postgres.jdbcUrl}",
            "spring.flyway.user=${postgres.username}",
            "spring.flyway.password=${postgres.password}",
        )

    // Whether a fresh login with these credentials gets in.
    fun canLogIn(username: String, password: String): Boolean =
        runCatching {
            DriverManager
                .getConnection(postgres.jdbcUrl, username, password)
                .close()
        }.isSuccess
}

// Wires a test context to log in as `name`, whose tokens live tokenMaxTtl
// and whose DB credentials live credsMaxTtl.
open class OpenBaoRole(
    private val name: String,
    tokenMaxTtl: Duration,
    credsMaxTtl: Duration,
) : ApplicationContextInitializer<ConfigurableApplicationContext> {
    private val root = OpenBaoFixture.root

    init {
        root.write(
            "database/roles/$name",
            mapOf(
                "db_name" to "ledger",
                "creation_statements" to
                    "CREATE ROLE \"{{name}}\" WITH LOGIN " +
                    "PASSWORD '{{password}}' VALID UNTIL '{{expiration}}';",
                "default_ttl" to "${credsMaxTtl.seconds}s",
                "max_ttl" to "${credsMaxTtl.seconds}s",
            ),
        )
        root.write(
            "sys/policies/acl/$name",
            mapOf(
                "policy" to
                    "path \"database/creds/$name\" " +
                    "{ capabilities = [\"read\"] }",
            ),
        )
        root.write(
            "auth/approle/role/$name",
            mapOf(
                "token_policies" to name,
                "token_ttl" to "${tokenMaxTtl.seconds}s",
                "token_max_ttl" to "${tokenMaxTtl.seconds}s",
            ),
        )
    }

    // Live database/creds leases of this role, as OpenBao sees them.
    fun leaseCount(): Int =
        root
            .list("sys/leases/lookup/database/creds/$name")
            .orEmpty()
            .size

    override fun initialize(ctx: ConfigurableApplicationContext) {
        val roleId =
            root
                .read("auth/approle/role/$name/role-id")!!
                .requiredData["role_id"]
        val secretId =
            root
                .write("auth/approle/role/$name/secret-id", null)!!
                .requiredData["secret_id"]
        TestPropertyValues
            .of(*OpenBaoFixture.properties())
            .and(
                "spring.cloud.vault.app-role.role-id=$roleId",
                "spring.cloud.vault.app-role.secret-id=$secretId",
                "ledger.vault.database.role=$name",
            ).applyTo(ctx.environment)
    }
}
