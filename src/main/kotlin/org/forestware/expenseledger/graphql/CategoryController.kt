package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.transaction.Category
import org.springframework.data.domain.Slice
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.graphql.data.query.ScrollSubrange
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional

@Controller
class CategoryController(private val categoryRepository: CategoryRepository) {

    @QueryMapping
    @Transactional(readOnly = true)
    fun categories(
        subrange: ScrollSubrange,
        @Argument sort: List<OrderInput>? = null,
    ): Slice<Category> =
        categoryRepository.findAll(
            subrange.toPageable(
                sort?.toSort() ?: defaultSort,
            ),
        )

    @QueryMapping
    @Transactional(readOnly = true)
    fun category(@Argument id: Long): Category =
        categoryRepository.findById(id).orElseThrow {
            ResourceNotFoundException("Category $id not found")
        }

    @MutationMapping
    @Transactional
    fun createCategory(@Argument name: String): Category =
        categoryRepository.save(Category(name))

    @MutationMapping
    @Transactional
    fun deleteCategory(@Argument id: Long): Long {
        if (!categoryRepository.existsById(id)) {
            throw ResourceNotFoundException("Category $id not found")
        }

        categoryRepository.deleteById(id)
        return id
    }
}
