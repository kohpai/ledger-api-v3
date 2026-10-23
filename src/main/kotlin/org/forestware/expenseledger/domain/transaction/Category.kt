package org.forestware.expenseledger.domain.transaction

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id

/**
 * The transaction types a category suits. ANY suits every type. Only a
 * hint for pickers: a transaction's type is never checked against it.
 */
enum class CategoryType { ANY, EXPENSE, INCOME, TRANSFER }

@Entity
class Category(name: String, type: CategoryType = CategoryType.ANY) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty("id")
    val id: Long? = null

    var name: String = name
        protected set

    @Enumerated(EnumType.STRING)
    var type: CategoryType = type
        protected set

    /** Renames this category. "None" can't be: it is found by name. */
    fun rename(name: String) {
        requireNotNone("renamed")
        this.name = name
    }

    /** Retypes this category. "None" can't be: it suits every type. */
    fun retype(type: CategoryType) {
        requireNotNone("retyped")
        this.type = type
    }

    /**
     * Throws if this category can't be deleted. "None" can't: it is where
     * uncategorised transactions, and those of deleted categories, go.
     */
    fun requireDeletable() {
        requireNotNone("deleted")
    }

    private fun requireNotNone(action: String) {
        if (name == DefaultCategories.NONE.name) {
            throw ProtectedCategoryException(name, action)
        }
    }

    override fun toString(): String =
        "Category(id=$id, name='$name', type=$type)"
}

class ProtectedCategoryException(name: String, action: String) :
    RuntimeException("Category $name can't be $action")

object DefaultCategories : Iterable<Category> {
    private const val NONE_NAME = "None"

    val NONE = Category(NONE_NAME)

    private val types = listOf(
        "Food" to CategoryType.EXPENSE,
        "Transport" to CategoryType.EXPENSE,
        "Groceries" to CategoryType.EXPENSE,
        "Bills" to CategoryType.EXPENSE,
        "Entertainment" to CategoryType.EXPENSE,
        "Salary" to CategoryType.INCOME,
        NONE_NAME to CategoryType.ANY,
    )

    val size get() = types.size

    override fun iterator(): Iterator<Category> =
        types.map { (name, type) -> Category(name, type) }.iterator()
}
