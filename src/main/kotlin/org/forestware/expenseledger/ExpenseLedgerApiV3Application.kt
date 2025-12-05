package org.forestware.expenseledger

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class ExpenseLedgerApiV3Application

fun main(args: Array<String>) {
    runApplication<ExpenseLedgerApiV3Application>(*args)
}
