package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.MoneyInput
import org.forestware.expenseledger.domain.transaction.Expense
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

@Controller
class ExpenseController(
    private val expenseRepository: ExpenseRepository,
    private val accountRepository: AccountRepository,
) {
    @MutationMapping
    @Transactional
    fun withdraw(
        @Argument fromAccountId: Long,
        @Argument amount: MoneyInput,
    ): Expense {
        val from = accountRepository.findById(fromAccountId).orElseThrow()
        val (amount, currency) = amount
        val expense = Expense(Money(BigDecimal(amount), currency), from)
        expense.commit()
        accountRepository.save(from)
        return expenseRepository.save(expense)
    }
}
