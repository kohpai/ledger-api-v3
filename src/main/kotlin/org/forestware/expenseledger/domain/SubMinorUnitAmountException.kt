package org.forestware.expenseledger.domain

import java.math.BigDecimal

class SubMinorUnitAmountException(amount: BigDecimal, currency: Currency) :
    RuntimeException(
        "$amount is finer than the minor unit of $currency, " +
            "which allows ${currency.minorUnits} decimal places",
    )
