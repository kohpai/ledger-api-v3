package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.Transaction
import org.forestware.expenseledger.domain.transaction.Transfer
import org.springframework.data.domain.Slice
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.graphql.data.query.ScrollSubrange
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

enum class TransactionType { EXPENSE, INCOME, TRANSFER }

data class TransactionFilter(
    val fromDate: String? = null,
    val toDate: String? = null,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val type: TransactionType? = null,
)

@Controller
class TransactionController(
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
) {
    @MutationMapping
    @Transactional
    fun rollBack(@Argument transactionId: Long): Transaction {
        val tx = transactionRepository.findById(transactionId)
            .orElseThrow { NoSuchElementException("Transaction $transactionId not found") }
        tx.rollBack()
        return transactionRepository.save(tx)
    }

    @QueryMapping
    @Transactional(readOnly = true)
    fun transaction(@Argument id: Long): Transaction? =
        transactionRepository.findById(id).orElse(null)

    @QueryMapping
    @Transactional(readOnly = true)
    fun transactions(
        subrange: ScrollSubrange,
        @Argument sort: List<OrderInput> = defaultSort,
    ): Slice<Transaction> =
        transactionRepository.findAll(subrange.toPageable(sort.toSort()))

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

        return transactionRepository.save(expense)
    }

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

        return transactionRepository.save(income)
    }

    @MutationMapping
    @Transactional
    fun transfer(
        @Argument fromAccountId: Long,
        @Argument toAccountID: Long,
        @Argument amount: MoneyInput,
        @Argument convertedAmount: MoneyInput?,
    ): Transfer {
        val from = accountRepository.findById(fromAccountId).orElseThrow()
        val to = accountRepository.findById(toAccountID).orElseThrow()
        val (amount, currency) = amount
        val converted =
            convertedAmount?.let { (a, c) -> Money(BigDecimal(a), c) }
        val transfer =
            Transfer(Money(BigDecimal(amount), currency), from, to, converted)

        transfer.commit()
        accountRepository.save(from)
        accountRepository.save(to)

        return transactionRepository.save(transfer)
    }
}
