package org.forestware.expenseledger.config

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
class RlsAspect(private val entityManager: EntityManager) {

    @Before(
        "@annotation(org.springframework.transaction.annotation.Transactional) || " +
            "@within(org.springframework.transaction.annotation.Transactional)",
    )
    fun setRlsUserId() {
        val auth = SecurityContextHolder.getContext().authentication
        // Expects a custom JWT claim "app_user_id" containing the app_user.id value.
        // Configure your identity provider to include this claim in the token.
        val userId = (auth.principal as Jwt).getClaimAsString("app_user_id")
            ?: throw IllegalStateException("Missing 'app_user_id' claim in JWT")
        entityManager
            .createNativeQuery("SET LOCAL app.current_user_id = :userId")
            .setParameter("userId", userId)
            .executeUpdate()
    }
}
