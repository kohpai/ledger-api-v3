package org.forestware.expenseledger.domain.transaction

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import org.forestware.expenseledger.domain.toName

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

    var name: String = name.toName()
        protected set

    @Enumerated(EnumType.STRING)
    var type: CategoryType = type
        protected set

    /** Renames this category. "Other" can't be: it is found by name. */
    fun rename(name: String) {
        requireNotOther("renamed")
        this.name = name.toName()
    }

    /** Retypes this category. "Other" can't be: it suits every type. */
    fun retype(type: CategoryType) {
        requireNotOther("retyped")
        this.type = type
    }

    /**
     * Throws if this category can't be deleted. "Other" can't: it is where
     * uncategorised transactions, and those of deleted categories, go.
     */
    fun requireDeletable() {
        requireNotOther("deleted")
    }

    private fun requireNotOther(action: String) {
        if (name == DefaultCategories.OTHER.name) {
            throw ProtectedCategoryException(name, action)
        }
    }

    override fun toString(): String =
        "Category(id=$id, name='$name', type=$type)"
}

class ProtectedCategoryException(name: String, action: String) :
    RuntimeException("Category $name can't be $action")

object DefaultCategories : Iterable<Category> {
    private const val OTHER_NAME = "Other"

    val OTHER = Category(OTHER_NAME)

    private val types = listOf(
        "Food" to CategoryType.EXPENSE,
        "Transport" to CategoryType.EXPENSE,
        "Groceries" to CategoryType.EXPENSE,
        "Bills" to CategoryType.EXPENSE,
        "Entertainment" to CategoryType.EXPENSE,
        "Salary" to CategoryType.INCOME,
        OTHER_NAME to CategoryType.ANY,
    )

    val size get() = types.size

    override fun iterator(): Iterator<Category> =
        types.map { (name, type) -> Category(name, type) }.iterator()
}
