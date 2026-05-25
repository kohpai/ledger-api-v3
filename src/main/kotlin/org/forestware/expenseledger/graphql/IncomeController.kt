package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.MoneyInput
import org.forestware.expenseledger.domain.transaction.Income
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

@Controller
class IncomeController(
    private val incomeRepository: IncomeRepository,
    private val accountRepository: AccountRepository,
) {
    @MutationMapping
    @Transactional
    fun deposit(
        @Argument toAccountId: Long,
        @Argument amount: MoneyInput,
    ): Income {
        val to = accountRepository.findById(toAccountId).orElseThrow()
        val (amount, currency) = amount
        val income = Income(Money(BigDecimal(amount), currency), to)
        income.commit()
        accountRepository.save(to)
        return incomeRepository.save(income)
    }
}
