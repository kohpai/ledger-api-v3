package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.TestcontainersConfiguration
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import org.junit.jupiter.api.BeforeEach
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.graphql.test.autoconfigure.tester.AutoConfigureHttpGraphQlTester
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.core.io.ClassPathResource
import org.springframework.graphql.support.ResourceDocumentSource
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.graphql.test.tester.entity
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
        val accountName = "Checking Account"
        val balance = Money(1000, Currency.USD)

        val document =
            $$"""
                    mutation CreateAccount($name: String!, $amount: Float!, $currency: Currency!) {
                        createAccount(name: $name, balance: { amount: $amount, currency: $currency }) {
                            name
                            balance {
                                amount
                                currency
                            }
                        }
                    }
            """.trimIndent()

        // When & Then
        graphQlTester
            .documentName("createAccount")
            .variable("name", accountName)
            .variable("amount", balance.amount.toDouble())
            .variable("currency", balance.currency)
            .execute()
            .path("createAccount")
            .entity<Account>()
            .satisfies { account ->
                assertEquals(accountName, account.name)
                assertEquals(balance, account.balance)
                assertNotNull(account.id)
            }
    }
}
