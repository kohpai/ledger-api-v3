package org.forestware.expenseledger

import org.forestware.expenseledger.config.PostgresContainerInitializer
import org.springframework.boot.runApplication

fun main(args: Array<String>) {
    runApplication<ExpenseLedgerApiV3Application>(
        "--spring.security.oauth2.resourceserver.jwt.issuer-uri=https://securetoken.google.com/expense-ledger-a0aa2",
        *args,
    ) {
        setInitializers(listOf(PostgresContainerInitializer))
        setAdditionalProfiles("test")
    }
}
