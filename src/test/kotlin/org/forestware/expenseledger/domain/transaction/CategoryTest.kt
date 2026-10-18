package org.forestware.expenseledger.domain.transaction

import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import kotlin.test.Test

class CategoryTest {
    @Test
    fun requireDeletable_none_exceptionThrown() {
        assertThrows<UndeletableCategoryException> {
            Category("None").requireDeletable()
        }
    }

    @Test
    fun requireDeletable_otherCategory_noException() {
        assertDoesNotThrow { Category("Food").requireDeletable() }
    }
}
