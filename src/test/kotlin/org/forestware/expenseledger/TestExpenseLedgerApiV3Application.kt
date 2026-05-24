package org.forestware.expenseledger

import org.springframework.boot.fromApplication
import org.springframework.boot.with

fun main(args: Array<String>) {
    fromApplication<ExpenseLedgerApiV3Application>().with(
        TestcontainersConfiguration::class,
    ).run(*args)
}
