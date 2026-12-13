package org.forestware.expenseledger

import org.forestware.expenseledger.config.PostgresContainerInitializer
import org.springframework.boot.runApplication

fun main(args: Array<String>) {
    runApplication<ExpenseLedgerApiV3Application>(
        "--spring.security.oauth2.resourceserver.jwt.issuer-uri=https://securetoken.google.com/expense-ledger-a0aa2",
        // Local web app dev servers.
        "--ledger.cors.allowed-origins=http://localhost:5173,http://localhost:3000",
        *args,
    ) {
        setInitializers(listOf(PostgresContainerInitializer))
        setAdditionalProfiles("test")
    }
}
