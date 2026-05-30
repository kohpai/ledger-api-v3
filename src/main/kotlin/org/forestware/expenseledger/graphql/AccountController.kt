package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Money
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

@Controller
class AccountController(private val accountRepository: AccountRepository) {

    @QueryMapping
    @Transactional(readOnly = true)
    fun accounts(): List<Account> =
        accountRepository.findAll()

    @QueryMapping
    @Transactional(readOnly = true)
    fun account(@Argument id: Long): Account? =
        accountRepository.findById(id).orElse(null)

    @MutationMapping
    @Transactional
    fun createAccount(
        @Argument name: String,
        @Argument balance: MoneyInput,
    ): Account =
        accountRepository.save(Account(name, Money(BigDecimal.valueOf(balance.amount), balance.currency)))
}
