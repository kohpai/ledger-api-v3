package org.forestware.expenseledger.domain.transaction

import org.forestware.expenseledger.domain.BlankNameException
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import kotlin.test.Test
import kotlin.test.assertEquals

class CategoryTest {
    @Test
    fun requireDeletable_other_exceptionThrown() {
        assertThrows<ProtectedCategoryException> {
            Category("Other").requireDeletable()
        }
    }

    @Test
    fun requireDeletable_customCategory_noException() {
        assertDoesNotThrow { Category("Food").requireDeletable() }
    }

    @Test
    fun rename_other_exceptionThrown() {
        val other = Category("Other")

        assertThrows<ProtectedCategoryException> { other.rename("Misc") }
        assertEquals("Other", other.name)
    }

    @Test
    fun rename_customCategory_nameChanged() {
        val category = Category("Food")

        category.rename("Meals")
        assertEquals("Meals", category.name)
    }

    @Test
    fun constructor_paddedName_nameTrimmed() {
        assertEquals("Food", Category("  Food ").name)
    }

    @Test
    fun constructor_blankName_exceptionThrown() {
        assertThrows<BlankNameException> { Category(" \t ") }
    }

    @Test
    fun rename_paddedName_nameChangedTrimmed() {
        val category = Category("Food")

        category.rename(" Meals  ")
        assertEquals("Meals", category.name)
    }

    @Test
    fun rename_blankName_exceptionThrown() {
        val category = Category("Food")

        assertThrows<BlankNameException> { category.rename("  ") }
        assertEquals("Food", category.name)
    }

    @Test
    fun constructor_noType_typeAny() {
        assertEquals(CategoryType.ANY, Category("Food").type)
    }

    @Test
    fun retype_other_exceptionThrown() {
        val other = Category("Other")

        assertThrows<ProtectedCategoryException> {
            other.retype(CategoryType.EXPENSE)
        }
        assertEquals(CategoryType.ANY, other.type)
    }

    @Test
    fun retype_customCategory_typeChanged() {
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
                "Other" to CategoryType.ANY,
            ),
            DefaultCategories.associate { it.name to it.type },
        )
    }
}
