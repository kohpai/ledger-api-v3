package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.config.ControllerTest
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.graphql.execution.ErrorType
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@ControllerTest
class TransactionControllerFilterTest(
    @Autowired prototypeTester: HttpGraphQlTester,
    @Autowired private val accountService: AccountService,
    @Autowired private val transactionService: TransactionService,
    @Autowired private val categoryService: CategoryService,
) : WithMockJwt(prototypeTester) {
    @MockitoBean
    override val jwtDecoder: JwtDecoder = Mockito.mock(JwtDecoder::class.java)

    private lateinit var tester: HttpGraphQlTester

    private lateinit var fromAccount: Account
    private lateinit var toAccount: Account

    @BeforeEach
    fun setUp() {
        tester = createTester()
        tester.initializeUser()
        fromAccount =
            tester.createAccount(Account("From", Money(1000.0, Currency.USD)))
        toAccount =
            tester.createAccount(Account("To", Money(1000.0, Currency.USD)))
        tester.setupTransactions(fromAccount.id!!, toAccount.id!!)
    }

    @AfterEach
    fun teardown() {
        SecurityContextHolder.getContext().authentication = authentication
        transactionService.deleteAll()
        accountService.deleteAll()
        categoryService.deleteAll()
    }

    @Test
    fun transactions_noFilter_returnsAllResults() {
        val txs = tester.documentName("getTransactions")
            .variable("first", 20)
            .execute()
            .path("transactions.edges[*].node")
            .entityList(Map::class.java)
            .get()
        assertEquals(10, txs.size)
    }

    @Test
    fun transactions_pagination_returnsPagedResults() {
        // First 5
        val response1 = tester.documentName("getTransactions")
            .variable("first", 5)
            .execute()

        val txs1 = response1.path("transactions.edges[*].node")
            .entityList(Map::class.java)
            .get()
        assertEquals(5, txs1.size)

        val pageInfo = response1.path(
            "transactions.pageInfo",
        ).entity(Map::class.java).get()
        assertTrue(pageInfo["hasNextPage"] as Boolean)
        val endCursor = pageInfo["endCursor"] as String

        // Next 5
        val txs2 = tester.documentName("getTransactions")
            .variable("first", 5)
            .variable("after", endCursor)
            .execute()
            .path("transactions.edges[*].node")
            .entityList(Map::class.java)
            .get()
        assertEquals(5, txs2.size)
    }

    @Test
    fun transactions_filterByType_returnsTransactions() {
        val types = listOf("EXPENSE", "INCOME", "TRANSFER")
        val expectedCounts = mapOf(
            "EXPENSE" to 3,
            "INCOME" to 3,
            "TRANSFER" to 4,
        )

        for (type in types) {
            val txs = tester.documentName("getTransactions")
                .variable("first", 10)
                .variable("filter", mapOf("type" to type))
                .execute()
                .path("transactions.edges[*].node")
                .entityList(Map::class.java)
                .get()
            assertEquals(
                expectedCounts[type],
                txs.size,
                "Count mismatch for type $type",
            )
        }
    }

    @Test
    fun transactions_filterByCategory_returnsTransactions() {
        val category = tester.createCategory("Bizarre")
        // Create one transaction with this category
        tester.withdraw(fromAccount.id!!, 10.0, "USD", category.id!!)

        val txs = tester.documentName("getTransactions")
            .variable("first", 10)
            .variable("filter", mapOf("categoryId" to category.id!!))
            .execute()
            .path("transactions.edges[*].node")
            .entityList(Map::class.java)
            .get()

        assertEquals(1, txs.size)
    }

    @Test
    fun transactions_toDateInPast_returnsNoTransactions() {
        val pastDate = OffsetDateTime.now(
            ZoneOffset.UTC,
        ).minusDays(1).toString()
        val txs = tester.documentName("getTransactions")
            .variable("first", 10)
            .variable("filter", mapOf("toDate" to pastDate))
            .execute()
            .path("transactions.edges[*].node")
            .entityList(Map::class.java)
            .get()
        assertEquals(0, txs.size)
    }

    @Test
    fun transactions_fromDateInFuture_returnsNoTransactions() {
        val futureDate = OffsetDateTime.now(
            ZoneOffset.UTC,
        ).plusDays(1).toString()
        val txs = tester.documentName("getTransactions")
            .variable("first", 10)
            .variable("filter", mapOf("fromDate" to futureDate))
            .execute()
            .path("transactions.edges[*].node")
            .entityList(Map::class.java)
            .get()
        assertEquals(0, txs.size)
    }

    @Test
    fun transactions_filterByAccount_returnsTransactions() {
        // fromAccount is involved in 3 expenses and 4 transfers (as source)
        // total 7 transactions
        val txs = tester.documentName("getTransactions")
            .variable("first", 10)
            .variable("filter", mapOf("accountId" to fromAccount.id!!))
            .execute()
            .path("transactions.edges[*].node")
            .entityList(Map::class.java)
            .get()
        assertEquals(7, txs.size)
    }

    @Test
    fun transactions_withSort_returnsSortedResults() {
        val txs = tester.documentName("getTransactions")
            .variable("first", 10)
            .variable(
                "sort",
                listOf(
                    mapOf(
                        "property" to "occurredAt",
                        "direction" to "DESC",
                    ),
                ),
            )
            .execute()
            .path("transactions.edges[*].node")
            .entityList(Map::class.java)
            .get()
        assertEquals(10, txs.size)
        // Check if sorted (assuming IDs are increasing and occurredAt is also increasing)
        val ids = txs.map { it["id"].toString().toLong() }
        assertEquals(ids.sortedDescending(), ids)
    }

    @Test
    fun transactions_requestTooMany_returnsError() {
        tester.documentName("getTransactions")
            .variable("first", 51)
            .execute()
            .errors()
            .satisfy { errors ->
                assertTrue(errors.isNotEmpty())
                val error = errors.first()
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    error.extensions["classification"],
                )
            }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -1])
    fun transactions_requestTooFew_returnsError(first: Int) {
        tester
            .documentName("getTransactions")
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
    fun transactions_fromDateAfterToDate_returnsError() {
        val now = OffsetDateTime.now(ZoneOffset.UTC)
        val fromDate = now.plusDays(2).toString()
        val toDate = now.toString()
        tester.documentName("getTransactions")
            .variable("first", 10)
            .variable(
                "filter",
                mapOf(
                    "fromDate" to fromDate,
                    "toDate" to toDate,
                ),
            )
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
                    ErrorCode.TRANSACTION_FILTER_INVALID_DATE_RANGE.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun transactions_invalidFromDate_returnsError() {
        tester.documentName("getTransactions")
            .variable("first", 10)
            .variable("filter", mapOf("fromDate" to "yesterday"))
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
                    ErrorCode.INVALID_DATE_TIME.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun transactions_filterByDateRange_validRange_returnsTransactions() {
        // Transactions are created in setUp() which happens just before each test.
        // We use a range that covers the current date to ensure transactions are included.
        val now = OffsetDateTime.now(ZoneOffset.UTC)
        val fromDate = now.minusDays(1).toString()
        val toDate = now.plusDays(1).toString()
        val txs = tester.documentName("getTransactions")
            .variable("first", 20)
            .variable(
                "filter",
                mapOf(
                    "fromDate" to fromDate,
                    "toDate" to toDate,
                ),
            )
            .execute()
            .path("transactions.edges[*].node")
            .entityList(Map::class.java)
            .get()
        assertEquals(10, txs.size)
    }
}
