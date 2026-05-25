package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.transaction.Category
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller

@Controller
class CategoryController(private val categoryRepository: CategoryRepository) {

    @QueryMapping
    fun categories(): List<Category> =
        categoryRepository.findAll()

    @QueryMapping
    fun category(@Argument id: Long): Category? =
        categoryRepository.findById(id).orElse(null)

    @MutationMapping
    fun createCategory(@Argument name: String): Category =
        categoryRepository.save(Category(name))
}
