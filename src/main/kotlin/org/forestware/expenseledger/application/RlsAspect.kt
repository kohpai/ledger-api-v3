package org.forestware.expenseledger.application

import jakarta.persistence.EntityManager
import org.aspectj.lang.annotation.Aspect
import org.aspectj.lang.annotation.Before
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
        val subject = getSubjectFromAuthUser()
        val appUser = getAppUser(subject) ?: return

        entityManager
            .createNativeQuery("SET LOCAL app.current_user_id = ${appUser.id}")
            .executeUpdate()
    }

    fun getAppUser(subject: String): AppUser? =
        appUserRepository.findAppUserByProviderUserId(subject)
}

fun getSubjectFromAuthUser(): String {
    val auth = SecurityContextHolder.getContext().authentication
    val principal = auth?.principal
    if (principal == null || principal !is Jwt) {
        throw IllegalStateException(
            "Authentication or principal is null or not JWT",
        )
    }

    val subject = principal.getClaimAsString("sub")
        ?: throw IllegalStateException("JWT's claim 'sub' is null")

    return subject
}
