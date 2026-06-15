package org.forestware.expenseledger.application

import org.springframework.data.jpa.repository.JpaRepository

interface AppUserRepository : JpaRepository<AppUser, Long> {
    fun existsByProviderUserId(providerUserId: String): Boolean
    fun findAppUserByProviderUserId(providerUserId: String): AppUser?
}
