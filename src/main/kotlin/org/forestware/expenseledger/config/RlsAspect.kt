package org.forestware.expenseledger.config

import jakarta.persistence.EntityManager
import org.aspectj.lang.annotation.Aspect
import org.aspectj.lang.annotation.Before
import org.forestware.expenseledger.domain.transaction.DefaultCategories
import org.forestware.expenseledger.graphql.CategoryRepository
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.stereotype.Component

@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
class RlsAspect(
    private val entityManager: EntityManager,
    private val appUserRepository: AppUserRepository,
    private val categoryRepository: CategoryRepository,
) {

    @Before(
        "@annotation(org.springframework.transaction.annotation.Transactional) || " +
            "@within(org.springframework.transaction.annotation.Transactional)",
    )
    fun setRlsUserId() {
        val auth = SecurityContextHolder.getContext().authentication
        val principal = auth?.principal
        if (principal == null || principal !is Jwt) {
            throw IllegalStateException(
                "Authentication or principal is null or not JWT",
            )
        }

        val providerUserid = principal.getClaimAsString("sub")
            ?: throw IllegalStateException("JWT's claim 'sub' is null")
        val (appUser, isNewUser) = getOrCreateAppUser(providerUserid)

        entityManager
            .createNativeQuery("SET LOCAL app.current_user_id = ${appUser.id}")
            .executeUpdate()

        if (isNewUser) {
            DefaultCategories.forEach { categoryRepository.save(it) }
        }
    }

    private fun getOrCreateAppUser(
        providerUserid: String,
    ): Pair<AppUser, Boolean> {
        val existingUser =
            appUserRepository.findAppUserByProviderUserId(providerUserid)
        if (existingUser != null) {
            return Pair(existingUser, false)
        }

        return Pair(appUserRepository.save(AppUser(providerUserid)), true)
    }
}
