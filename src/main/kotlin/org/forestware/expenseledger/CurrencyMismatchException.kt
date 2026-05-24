package org.forestware.expenseledger

class CurrencyMismatchException(
    val expected: Currency,
    val actual: Currency,
) : RuntimeException(
        "Currency mismatch in a transaction, " +
            "expected: $expected, actual: $actual",
    )
