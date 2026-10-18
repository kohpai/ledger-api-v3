package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.config.ControllerTest
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.graphql.execution.ErrorType
import org.springframework.graphql.test.tester.GraphQlTester
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.test.context.bean.override.mockito.MockitoBean
import kotlin.test.Test
import kotlin.test.assertEquals

@ControllerTest
class TransactionAccessControlTest(
    @Autowired prototypeTester: HttpGraphQlTester,
    @Autowired private val accountService: AccountService,
    @Autowired private val transactionService: TransactionService,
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
        tester1.initializeUser()
        authentication1 = authentication
        tester2 = createTester()
        tester2.initializeUser()
        authentication2 = authentication
    }

    @AfterEach
    fun teardown() {
        listOf(authentication1, authentication2).forEach {
            SecurityContextHolder.getContext().authentication = it
            transactionService.deleteAll()
            accountService.deleteAll()
            categoryService.deleteAll()
        }
    }

    @Test
    fun patchExpense_otherUsersTransaction_returnsNotFound() {
        val account1 = tester1.createAccount(
            Account("Account User 1", Money(1000, Currency.USD)),
        )
        val expense1 = tester1.withdraw(account1.id!!, 100.0, "USD")

        tester2
            .patch("patchExpense", expense1.id!!, "amount" to money(1, "USD"))
            .assertNotFound()

        assertEquals(
            Money(900, Currency.USD),
            tester1.getAccount(account1.id!!).balance,
        )
    }

    @Test
    fun patchExpense_otherUsersCategory_returnsNotFound() {
        val category1 = tester1.createCategory("Category User 1")
        val account2 = tester2.createAccount(
            Account("Account User 2", Money(1000, Currency.USD)),
        )
        val expense2 = tester2.withdraw(account2.id!!, 100.0, "USD")

        tester2
            .patch("patchExpense", expense2.id!!, "categoryId" to category1.id)
            .assertNotFound()
    }

    @Test
    fun patchExpense_otherUsersAccount_returnsNotFound() {
        val account1 = tester1.createAccount(
            Account("Account User 1", Money(1000, Currency.USD)),
        )
        val account2 = tester2.createAccount(
            Account("Account User 2", Money(1000, Currency.USD)),
        )
        val expense2 = tester2.withdraw(account2.id!!, 100.0, "USD")

        tester2
            .patch(
                "patchExpense",
                expense2.id!!,
                "fromAccountId" to account1.id,
            )
            .assertNotFound()

        assertEquals(
            Money(1000, Currency.USD),
            tester1.getAccount(account1.id!!).balance,
        )
    }

    private fun GraphQlTester.Response.assertNotFound() {
        this.errors().satisfy { errors ->
            assertEquals(1, errors.size)
            val extensions = errors.first().extensions
            assertEquals(ErrorType.NOT_FOUND.name, extensions["classification"])
            assertEquals(ErrorCode.RESOURCE_NOT_FOUND.name, extensions["code"])
        }
    }
}
