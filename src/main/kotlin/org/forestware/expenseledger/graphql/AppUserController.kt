package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.application.AppUserRepository
import org.forestware.expenseledger.application.getSubjectFromAuthUser
import org.forestware.expenseledger.domain.transaction.CategoryRepository
import org.forestware.expenseledger.domain.transaction.DefaultCategories
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional

@Controller
class AppUserController(
    private val appUserRepository: AppUserRepository,
    private val categoryRepository: CategoryRepository,
) {
    @MutationMapping
    @Transactional
    fun initializeUser(): Boolean {
        val subject = getSubjectFromAuthUser()
        val appUser = appUserRepository.findAppUserByProviderUserId(subject)
            ?: throw ResourceNotFoundException("User is not yet created.")

        if (appUser.isInitialized) {
            return true
        }

        DefaultCategories.forEach { categoryRepository.save(it) }
        appUser.isInitialized = true
        appUserRepository.save(appUser)

        return true
    }
}
