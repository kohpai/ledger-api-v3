package org.forestware.expenseledger.domain.transaction

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id

@Entity
class Category(val name: String) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty("id")
    val id: Long? = null

    override fun toString(): String =
        "Category(id=$id, name='$name')"
}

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
