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
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import kotlin.test.Test
import kotlin.test.assertEquals

@ControllerTest
class UninitializedUserTest(
    @Autowired prototypeTester: HttpGraphQlTester,
    @Autowired private val accountService: AccountService,
    @Autowired private val transactionService: TransactionService,
    @Autowired private val categoryService: CategoryService,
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
        transactionService.deleteAll()
        accountService.deleteAll()
        categoryService.deleteAll()
    }

    @Test
    fun withdraw_undefinedCategory_returnsError() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )

        tester.documentName("withdraw")
            .variable("fromAccountId", account.id!!)
            .variable("amount", 100.0)
            .variable("currency", "USD")
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.INTERNAL_ERROR.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.CATEGORY_DEFAULTS_NOT_FOUND.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun deposit_undefinedCategory_returnsError() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.USD)),
        )

        tester.documentName("deposit")
            .variable("toAccountId", account.id!!)
            .variable("amount", 200.0)
            .variable("currency", "USD")
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.INTERNAL_ERROR.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.CATEGORY_DEFAULTS_NOT_FOUND.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun transfer_undefinedCategory_returnsError() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )

        tester.documentName("transfer")
            .variable("fromAccountId", fromAccount.id!!)
            .variable("toAccountID", toAccount.id!!)
            .variable("amount", 300.0)
            .variable("currency", "USD")
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.INTERNAL_ERROR.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.CATEGORY_DEFAULTS_NOT_FOUND.name,
                    extensions["code"],
                )
            }
    }
}
