package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.AccountRepository
import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.domain.transaction.TransactionRepository
import org.springframework.data.domain.Slice
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.graphql.data.query.ScrollSubrange
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

@Controller
class AccountController(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
) {

    @QueryMapping
    @Transactional(readOnly = true)
    fun accounts(
        subrange: ScrollSubrange,
        @Argument sort: List<OrderInput>?,
    ): Slice<Account> =
        accountRepository.findAll(
            subrange.toPageable(
                sort?.toSort() ?: defaultSort,
            ),
        )

    @QueryMapping
    @Transactional(readOnly = true)
    fun account(@Argument id: Long): Account =
        accountRepository.findById(id).orElseThrow {
            ResourceNotFoundException("Account $id not found")
        }

    @MutationMapping
    @Transactional
    fun createAccount(
        @Argument name: String,
        @Argument balance: MoneyInput,
    ): Account =
        accountRepository.save(
            Account(
                name,
                Money(BigDecimal.valueOf(balance.amount), balance.currency),
            ),
        )

    @MutationMapping
    @Transactional
    fun patchAccount(
        @Argument id: Long,
        @Argument name: String?,
        @Argument balance: MoneyInput?,
    ): Account {
        val account = accountRepository.findLockedById(id).orElseThrow {
            ResourceNotFoundException("Account $id not found")
        }
        name?.let { account.rename(it) }
        balance?.let { account.correctBalance(it.toMoney()) }
        return account
    }

    @MutationMapping
    @Transactional
    fun deleteAccount(@Argument id: Long): Long {
        val account = transactionRepository.detachAccount(id)
        accountRepository.delete(account)
        return id
    }
}
