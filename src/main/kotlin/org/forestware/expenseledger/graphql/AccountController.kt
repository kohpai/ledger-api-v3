package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.AccountRepository
import org.forestware.expenseledger.domain.transaction.AccountDeletion
import org.springframework.data.domain.Slice
import org.springframework.data.repository.findByIdOrNull
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.graphql.data.query.ScrollSubrange
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional

@Controller
class AccountController(
    private val accountRepository: AccountRepository,
    private val accountDeletion: AccountDeletion,
) {

    @QueryMapping
    @Transactional(readOnly = true)
    fun accounts(
        subrange: ScrollSubrange,
        @Argument first: Int,
        @Argument sort: List<OrderInput>?,
    ): Slice<Account> =
        accountRepository.findAll(
            subrange.toPageable(
                first,
                sort?.toSort() ?: defaultSort,
            ),
        )

    @QueryMapping
    @Transactional(readOnly = true)
    fun account(@Argument id: Long): Account? =
        accountRepository.findByIdOrNull(id)

    @MutationMapping
    @Transactional
    fun createAccount(
        @Argument name: String,
        @Argument balance: MoneyInput,
    ): Account =
        accountRepository.save(Account(name, balance.toMoney()))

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
        accountDeletion.delete(id)
        return id
    }
}
