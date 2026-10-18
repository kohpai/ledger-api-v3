package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Money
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
        // Rows before the account, as patches lock them (W1). Rows created
        // while waiting for the account lock are caught by the second pass.
        transactionRepository.lockByAccountId(id)
        val account = accountRepository.findLockedById(id).orElseThrow {
            ResourceNotFoundException("Account $id not found")
        }

        transactionRepository.lockByAccountId(id).forEach { tx ->
            val remaining = tx.withoutAccount(account)
            if (remaining == null) {
                transactionRepository.delete(tx)
            } else if (remaining !== tx) {
                transactionRepository.replace(tx, remaining)
            }
        }
        accountRepository.delete(account)
        return id
    }
}
