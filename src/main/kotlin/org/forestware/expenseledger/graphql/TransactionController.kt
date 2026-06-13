package org.forestware.expenseledger.graphql

import com.querydsl.core.BooleanBuilder
import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.QExpense
import org.forestware.expenseledger.domain.transaction.QIncome
import org.forestware.expenseledger.domain.transaction.QTransaction
import org.forestware.expenseledger.domain.transaction.QTransfer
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
import java.time.temporal.ChronoUnit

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
            .orElseThrow {
                ResourceNotFoundException(
                    "Transaction $transactionId not found",
                )
            }
        tx.rollBack()
        return transactionRepository.save(tx)
    }

    @QueryMapping
    @Transactional(readOnly = true)
    fun transaction(@Argument id: Long): Transaction =
        transactionRepository.findById(id).orElseThrow {
            ResourceNotFoundException("Transaction $id not found")
        }

    @QueryMapping
    @Transactional(readOnly = true)
    fun transactions(
        subrange: ScrollSubrange,
        @Argument sort: List<OrderInput>?,
        @Argument filter: TransactionFilter?,
    ): Slice<Transaction> {
        val predicate = BooleanBuilder()
        predicate.fromFilter(filter)

        val effectiveSort = sort ?: defaultSort
        val pageable = subrange.toPageable(effectiveSort.toSort())
        return transactionRepository.findAll(predicate, pageable)
    }

    @MutationMapping
    @Transactional
    fun withdraw(
        @Argument fromAccountId: Long,
        @Argument amount: MoneyInput,
    ): Expense {
        val from = accountRepository.findById(fromAccountId).orElseThrow {
            ResourceNotFoundException(
                "From account ID $fromAccountId not found",
            )
        }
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
        val to = accountRepository.findById(toAccountId).orElseThrow {
            ResourceNotFoundException(
                "To account ID $toAccountId not found",
            )
        }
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
        val from = accountRepository.findById(fromAccountId).orElseThrow {
            ResourceNotFoundException(
                "From account ID $fromAccountId not found",
            )
        }
        val to = accountRepository.findById(toAccountID).orElseThrow {
            ResourceNotFoundException(
                "To account ID $toAccountID not found",
            )
        }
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

    fun BooleanBuilder.fromFilter(filter: TransactionFilter?) {
        if (filter == null) {
            return
        }

        val tx = QTransaction.transaction

        // TODO: use geolocation to determine timezone of the client
        val fromDate = filter.fromDate?.toStartOfDay()
        fromDate?.let {
            this.and(tx._committedAt.goe(it))
        }

        // TODO: use geolocation to determine timezone of the client
        val toDate = filter.toDate?.toStartOfDay()?.plus(1, ChronoUnit.DAYS)
        toDate?.let {
            this.and(tx._committedAt.lt(it))
        }

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw TransactionFilterInvalidDateRangeException(
                "fromDate must be before toDate",
            )
        }

        filter.categoryId?.let { categoryId ->
            this.and(tx.category.id.eq(categoryId))
        }

        filter.accountId?.let { accountId ->
            // Filter by account (either from_account_id or to_account_id)
            val expenseFrom = tx.`as`(
                QExpense::class.java,
            ).from.id.eq(accountId)
            val incomeTo = tx.`as`(QIncome::class.java).to.id.eq(accountId)
            val transferFrom = tx.`as`(
                QTransfer::class.java,
            ).from.id.eq(accountId)
            val transferTo = tx.`as`(
                QTransfer::class.java,
            ).to.id.eq(accountId)

            this.and(
                expenseFrom.or(incomeTo).or(transferFrom).or(transferTo),
            )
        }

        filter.type?.let { transactionType ->
            this.and(tx.dtype.eq(transactionType.name))
        }
    }
}
