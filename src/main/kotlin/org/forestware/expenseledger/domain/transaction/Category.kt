package org.forestware.expenseledger.domain.transaction

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id

@Entity
class Category(name: String) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty("id")
    val id: Long? = null

    var name: String = name
        protected set

    /** Renames this category. "None" can't be: it is found by name. */
    fun rename(name: String) {
        requireNotNone("renamed")
        this.name = name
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
        "Category(id=$id, name='$name')"
}

class ProtectedCategoryException(name: String, action: String) :
    RuntimeException("Category $name can't be $action")

object DefaultCategories : Iterable<Category> {
    private const val NONE_NAME = "None"

    val NONE = Category(NONE_NAME)

    private val names = listOf(
        "Food",
        "Transport",
        "Groceries",
        "Bills",
        "Entertainment",
        "Salary",
        NONE_NAME,
    )

    val size get() = names.size

    override fun iterator(): Iterator<Category> =
        names.map { Category(it) }.iterator()
}
