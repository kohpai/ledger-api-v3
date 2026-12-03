package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.config.ControllerTest
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.CategoryType
import org.forestware.expenseledger.domain.transaction.Transaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.graphql.execution.ErrorType
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.graphql.test.tester.entity
import org.springframework.graphql.test.tester.entityList
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@ControllerTest
class CategoryControllerTest(
    @Autowired prototypeTester: HttpGraphQlTester,
    @Autowired private val categoryService: CategoryService,
    @Autowired private val accountService: AccountService,
    @Autowired private val transactionService: TransactionService,
) : WithMockJwt(prototypeTester) {
    @MockitoBean
    override val jwtDecoder: JwtDecoder = Mockito.mock(JwtDecoder::class.java)

    private lateinit var tester: HttpGraphQlTester

    @BeforeEach
    fun setUp() {
        tester = createTester()
        tester.initializeUser()
        SecurityContextHolder.getContext().authentication = authentication
        categoryService.deleteAll()
    }

    @AfterEach
    fun teardown() {
        SecurityContextHolder.getContext().authentication = authentication
        transactionService.deleteAll()
        accountService.deleteAll()
        categoryService.deleteAll()
    }

    @Test
    fun createCategory_correctInput_createsCategory() {
        val name = "Food"
        val createdCategory = tester.createCategory(name)

        assertNotNull(createdCategory.id)
        assertEquals(name, createdCategory.name)
        assertEquals(CategoryType.ANY, createdCategory.type)
    }

    @Test
    fun createCategory_type_createsCategoryWithType() {
        val created = tester.createCategory("Food", CategoryType.EXPENSE)

        assertEquals(CategoryType.EXPENSE, created.type)
        tester
            .documentName("getCategory")
            .variable("id", created.id!!)
            .execute()
            .path("category.type")
            .entity<CategoryType>()
            .isEqualTo(CategoryType.EXPENSE)
    }

    @Test
    fun createCategory_takenName_returnsNameTaken() {
        tester.createCategory("Food")

        tester
            .documentName("createCategory")
            .variable("name", "Food")
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.NAME_TAKEN.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun patchCategory_takenName_returnsNameTaken() {
        tester.createCategory("Taken")
        val category = tester.createCategory("Bizarre")

        tester
            .patch("patchCategory", category.id!!, "name" to "Taken")
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.NAME_TAKEN.name,
                    extensions["code"],
                )
            }

        tester
            .documentName("getCategory")
            .variable("id", category.id!!)
            .execute()
            .path("category.name")
            .entity<String>()
            .isEqualTo("Bizarre")
    }

    @Test
    fun createCategory_nameDifferingInCase_returnsNameTaken() {
        tester.createCategory("Food")

        tester
            .documentName("createCategory")
            .variable("name", "fOOD")
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.NAME_TAKEN.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun patchCategory_nameDifferingInCase_returnsNameTaken() {
        tester.createCategory("Taken")
        val category = tester.createCategory("Bizarre")

        tester
            .patch("patchCategory", category.id!!, "name" to "TAKEN")
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.NAME_TAKEN.name,
                    extensions["code"],
                )
            }

        tester
            .documentName("getCategory")
            .variable("id", category.id!!)
            .execute()
            .path("category.name")
            .entity<String>()
            .isEqualTo("Bizarre")
    }

    @Test
    fun patchCategory_ownNameRecased_renamesCategory() {
        val category = tester.createCategory("bizarre")

        tester
            .patch("patchCategory", category.id!!, "name" to "Bizarre")
            .path("patchCategory.name")
            .entity<String>()
            .isEqualTo("Bizarre")
    }

    @Test
    fun createCategory_paddedName_createsTrimmed() {
        tester
            .documentName("createCategory")
            .variable("name", "  Bizarre ")
            .execute()
            .path("createCategory.name")
            .entity<String>()
            .isEqualTo("Bizarre")
    }

    @Test
    fun createCategory_paddedTakenName_returnsNameTaken() {
        tester.createCategory("Bizarre")

        tester
            .documentName("createCategory")
            .variable("name", " Bizarre ")
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.NAME_TAKEN.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun createCategory_blankName_returnsBlankName() {
        tester
            .documentName("createCategory")
            .variable("name", "   ")
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.BLANK_NAME.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun patchCategory_blankName_returnsBlankName() {
        val category = tester.createCategory("Bizarre")

        tester
            .patch("patchCategory", category.id!!, "name" to "  ")
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.BLANK_NAME.name,
                    extensions["code"],
                )
            }

        tester
            .documentName("getCategory")
            .variable("id", category.id!!)
            .execute()
            .path("category.name")
            .entity<String>()
            .isEqualTo("Bizarre")
    }

    @Test
    fun category_existingId_returnsCategory() {
        val expected = tester.createCategory("Bizarre")

        tester
            .documentName("getCategory")
            .variable("id", expected.id)
            .execute()
            .path("category")
            .entity<Category>()
            .satisfies { actual ->
                assertEquals(expected.id, actual.id)
                assertEquals(expected.name, actual.name)
            }
    }

    @Test
    fun patchCategory_name_renamesCategory() {
        val category = tester.createCategory("Bizarre")

        tester
            .patch("patchCategory", category.id!!, "name" to "Odd")
            .path("patchCategory.name")
            .entity<String>()
            .isEqualTo("Odd")

        tester
            .documentName("getCategory")
            .variable("id", category.id!!)
            .execute()
            .path("category.name")
            .entity<String>()
            .isEqualTo("Odd")
    }

    @Test
    fun patchCategory_other_returnsCategoryProtected() {
        val other = tester.createCategory("Other")

        tester
            .patch("patchCategory", other.id!!, "name" to "Misc")
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.CATEGORY_PROTECTED.name,
                    extensions["code"],
                )
            }

        tester
            .documentName("getCategory")
            .variable("id", other.id!!)
            .execute()
            .path("category.name")
            .entity<String>()
            .isEqualTo("Other")
    }

    @Test
    fun patchCategory_type_retypesCategory() {
        val category = tester.createCategory("Bizarre")

        tester
            .patch("patchCategory", category.id!!, "type" to "INCOME")
            .path("patchCategory")
            .entity<Category>()
            .satisfies { actual ->
                assertEquals("Bizarre", actual.name)
                assertEquals(CategoryType.INCOME, actual.type)
            }

        tester
            .documentName("getCategory")
            .variable("id", category.id!!)
            .execute()
            .path("category.type")
            .entity<CategoryType>()
            .isEqualTo(CategoryType.INCOME)
    }

    @Test
    fun patchCategory_name_typeKept() {
        val category = tester.createCategory("Bizarre", CategoryType.EXPENSE)

        tester
            .patch("patchCategory", category.id!!, "name" to "Odd")
            .path("patchCategory.type")
            .entity<CategoryType>()
            .isEqualTo(CategoryType.EXPENSE)
    }

    @Test
    fun patchCategory_typeOfOther_returnsCategoryProtected() {
        val other = tester.createCategory("Other")

        tester
            .patch("patchCategory", other.id!!, "type" to "EXPENSE")
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.CATEGORY_PROTECTED.name,
                    extensions["code"],
                )
            }

        tester
            .documentName("getCategory")
            .variable("id", other.id!!)
            .execute()
            .path("category.type")
            .entity<CategoryType>()
            .isEqualTo(CategoryType.ANY)
    }

    @Test
    fun patchCategory_nonExistingId_returnsResourceNotFound() {
        tester
            .patch("patchCategory", 9999L, "name" to "Odd")
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.NOT_FOUND.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.RESOURCE_NOT_FOUND.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun deleteCategory_existingId_deletesCategory() {
        tester.createCategory("Other")
        val category = tester.createCategory("Bizarre")
        val categoryId = category.id!!

        tester
            .documentName("deleteCategory")
            .variable("id", categoryId)
            .execute()
            .path("deleteCategory")
            .entity<Long>()
            .isEqualTo(categoryId)

        tester
            .documentName("getCategory")
            .variable("id", categoryId)
            .execute()
            .path("category")
            .valueIsNull()
    }

    @Test
    fun deleteCategory_withExpense_expenseMovedToOther() {
        val other = tester.createCategory("Other")
        val category = tester.createCategory("Bizarre")
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )
        val expense = tester.withdraw(
            account.id!!,
            100.0,
            "USD",
            category.id,
            "Lunch",
            occurredAt = OCCURRED_AT,
        )

        tester.deleteCategory(category.id!!)

        tester.assertMovedToOther(expense, other, "Lunch")
        assertEquals(
            Money(900, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun deleteCategory_withIncome_incomeMovedToOther() {
        val other = tester.createCategory("Other")
        val category = tester.createCategory("Bizarre")
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )
        val income = tester.deposit(
            account.id!!,
            100.0,
            "USD",
            category.id,
            "Salary",
            occurredAt = OCCURRED_AT,
        )

        tester.deleteCategory(category.id!!)

        tester.assertMovedToOther(income, other, "Salary")
        assertEquals(
            Money(1100, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun deleteCategory_withTransfer_transferMovedToOther() {
        val other = tester.createCategory("Other")
        val category = tester.createCategory("Bizarre")
        val from = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val to = tester.createAccount(Account("To", Money(0, Currency.USD)))
        val transfer = tester.transfer(
            from.id!!,
            to.id!!,
            100.0,
            "USD",
            categoryId = category.id,
            description = "Savings",
            occurredAt = OCCURRED_AT,
        )

        tester.deleteCategory(category.id!!)

        tester.assertMovedToOther(transfer, other, "Savings")
        assertEquals(
            Money(900, Currency.USD),
            tester.getAccount(from.id!!).balance,
        )
        assertEquals(
            Money(100, Currency.USD),
            tester.getAccount(to.id!!).balance,
        )
    }

    @Test
    fun deleteCategory_other_returnsCategoryProtected() {
        val other = tester.createCategory("Other")

        tester
            .documentName("deleteCategory")
            .variable("id", other.id!!)
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.CATEGORY_PROTECTED.name,
                    extensions["code"],
                )
            }

        tester
            .documentName("getCategory")
            .variable("id", other.id!!)
            .execute()
            .path("category.name")
            .entity<String>()
            .isEqualTo("Other")
    }

    @Test
    fun categories_noArgs_returnsAllCategories() {
        tester.createCategory("Category 1")
        tester.createCategory("Category 2")

        tester
            .documentName("getCategories")
            .variable("first", 10)
            .execute()
            .path("categories.edges[*].node")
            .entityList<Category>()
            .hasSize(2)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -1])
    fun categories_requestTooFew_returnsError(first: Int) {
        tester
            .documentName("getCategories")
            .variable("first", first)
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.TOO_FEW_ROWS.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun categories_pagination_returnsPaginatedResults() {
        tester.createCategory("Category 1")
        tester.createCategory("Category 2")
        tester.createCategory("Category 3")

        // First page
        val firstPage = tester
            .documentName("getCategories")
            .variable("first", 2)
            .execute()

        firstPage.path("categories.edges[*].node")
            .entityList<Category>()
            .hasSize(2)

        firstPage.path("categories.pageInfo.hasNextPage")
            .entity<Boolean>()
            .isEqualTo(true)

        val endCursor = firstPage.path("categories.pageInfo.endCursor")
            .entity<String>()
            .get()

        // Second page
        val categories = tester
            .documentName("getCategories")
            .variable("first", 2)
            .variable("after", endCursor)
            .execute()
            .path("categories.edges[*].node")
            .entityList<Category>()
            .get()

        assertEquals(1, categories.size)
        assertEquals("Category 3", categories[0].name)
    }

    @Test
    fun categories_sorting_returnsSortedResults() {
        tester.createCategory("C Category")
        tester.createCategory("A Category")
        tester.createCategory("B Category")

        val categories = tester
            .documentName("getCategories")
            .variable("first", 10)
            .variable(
                "sort",
                listOf(mapOf("property" to "name", "direction" to "ASC")),
            )
            .execute()
            .path("categories.edges[*].node")
            .entityList<Category>()
            .get()

        assertEquals("A Category", categories[0].name)
        assertEquals("B Category", categories[1].name)
        assertEquals("C Category", categories[2].name)
    }

    @Test
    fun deleteCategory_nonExistingId_throwsException() {
        val nonExistingId = 9999L

        tester
            .documentName("deleteCategory")
            .variable("id", nonExistingId)
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.NOT_FOUND.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.RESOURCE_NOT_FOUND.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun category_nonExistingId_returnsNull() {
        val nonExistingId = 9999L

        tester
            .documentName("getCategory")
            .variable("id", nonExistingId)
            .execute()
            .path("category")
            .valueIsNull()
    }

    private fun HttpGraphQlTester.deleteCategory(id: Long) =
        this.documentName("deleteCategory")
            .variable("id", id)
            .execute()
            .path("deleteCategory")
            .entity<Long>()
            .isEqualTo(id)

    /** Asserts [tx] now has category [other] and its other fields kept. */
    private fun HttpGraphQlTester.assertMovedToOther(
        tx: Transaction,
        other: Category,
        description: String,
    ) {
        val response = this.documentName("getTransaction")
            .variable("id", tx.id!!)
            .execute()
        response.path("transaction.category.id").entity<Long>()
            .isEqualTo(other.id!!)
        response.path("transaction.amount").entity<Money>()
            .isEqualTo(tx.amount)
        response.path("transaction.description").entity<String>()
            .isEqualTo(description)
        response.path("transaction.occurredAt").entity<String>()
            .isEqualTo(OCCURRED_AT)
    }

    companion object {
        /** After the opening balance checks, so it moves the balances. */
        private const val OCCURRED_AT = "2099-01-02T03:04:05Z"
    }
}
