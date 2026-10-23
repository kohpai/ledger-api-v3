package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.CategoryRepository
import org.forestware.expenseledger.domain.transaction.CategoryType
import org.forestware.expenseledger.domain.transaction.DefaultCategories
import org.forestware.expenseledger.domain.transaction.TransactionRepository
import org.springframework.data.domain.Slice
import org.springframework.data.repository.findByIdOrNull
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.graphql.data.query.ScrollSubrange
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional

@Controller
class CategoryController(
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
) {

    @QueryMapping
    @Transactional(readOnly = true)
    fun categories(
        subrange: ScrollSubrange,
        @Argument first: Int,
        @Argument sort: List<OrderInput>?,
    ): Slice<Category> =
        categoryRepository.findAll(
            subrange.toPageable(
                first,
                sort?.toSort() ?: defaultSort,
            ),
        )

    @QueryMapping
    @Transactional(readOnly = true)
    fun category(@Argument id: Long): Category? =
        categoryRepository.findByIdOrNull(id)

    @MutationMapping
    @Transactional
    fun createCategory(
        @Argument name: String,
        @Argument type: CategoryType?,
    ): Category =
        categoryRepository.save(Category(name, type ?: CategoryType.ANY))

    @MutationMapping
    @Transactional
    fun patchCategory(
        @Argument id: Long,
        @Argument name: String?,
        @Argument type: CategoryType?,
    ): Category {
        val category = categoryRepository.findById(id).orElseThrow {
            ResourceNotFoundException("Category $id not found")
        }
        name?.let { category.rename(it) }
        type?.let { category.retype(it) }
        return category
    }

    @MutationMapping
    @Transactional
    fun deleteCategory(@Argument id: Long): Long {
        val category = categoryRepository.findById(id).orElseThrow {
            ResourceNotFoundException("Category $id not found")
        }
        category.requireDeletable()

        val none = categoryRepository
            .findCategoryByName(DefaultCategories.OTHER.name).orElseThrow {
                DefaultCategoryNotFoundException(
                    "Default category Other not found",
                )
            }
        transactionRepository.findLockedByCategoryOrderById(category)
            .forEach { it.recategorize(none) }
        categoryRepository.delete(category)
        return id
    }
}
