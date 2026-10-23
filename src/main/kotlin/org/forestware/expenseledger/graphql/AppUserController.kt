package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.application.AppUserRepository
import org.forestware.expenseledger.application.getSubjectFromAuthUser
import org.forestware.expenseledger.domain.AccountRepository
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.DefaultAccounts
import org.forestware.expenseledger.domain.transaction.CategoryRepository
import org.forestware.expenseledger.domain.transaction.DefaultCategories
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional

@Controller
class AppUserController(
    private val appUserRepository: AppUserRepository,
    private val categoryRepository: CategoryRepository,
    private val accountRepository: AccountRepository,
) {
    @MutationMapping
    @Transactional
    fun initializeUser(@Argument currency: Currency): Boolean {
        val subject = getSubjectFromAuthUser()
        val appUser = appUserRepository.findAppUserByProviderUserId(subject)
            ?: throw ResourceNotFoundException("User is not yet created.")

        if (appUser.isInitialized) {
            return true
        }

        DefaultCategories.forEach { categoryRepository.save(it) }
        accountRepository.saveAll(DefaultAccounts.of(currency))
        appUser.isInitialized = true

        return true
    }
}
