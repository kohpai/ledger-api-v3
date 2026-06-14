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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureHttpGraphQlTester
@Import(TestcontainersConfiguration::class)
@ActiveProfiles("test")
class CategoryAccessControlTest(
    @Autowired prototypeTester: HttpGraphQlTester,
    @Autowired private val categoryService: CategoryService,
) : WithMockJwt(prototypeTester) {
    @MockitoBean
    override val jwtDecoder: JwtDecoder = Mockito.mock(JwtDecoder::class.java)

    private lateinit var tester1: HttpGraphQlTester
    private lateinit var tester2: HttpGraphQlTester

    private lateinit var authentication1: JwtAuthenticationToken
    private lateinit var authentication2: JwtAuthenticationToken

    @BeforeEach
    fun setup() {
        tester1 = createTester()
        authentication1 = authentication
        tester2 = createTester()
        authentication2 = authentication

        // Delete default categories
        SecurityContextHolder.getContext().authentication = authentication1
        categoryService.deleteAll()
        SecurityContextHolder.getContext().authentication = authentication2
        categoryService.deleteAll()
    }

    @AfterEach
    fun teardown() {
        SecurityContextHolder.getContext().authentication = authentication1
        categoryService.deleteAll()
        SecurityContextHolder.getContext().authentication = authentication2
        categoryService.deleteAll()
    }

    @Test
    fun category_2Users_usersSeeOnlyOwnCategory() {
        val category1 = tester1.createCategory("Category User 1")
        val category2 = tester2.createCategory("Category User 2")

        // User 1 should be able to get their own category by ID
        val fetchedCategory1 = tester1.getCategory(category1.id!!)
        assertEquals(category1.id, fetchedCategory1.id)
        assertEquals(category1.name, fetchedCategory1.name)

        tester1
            .documentName("getCategory")
            .variable("id", category2.id)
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
    fun categories_2Users_usersSeeOnlyOwnCategories() {
        tester1.createCategory("Category User 1")
        val category2 = tester2.createCategory("Category User 2")

        val user2Categories = tester2.listCategories()
        assertEquals(1, user2Categories.size)
        assertEquals(category2.id, user2Categories[0].id)
        assertEquals("Category User 2", user2Categories[0].name)
    }

    @Test
    fun deleteCategory_2Users_usersDeleteOnlyOwnCategory() {
        val category1 = tester1.createCategory("Category User 1")
        tester2.createCategory("Category User 2")

        tester2
            .documentName("deleteCategory")
            .variable("id", category1.id)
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

        assertEquals(1, tester1.listCategories().size)

        // User 1 deletes their own category
        tester1
            .documentName("deleteCategory")
            .variable("id", category1.id)
            .execute()
            .path("deleteCategory")
            .entity<Long>()
            .isEqualTo(category1.id!!)

        // User 1 should have no categories now
        assertEquals(0, tester1.listCategories().size)
        // User 2 should still have their category
        assertEquals(1, tester2.listCategories().size)
    }

    private fun HttpGraphQlTester.listCategories(): List<Category> =
        this
            .documentName("getCategories")
            .variable("first", 10)
            .variable(
                "sort",
                listOf(mapOf("property" to "id", "direction" to "ASC")),
            )
            .execute()
            .path("categories.edges[*].node")
            .entityList<Category>()
            .get()

    private fun HttpGraphQlTester.getCategory(id: Long): Category =
        this
            .documentName("getCategory")
            .variable("id", id)
            .execute()
            .path("category")
            .entity<Category>()
            .get()
}
