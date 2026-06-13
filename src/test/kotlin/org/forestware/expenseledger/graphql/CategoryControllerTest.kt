package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.TestcontainersConfiguration
import org.forestware.expenseledger.domain.transaction.Category
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.graphql.test.autoconfigure.tester.AutoConfigureHttpGraphQlTester
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.graphql.execution.ErrorType
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.graphql.test.tester.entity
import org.springframework.graphql.test.tester.entityList
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureHttpGraphQlTester
@Import(TestcontainersConfiguration::class)
@ActiveProfiles("test")
class CategoryControllerTest(
    @Autowired prototypeTester: HttpGraphQlTester,
    @Autowired private val categoryService: CategoryService,
) : WithMockJwt(prototypeTester) {
    @MockitoBean
    override val jwtDecoder: JwtDecoder = Mockito.mock(JwtDecoder::class.java)

    private val jwtSubject = "test-user-id"
    private lateinit var tester: HttpGraphQlTester
    private val authentication =
        JwtAuthenticationToken(createJwt(jwtSubject))

    @BeforeEach
    fun setUp() {
        tester = createTester(jwtSubject)
    }

    @AfterEach
    fun teardown() {
        SecurityContextHolder.getContext().authentication = authentication
        categoryService.deleteAll()
    }

    @Test
    fun createCategory_correctInput_createsCategory() {
        val name = "Food"
        val createdCategory = tester.createCategory(name)

        assertNotNull(createdCategory.id)
        assertEquals(name, createdCategory.name)
    }

    @Test
    fun category_existingId_returnsCategory() {
        val expected = tester.createCategory("Transport")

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
    fun deleteCategory_existingId_deletesCategory() {
        val category = tester.createCategory("Shopping")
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
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                assertEquals(
                    ErrorCode.RESOURCE_NOT_FOUND.name,
                    errors.first().extensions["code"],
                )
            }
    }

    @Test
    fun categories_noArgs_returnsAllCategories() {
        tester.createCategory("Category 1")
        tester.createCategory("Category 2")

        tester
            .documentName("getCategories")
            .variable("first", 10)
            .variable(
                "sort",
                listOf(mapOf("property" to "id", "direction" to "ASC")),
            )
            .execute()
            .path("categories.edges[*].node")
            .entityList<Category>()
            .hasSize(2)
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
            .variable(
                "sort",
                listOf(mapOf("property" to "id", "direction" to "ASC")),
            )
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
            .variable(
                "sort",
                listOf(mapOf("property" to "id", "direction" to "ASC")),
            )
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
    fun category_nonExistingId_throwsException() {
        val nonExistingId = 9999L

        tester
            .documentName("getCategory")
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
}
