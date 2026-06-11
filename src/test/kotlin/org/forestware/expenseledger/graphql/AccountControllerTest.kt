package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.TestcontainersConfiguration
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.graphql.test.autoconfigure.tester.AutoConfigureHttpGraphQlTester
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.core.io.ClassPathResource
import org.springframework.graphql.execution.ErrorType
import org.springframework.graphql.support.ResourceDocumentSource
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.graphql.test.tester.entity
import org.springframework.graphql.test.tester.entityList
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureHttpGraphQlTester
@Import(TestcontainersConfiguration::class)
class AccountControllerTest(
    @Autowired
    private val prototypeTester: HttpGraphQlTester,
    @Autowired
    private val accountRepository: AccountRepository,
) {
    @MockitoBean
    private val jwtDecoder = Mockito.mock(JwtDecoder::class.java)

    @BeforeEach
    fun setupJwtDecoder() {
        val jwt = Jwt
            .withTokenValue("mock-token")
            .header("alg", "RS256")
            .subject("test-user-id")
            .claim("sub", "test-user-id")
            .build()
        Mockito.`when`(jwtDecoder.decode(anyString())).thenReturn(jwt)
    }

    @AfterEach
    fun cleanup() {
        accountRepository.deleteAll()
    }

    private val graphQlTester = prototypeTester
        .mutate()
        .webTestClient { client ->
            client.defaultHeaders { headers ->
                headers.setBearerAuth("mock-token")
            }
            client.responseTimeout(Duration.ofMinutes(5))
        }
        .documentSource(
            ResourceDocumentSource(
                listOf(
                    ClassPathResource("graphql-test/mutations/"),
                    ClassPathResource("graphql-test/queries/"),
                ),
                ResourceDocumentSource.FILE_EXTENSIONS,
            ),
        )
        .build()

    @Test
    fun createAccount_correctInput_createsAccount() {
        val account = Account("Account A", Money(1000, Currency.USD))
        val createdAccount = createAccount(account)

        assertNotNull(createdAccount.id)
        assertEquals(account.name, createdAccount.name)
        assertEquals(account.balance, createdAccount.balance)
    }

    @Test
    fun getAccount_existingId_returnsAccount() {
        val expected =
            createAccount(Account("Account B", Money(150, Currency.THB)))

        graphQlTester
            .documentName("getAccount")
            .variable("id", expected.id)
            .execute()
            .path("account")
            .entity<Account>()
            .satisfies { actual ->
                assertEquals(expected, actual)
            }
    }


    @Test
    fun deleteAccount_existingId_deletesAccount() {
        val account =
            createAccount(Account("Account to Delete", Money(50, Currency.EUR)))
        val accountId = account.id!!

        graphQlTester
            .documentName("deleteAccount")
            .variable("id", accountId)
            .execute()
            .path("deleteAccount")
            .entity<Long>()
            .isEqualTo(accountId)

        graphQlTester
            .documentName("getAccount")
            .variable("id", accountId)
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
    fun accounts_noArgs_returnsAllAccounts() {
        createAccount(Account("Account 1", Money(100, Currency.USD)))
        createAccount(Account("Account 2", Money(200, Currency.USD)))

        graphQlTester
            .documentName("getAccounts")
            .variable("first", 10)
            .variable(
                "sort",
                listOf(mapOf("property" to "id", "direction" to "ASC")),
            )
            .execute()
            .path("accounts.edges[*].node")
            .entityList<Account>()
            .hasSize(2)
    }

    @Test
    fun accounts_pagination_returnsPaginatedResults() {
        createAccount(Account("Account 1", Money(100, Currency.USD)))
        createAccount(Account("Account 2", Money(200, Currency.USD)))
        createAccount(Account("Account 3", Money(300, Currency.USD)))

        // First page
        val firstPage = graphQlTester
            .documentName("getAccounts")
            .variable("first", 2)
            .variable(
                "sort",
                listOf(mapOf("property" to "id", "direction" to "ASC")),
            )
            .execute()

        firstPage.path("accounts.edges[*].node")
            .entityList<Account>()
            .hasSize(2)

        firstPage.path("accounts.pageInfo.hasNextPage")
            .entity<Boolean>()
            .isEqualTo(true)

        val endCursor = firstPage.path("accounts.pageInfo.endCursor")
            .entity<String>()
            .get()

        // Second page
        val accounts = graphQlTester
            .documentName("getAccounts")
            .variable("first", 2)
            .variable("after", endCursor)
            .variable(
                "sort",
                listOf(mapOf("property" to "id", "direction" to "ASC")),
            )
            .execute()
            .path("accounts.edges[*].node")
            .entityList<Account>()
            .get()

        assertEquals(1, accounts.size)
        assertEquals("Account 3", accounts[0].name)
    }

    @Test
    fun accounts_sorting_returnsSortedResults() {
        createAccount(Account("C Account", Money(100, Currency.USD)))
        createAccount(Account("A Account", Money(200, Currency.USD)))
        createAccount(Account("B Account", Money(300, Currency.USD)))

        val accounts = graphQlTester
            .documentName("getAccounts")
            .variable("first", 10)
            .variable(
                "sort",
                listOf(mapOf("property" to "name", "direction" to "ASC")),
            )
            .execute()
            .path("accounts.edges[*].node")
            .entityList<Account>()
            .get()

        assertEquals("A Account", accounts[0].name)
        assertEquals("B Account", accounts[1].name)
        assertEquals("C Account", accounts[2].name)
    }

    @Test
    fun deleteAccount_nonExistingId_throwsException() {
        val nonExistingId = 9999L

        graphQlTester
            .documentName("deleteAccount")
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
    fun getAccount_nonExistingId_throwsException() {
        val nonExistingId = 9999L

        graphQlTester
            .documentName("getAccount")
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

    private fun createAccount(account: Account): Account {
        val (amount, currency) = account.balance

        return graphQlTester
            .documentName("createAccount")
            .variable("name", account.name)
            .variable("amount", amount)
            .variable("currency", currency)
            .execute()
            .path("createAccount")
            .entity<Account>()
            .get()
    }
}
