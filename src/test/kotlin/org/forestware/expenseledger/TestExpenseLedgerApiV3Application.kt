package org.forestware.expenseledger

import org.forestware.expenseledger.config.PostgresContainerInitializer
import org.springframework.boot.runApplication

fun main(args: Array<String>) {
    runApplication<ExpenseLedgerApiV3Application>(
        "--spring.security.oauth2.resourceserver.jwt.issuer-uri=https://securetoken.google.com/expense-ledger-a0aa2",
        // application-test.yaml sets this too late to gate the vault://
        // config import; command-line args are bound before it resolves.
        "--spring.cloud.vault.enabled=false",
        *args,
    ) {
        setInitializers(listOf(PostgresContainerInitializer))
        setAdditionalProfiles("test")
    }
}
