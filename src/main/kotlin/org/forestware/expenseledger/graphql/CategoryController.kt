package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.transaction.Category
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional

@Controller
class CategoryController(private val categoryRepository: CategoryRepository) {

    @QueryMapping
    @Transactional(readOnly = true)
    fun categories(): List<Category> =
        categoryRepository.findAll()

    @QueryMapping
    @Transactional(readOnly = true)
    fun category(@Argument id: Long): Category? =
        categoryRepository.findById(id).orElse(null)

    @MutationMapping
    @Transactional
    fun createCategory(@Argument name: String): Category =
        categoryRepository.save(Category(name))
}
