package org.forestware.expenseledger.graphql

import com.querydsl.core.BooleanBuilder
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.AccountRepository
import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.CategoryRepository
import org.forestware.expenseledger.domain.transaction.DefaultCategories
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.ExpenseRepository
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.IncomeRepository
import org.forestware.expenseledger.domain.transaction.QExpense
import org.forestware.expenseledger.domain.transaction.QIncome
import org.forestware.expenseledger.domain.transaction.QTransaction
import org.forestware.expenseledger.domain.transaction.QTransfer
import org.forestware.expenseledger.domain.transaction.Transaction
import org.forestware.expenseledger.domain.transaction.TransactionRepository
import org.forestware.expenseledger.domain.transaction.TransactionTypeRepository
import org.forestware.expenseledger.domain.transaction.Transfer
import org.forestware.expenseledger.domain.transaction.TransferRepository
import org.springframework.data.domain.Slice
import org.springframework.graphql.data.ArgumentValue
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.graphql.data.query.ScrollSubrange
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.Instant
import java.time.temporal.ChronoUnit

enum class TransactionType { EXPENSE, INCOME, TRANSFER }
enum class AccountRole { FROM, TO }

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
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository,
    private val transferRepository: TransferRepository,
) {
    @MutationMapping
    @Transactional
    fun deleteTransaction(@Argument id: Long): Long {
        val tx = lockTransaction(id, transactionRepository)
        tx.reverse()
        transactionRepository.delete(tx)
        return id
    }

    @MutationMapping
    @Transactional
    fun patchExpense(
        @Argument id: Long,
        @Argument fromAccountId: Long?,
        @Argument amount: MoneyInput?,
        @Argument categoryId: ArgumentValue<Long>,
        @Argument description: ArgumentValue<String>,
        @Argument occurredAt: String?,
    ): Expense {
        val expense = lockTransaction(
            id,
            expenseRepository,
            fromAccountId = fromAccountId,
        )
        fromAccountId?.let {
            expense.from = getLockedAccount(it, AccountRole.FROM)
        }
        return patch(expense, amount, categoryId, description, occurredAt)
    }

    @MutationMapping
    @Transactional
    fun patchIncome(
        @Argument id: Long,
        @Argument toAccountId: Long?,
        @Argument amount: MoneyInput?,
        @Argument categoryId: ArgumentValue<Long>,
        @Argument description: ArgumentValue<String>,
        @Argument occurredAt: String?,
    ): Income {
        val income = lockTransaction(
            id,
            incomeRepository,
            toAccountId = toAccountId,
        )
        toAccountId?.let { income.to = getLockedAccount(it, AccountRole.TO) }
        return patch(income, amount, categoryId, description, occurredAt)
    }

    @MutationMapping
    @Transactional
    fun patchTransfer(
        @Argument id: Long,
        @Argument fromAccountId: Long?,
        @Argument toAccountId: Long?,
        @Argument amount: MoneyInput?,
        @Argument convertedAmount: MoneyInput?,
        @Argument categoryId: ArgumentValue<Long>,
        @Argument description: ArgumentValue<String>,
        @Argument occurredAt: String?,
    ): Transfer {
        val transfer = lockTransaction(
            id,
            transferRepository,
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
        )
        fromAccountId?.let {
            transfer.from = getLockedAccount(it, AccountRole.FROM)
        }
        toAccountId?.let { transfer.to = getLockedAccount(it, AccountRole.TO) }
        convertedAmount?.let { transfer.convertedAmount = it.toMoney() }
        return patch(transfer, amount, categoryId, description, occurredAt)
    }

    /** Sets the given fields of [tx], commits and saves it. */
    private fun <T : Transaction> patch(
        tx: T,
        amount: MoneyInput?,
        categoryId: ArgumentValue<Long>,
        description: ArgumentValue<String>,
        occurredAt: String?,
    ): T {
        amount?.let { tx.amount = it.toMoney() }
        occurredAt?.let { tx.occurredAt = it.toInstant() }
        if (!categoryId.isOmitted) {
            tx.recategorize(getCategory(categoryId.value()))
        }
        if (!description.isOmitted) {
            tx.description = description.value()
        }
        tx.commit()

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
        @Argument occurredAt: String?,
    ): Expense {
        val from = lockAccount(fromAccountId, AccountRole.FROM)
        val category = getCategory(categoryId)
        val (amount, currency) = amount

        val expense = Expense(
            Money(BigDecimal(amount), currency),
            from,
            category,
            description,
            occurredAt?.toInstant() ?: Instant.now(),
        )

        expense.commit()

        return transactionRepository.save(expense)
    }

    @MutationMapping
    @Transactional
    fun deposit(
        @Argument toAccountId: Long,
        @Argument amount: MoneyInput,
        @Argument categoryId: Long?,
        @Argument description: String?,
        @Argument occurredAt: String?,
    ): Income {
        val to = lockAccount(toAccountId, AccountRole.TO)
        val category = getCategory(categoryId)
        val (amount, currency) = amount

        val income = Income(
            Money(BigDecimal(amount), currency),
            to,
            category,
            description,
            occurredAt?.toInstant() ?: Instant.now(),
        )

        income.commit()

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
        @Argument occurredAt: String?,
    ): Transfer {
        // Lock in ID order so concurrent transfers can't deadlock
        val (from, to) =
            if (fromAccountId <= toAccountId) {
                lockAccount(fromAccountId, AccountRole.FROM) to
                    lockAccount(toAccountId, AccountRole.TO)
            } else {
                lockAccount(toAccountId, AccountRole.TO).let { to ->
                    lockAccount(fromAccountId, AccountRole.FROM) to to
                }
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
            occurredAt?.toInstant() ?: Instant.now(),
        )

        transfer.commit()

        return transactionRepository.save(transfer)
    }

    private fun lockAccount(id: Long, role: AccountRole): Account =
        accountRepository.findLockedById(id).orElseThrow {
            ResourceNotFoundException("$role account ID $id not found")
        }

    /** Finds an account that [lockTransaction] has locked. */
    private fun getLockedAccount(id: Long, role: AccountRole): Account =
        accountRepository.findById(id).orElseThrow {
            ResourceNotFoundException("$role account ID $id not found")
        }

    /**
     * Locks the transaction row, then its accounts and the ones it moves to
     * in ID order (the same order the create mutations use). Accounts are
     * loaded before the transaction, so it resolves to these locked,
     * up-to-date instances.
     */
    private fun <T : Transaction> lockTransaction(
        id: Long,
        repository: TransactionTypeRepository<T>,
        fromAccountId: Long? = null,
        toAccountId: Long? = null,
    ): T {
        accountRepository.lockByTransactionId(id, fromAccountId, toAccountId)
        return repository.findLockedById(id).orElseThrow {
            ResourceNotFoundException("Transaction $id not found")
        }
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
