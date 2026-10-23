package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.config.ControllerTest
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.DefaultCategories
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.graphql.test.tester.entity
import org.springframework.graphql.test.tester.entityList
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import kotlin.test.Test
import kotlin.test.assertEquals

@ControllerTest
class DefaultCategoriesTest(
    @Autowired prototypeTester: HttpGraphQlTester,
    @Autowired private val categoryService: CategoryService,
) : WithMockJwt(prototypeTester) {
    @MockitoBean
    override val jwtDecoder: JwtDecoder = Mockito.mock(JwtDecoder::class.java)

    private lateinit var tester: HttpGraphQlTester

    @BeforeEach
    fun setUp() {
        tester = createTester()
        tester.initializeUser()
    }

    @AfterEach
    fun teardown() {
        SecurityContextHolder.getContext().authentication = authentication
        categoryService.deleteAll()
    }

    @Test
    fun createCategory_newUser_createDefaultCategories() {
        val name = "Bizarre"
        tester.createCategory(name)

        val categories = tester
            .documentName("getCategories")
            .variable("first", 10)
            .execute()
            .path("categories.edges[*].node")
            .entityList<Category>()
            .get()

        categories.slice(0..<DefaultCategories.size)
            .zip(DefaultCategories)
            .forEach { (category, default) ->
                assertEquals(default.name, category.name)
                assertEquals(default.type, category.type)
            }
        assertEquals(categories.last().name, name)
        assertEquals(categories.size, DefaultCategories.size + 1)
    }

    @Test
    fun initializeUser_twice_defaultCategoriesCreatedOnce() {
        tester.initializeUser()
            .path("initializeUser")
            .entity<Boolean>()
            .isEqualTo(true)

        val categories = tester
            .documentName("getCategories")
            .variable("first", 2 * DefaultCategories.size)
            .execute()
            .path("categories.edges[*].node")
            .entityList<Category>()
            .get()

        assertEquals(DefaultCategories.size, categories.size)
    }
}
