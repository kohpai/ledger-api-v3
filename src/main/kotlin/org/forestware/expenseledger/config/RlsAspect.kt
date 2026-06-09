package org.forestware.expenseledger.config

import jakarta.persistence.EntityManager
import org.aspectj.lang.annotation.Aspect
import org.aspectj.lang.annotation.Before
import org.forestware.expenseledger.graphql.AppUser
import org.forestware.expenseledger.graphql.AppUserRepository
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
) {

    @Before(
        "@annotation(org.springframework.transaction.annotation.Transactional) || " +
            "@within(org.springframework.transaction.annotation.Transactional)",
    )
    fun setRlsUserId() {
        val auth = SecurityContextHolder.getContext().authentication
        val principal = auth?.principal
        if (principal == null || principal !is Jwt) {
            throw IllegalStateException("Authentication or principal is null or not JWT")
        }

        val providerUserid = principal.getClaimAsString("sub")
            ?: throw IllegalStateException("JWT's claim 'sub' is null")
        val appUser = getOrCreateAppUser(providerUserid)

        entityManager
            .createNativeQuery("SET LOCAL app.current_user_id = ${appUser.id}")
            .executeUpdate()
    }

    private fun getOrCreateAppUser(providerUserid: String): AppUser =
        appUserRepository.findAppUserByProviderUserId(providerUserid)
            ?: appUserRepository.save(AppUser(providerUserid))
}
