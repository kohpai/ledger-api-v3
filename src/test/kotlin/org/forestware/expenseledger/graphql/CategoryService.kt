package org.forestware.expenseledger.graphql

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CategoryService(private val categoryRepository: CategoryRepository) {
    @Transactional
    fun deleteAll() {
        categoryRepository.deleteAll()
    }
}
