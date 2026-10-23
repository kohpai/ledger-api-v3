package org.forestware.expenseledger.domain.transaction

import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import kotlin.test.Test
import kotlin.test.assertEquals

class CategoryTest {
    @Test
    fun requireDeletable_none_exceptionThrown() {
        assertThrows<ProtectedCategoryException> {
            Category("None").requireDeletable()
        }
    }

    @Test
    fun requireDeletable_otherCategory_noException() {
        assertDoesNotThrow { Category("Food").requireDeletable() }
    }

    @Test
    fun rename_none_exceptionThrown() {
        val none = Category("None")

        assertThrows<ProtectedCategoryException> { none.rename("Other") }
        assertEquals("None", none.name)
    }

    @Test
    fun rename_otherCategory_nameChanged() {
        val category = Category("Food")

        category.rename("Meals")
        assertEquals("Meals", category.name)
    }

    @Test
    fun constructor_noType_typeAny() {
        assertEquals(CategoryType.ANY, Category("Food").type)
    }

    @Test
    fun retype_none_exceptionThrown() {
        val none = Category("None")

        assertThrows<ProtectedCategoryException> {
            none.retype(CategoryType.EXPENSE)
        }
        assertEquals(CategoryType.ANY, none.type)
    }

    @Test
    fun retype_otherCategory_typeChanged() {
        val category = Category("Food")

        category.retype(CategoryType.EXPENSE)
        assertEquals(CategoryType.EXPENSE, category.type)
    }

    @Test
    fun defaultCategories_iterated_typedByUse() {
        assertEquals(
            mapOf(
                "Food" to CategoryType.EXPENSE,
                "Transport" to CategoryType.EXPENSE,
                "Groceries" to CategoryType.EXPENSE,
                "Bills" to CategoryType.EXPENSE,
                "Entertainment" to CategoryType.EXPENSE,
                "Salary" to CategoryType.INCOME,
                "None" to CategoryType.ANY,
            ),
            DefaultCategories.associate { it.name to it.type },
        )
    }
}
