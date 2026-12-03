package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.AccountRepository
import org.forestware.expenseledger.domain.BalanceCheck
import org.forestware.expenseledger.domain.BalanceCheckRepository
import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.domain.ReconciledBalanceCheck
import org.forestware.expenseledger.domain.toDomain
import org.forestware.expenseledger.domain.toMoney
import org.forestware.expenseledger.domain.transaction.AccountDeletion
import org.springframework.data.domain.Slice
import org.springframework.data.repository.findByIdOrNull
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.BatchMapping
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.graphql.data.method.annotation.SchemaMapping
import org.springframework.graphql.data.query.ScrollSubrange
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional

@Controller
class AccountController(
    private val accountRepository: AccountRepository,
    private val accountDeletion: AccountDeletion,
    private val balanceCheckRepository: BalanceCheckRepository,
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

    /** Derived from the latest balance check and the transactions after. */
    @BatchMapping(typeName = "Account", field = "balance")
    @Transactional(readOnly = true)
    fun balance(accounts: List<Account>): List<Money> {
        val balances = balanceCheckRepository
            .findBalances(accounts.map { it.id!! })
            .associate { it.accountId to it.toMoney() }
        return accounts.map { balances.getValue(it.id!!) }
    }

    @SchemaMapping(typeName = "Account", field = "balanceChecks")
    @Transactional(readOnly = true)
    fun balanceChecks(
        account: Account,
        subrange: ScrollSubrange,
        @Argument first: Int,
    ): Slice<ReconciledBalanceCheck> =
        balanceCheckRepository
            .findReconciled(account.id!!, subrange.toPageable(first))
            .map { it.toDomain() }

    /** Opens the account with a balance check of [balance]. */
    @MutationMapping
    @Transactional
    fun createAccount(
        @Argument name: String,
        @Argument balance: MoneyInput,
    ): Account {
        val account = accountRepository.save(Account(name, balance.toMoney()))
        balanceCheckRepository.save(BalanceCheck(account, balance.toMoney()))
        return account
    }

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
        name?.let { account.name = it }
        balance?.let {
            account.correctBalance(it.toMoney())
            balanceCheckRepository.save(BalanceCheck(account, it.toMoney()))
        }
        return account
    }

    @MutationMapping
    @Transactional
    fun deleteAccount(@Argument id: Long): Long {
        accountDeletion.delete(id)
        return id
    }
}
