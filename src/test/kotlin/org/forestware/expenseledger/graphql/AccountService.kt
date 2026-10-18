package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.AccountRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AccountService(private val accountRepository: AccountRepository) {
    @Transactional
    fun deleteAll() {
        accountRepository.deleteAll()
    }
}
