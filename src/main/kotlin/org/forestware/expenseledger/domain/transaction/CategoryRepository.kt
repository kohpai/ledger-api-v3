package org.forestware.expenseledger.domain.transaction

import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional

interface CategoryRepository : JpaRepository<Category, Long> {
    fun findCategoryByName(name: String): Optional<Category>

    /** The user's "Other" category, which every initialised user has. */
    fun findOther(): Category =
        findCategoryByName(DefaultCategories.OTHER.name).orElseThrow {
            DefaultCategoryNotFoundException()
        }
}

class DefaultCategoryNotFoundException :
    RuntimeException("Default category Other not found")
