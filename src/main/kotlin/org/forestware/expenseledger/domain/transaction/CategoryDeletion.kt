package org.forestware.expenseledger.domain.transaction

import org.springframework.stereotype.Service

/**
 * Deletes a category, moving its transactions to "Other" (C3). "Other"
 * itself can't be deleted.
 */
@Service
class CategoryDeletion(
    private val categories: CategoryRepository,
    private val transactions: TransactionRepository,
) {
    fun delete(category: Category) {
        category.requireDeletable()

        val other = categories.findOther()
        transactions.findLockedByCategoryOrderById(category)
            .forEach { it.category = other }
        categories.delete(category)
    }
}
