package org.forestware.expenseledger.graphql

import com.querydsl.core.BooleanBuilder
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.DefaultCategories
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.QExpense
import org.forestware.expenseledger.domain.transaction.QIncome
import org.forestware.expenseledger.domain.transaction.QTransaction
import org.forestware.expenseledger.domain.transaction.QTransfer
import org.forestware.expenseledger.domain.transaction.Transaction
import org.forestware.expenseledger.domain.transaction.TransactionException
import org.forestware.expenseledger.domain.transaction.Transfer
import org.forestware.expenseledger.domain.transaction.UnknownTransactionTypeException
import org.springframework.data.domain.Slice
import org.springframework.graphql.data.ArgumentValue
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
    private val categoryRepository: CategoryRepository,
    private val entityManager: EntityManager,
) {
    @MutationMapping
    @Transactional
    fun deleteTransaction(@Argument id: Long): Long {
        val tx = transactionRepository.findById(id).orElseThrow {
            ResourceNotFoundException("Transaction $id not found")
        }
        tx.reverse()
        transactionRepository.delete(tx)
        return id
    }

    @MutationMapping
    @Transactional
    fun updateTransaction(
        @Argument id: Long,
        @Argument amount: MoneyInput?,
        @Argument convertedAmount: MoneyInput?,
        @Argument categoryId: ArgumentValue<Long>,
        @Argument description: ArgumentValue<String>,
    ): Transaction {
        val tx = lockTransaction(id)
        val newAmount = amount?.toMoney() ?: tx.amount
        val category =
            if (categoryId.isOmitted) tx.category
            else getCategory(categoryId.value())
        val newDescription =
            if (description.isOmitted) tx.description
            else description.value()

        if (convertedAmount != null && tx !is Transfer) {
            throw TransactionException(
                "convertedAmount only applies to a Transfer",
            )
        }

        when (tx) {
            is Expense -> tx.amend(newAmount, category, newDescription)
            is Income -> tx.amend(newAmount, category, newDescription)
            is Transfer -> tx.amend(
                newAmount,
                convertedAmount?.toMoney() ?: tx.convertedAmount,
                category,
                newDescription,
            )
            else -> throw UnknownTransactionTypeException(tx)
        }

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

        val pageable = subrange.toPageable(sort?.toSort() ?: defaultSort)
        return transactionRepository.findAll(predicate, pageable)
    }

    @MutationMapping
    @Transactional
    fun withdraw(
        @Argument fromAccountId: Long,
        @Argument amount: MoneyInput,
        @Argument categoryId: Long?,
        @Argument description: String?,
    ): Expense {
        val from = accountRepository.findById(fromAccountId).orElseThrow {
            ResourceNotFoundException(
                "From account ID $fromAccountId not found",
            )
        }
        val category = getCategory(categoryId)
        val (amount, currency) = amount

        val expense = Expense(
            Money(BigDecimal(amount), currency),
            from,
            category,
            description,
        )

        return transactionRepository.save(expense)
    }

    @MutationMapping
    @Transactional
    fun deposit(
        @Argument toAccountId: Long,
        @Argument amount: MoneyInput,
        @Argument categoryId: Long?,
        @Argument description: String?,
    ): Income {
        val to = accountRepository.findById(toAccountId).orElseThrow {
            ResourceNotFoundException(
                "To account ID $toAccountId not found",
            )
        }
        val category = getCategory(categoryId)
        val (amount, currency) = amount

        val income = Income(
            Money(BigDecimal(amount), currency),
            to,
            category,
            description,
        )

        return transactionRepository.save(income)
    }

    @MutationMapping
    @Transactional
    fun transfer(
        @Argument fromAccountId: Long,
        @Argument toAccountId: Long,
        @Argument amount: MoneyInput,
        @Argument convertedAmount: MoneyInput?,
        @Argument categoryId: Long?,
        @Argument description: String?,
    ): Transfer {
        val from = accountRepository.findById(fromAccountId).orElseThrow {
            ResourceNotFoundException(
                "From account ID $fromAccountId not found",
            )
        }
        val to = accountRepository.findById(toAccountId).orElseThrow {
            ResourceNotFoundException(
                "To account ID $toAccountId not found",
            )
        }
        val category = getCategory(categoryId)
        val (amount, currency) = amount
        val converted =
            convertedAmount?.let { (a, c) -> Money(BigDecimal(a), c) }

        val transfer = Transfer(
            Money(BigDecimal(amount), currency),
            from,
            to,
            converted,
            category,
            description,
        )

        return transactionRepository.save(transfer)
    }

    private fun lockAccount(id: Long, role: String): Account =
        accountRepository.findLockedById(id).orElseThrow {
            ResourceNotFoundException("$role account ID $id not found")
        }

    /**
     * Locks the transaction row, then its accounts in ID order (the same
     * order the create mutations use), reloading each account so the
     * balance being corrected is the latest committed one.
     */
    private fun lockTransaction(id: Long): Transaction {
        val tx = transactionRepository.findLockedById(id).orElseThrow {
            ResourceNotFoundException("Transaction $id not found")
        }
        val accounts = when (tx) {
            is Expense -> listOf(tx.from)
            is Income -> listOf(tx.to)
            is Transfer -> listOf(tx.from, tx.to)
            else -> emptyList()
        }
        accounts.sortedBy { it.id }.forEach {
            entityManager.refresh(it, LockModeType.PESSIMISTIC_WRITE)
        }
        return tx
    }

    private fun getCategory(categoryId: Long?): Category {
        if (categoryId == null) {
            return categoryRepository
                .findCategoryByName(DefaultCategories.NONE.name).orElseThrow {
                    DefaultCategoryNotFoundException(
                        "Default category None not found",
                    )
                }
        }

        return categoryRepository.findById(categoryId).orElseThrow {
            ResourceNotFoundException("Category $categoryId not found")
        }
    }

    private fun BooleanBuilder.fromFilter(filter: TransactionFilter?) {
        if (filter == null) {
            return
        }

        val tx = QTransaction.transaction

        // TODO: use geolocation to determine timezone of the client
        val fromDate = filter.fromDate?.toStartOfDay()
        fromDate?.let {
            this.and(tx.occurredAt.goe(it))
        }

        // TODO: use geolocation to determine timezone of the client
        val toDate = filter.toDate?.toStartOfDay()?.plus(1, ChronoUnit.DAYS)
        toDate?.let {
            this.and(tx.occurredAt.lt(it))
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
