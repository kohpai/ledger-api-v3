package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.config.ControllerTest
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.DefaultAccounts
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
class DefaultAccountsTest(
    @Autowired prototypeTester: HttpGraphQlTester,
    @Autowired private val accountService: AccountService,
) : WithMockJwt(prototypeTester) {
    @MockitoBean
    override val jwtDecoder: JwtDecoder = Mockito.mock(JwtDecoder::class.java)

    private lateinit var tester: HttpGraphQlTester

    @BeforeEach
    fun setUp() {
        tester = createTester()
    }

    @AfterEach
    fun teardown() {
        SecurityContextHolder.getContext().authentication = authentication
        accountService.deleteAll()
    }

    private fun getAccounts(): List<Account> =
        tester
            .documentName("getAccounts")
            .variable("first", 2 * DefaultAccounts.size)
            .execute()
            .path("accounts.edges[*].node")
            .entityList<Account>()
            .get()

    @Test
    fun initializeUser_currency_createsDefaultAccountsInIt() {
        tester.initializeUser(Currency.EUR)

        assertEquals(
            DefaultAccounts.of(Currency.EUR).map { it.name to it.balance },
            getAccounts().map { it.name to it.balance },
        )
    }

    @Test
    fun initializeUser_noCurrency_createsDefaultAccountsInThb() {
        tester.initializeUser()

        assertEquals(
            DefaultAccounts.of(Currency.THB).map { it.name to it.balance },
            getAccounts().map { it.name to it.balance },
        )
    }

    @Test
    fun initializeUser_twice_defaultAccountsCreatedOnce() {
        tester.initializeUser()
        tester.initializeUser(Currency.EUR)
            .path("initializeUser")
            .entity<Boolean>()
            .isEqualTo(true)

        assertEquals(
            DefaultAccounts.of(Currency.THB).map { it.name to it.balance },
            getAccounts().map { it.name to it.balance },
        )
    }
}
