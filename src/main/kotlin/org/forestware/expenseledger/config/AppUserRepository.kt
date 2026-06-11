package org.forestware.expenseledger.config

import org.springframework.data.jpa.repository.JpaRepository

interface AppUserRepository : JpaRepository<AppUser, Long> {
    fun findAppUserByProviderUserId(providerUserId: String): AppUser?
}
