package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.TestcontainersConfiguration
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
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
class AccountAccessControlTest(
    @Autowired private val prototypeTester: HttpGraphQlTester,
    @Autowired private val accountService: AccountService,
) : WithMockJwt(prototypeTester) {
    @MockitoBean
    override val jwtDecoder: JwtDecoder = Mockito.mock(JwtDecoder::class.java)

    private lateinit var tester1: HttpGraphQlTester
    private lateinit var tester2: HttpGraphQlTester

    private val jwtSubject1 = "user-1"
    private val jwtSubject2 = "user-2"
    private val authentication1 =
        JwtAuthenticationToken(createJwt(jwtSubject1))
    private val authentication2 =
        JwtAuthenticationToken(createJwt(jwtSubject2))

    @BeforeEach
    fun setup() {
        tester1 = createTester("user-1")
        tester2 = createTester("user-2")
    }

    @AfterEach
    fun teardown() {
        SecurityContextHolder.getContext().authentication = authentication1
        accountService.deleteAll()
        SecurityContextHolder.getContext().authentication = authentication2
        accountService.deleteAll()
    }

    @Test
    fun account_2Users_usersSeeOnlyOwnAccount() {
        val account1 = tester1.createAccount(
            Account(
                name = "Account User 1",
                _balance = Money(100, Currency.USD),
            ),
        )
        val account2 = tester2.createAccount(
            Account(
                name = "Account User 2",
                _balance = Money(200, Currency.USD),
            ),
        )

        // User 1 should be able to get their own account by ID
        val fetchedAccount1 = tester1.getAccount(account1.id!!)
        assertEquals(account1, fetchedAccount1)

        tester1
            .documentName("getAccount")
            .variable("id", account2.id)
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
    fun accounts_2Users_usersSeeOnlyOwnAccounts() {
        tester1.createAccount(
            Account(
                name = "Account User 1",
                _balance = Money(100, Currency.USD),
            ),
        )
        val account2 = tester2.createAccount(
            Account(
                name = "Account User 2",
                _balance = Money(200, Currency.USD),
            ),
        )

        val user2Accounts = tester2.listAccounts()
        assertEquals(1, user2Accounts.size)
        assertEquals(account2.id, user2Accounts[0].id)
        assertEquals("Account User 2", user2Accounts[0].name)
    }

    @Test
    fun deleteAccount_2Users_usersDeleteOnlyOwnAccount() {
        val account1 = tester1.createAccount(
            Account(
                name = "Account User 1",
                _balance = Money(100, Currency.USD),
            ),
        )
        tester2.createAccount(
            Account(
                name = "Account User 2",
                _balance = Money(200, Currency.USD),
            ),
        )

        val deleteAccount1ByTester2 = tester2
            .documentName("deleteAccount")
            .variable("id", account1.id)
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

        assertEquals(1, tester1.listAccounts().size)

        // User 1 deletes their own account
        tester1
            .documentName("deleteAccount")
            .variable("id", account1.id)
            .execute()
            .path("deleteAccount")
            .entity<Long>()
            .isEqualTo(account1.id!!)

        // User 1 should have no accounts now
        assertEquals(0, tester1.listAccounts().size)
        // User 2 should still have their account
        assertEquals(1, tester2.listAccounts().size)
    }

    private fun HttpGraphQlTester.listAccounts(): List<Account> =
        this
            .documentName("getAccounts")
            .variable("first", 10)
            .variable(
                "sort",
                listOf(mapOf("property" to "id", "direction" to "ASC")),
            )
            .execute()
            .path("accounts.edges[*].node")
            .entityList<Account>()
            .get()

    private fun HttpGraphQlTester.getAccount(id: Long): Account =
        this
            .documentName("getAccount")
            .variable("id", id)
            .execute()
            .path("account")
            .entity<Account>()
            .get()
}
