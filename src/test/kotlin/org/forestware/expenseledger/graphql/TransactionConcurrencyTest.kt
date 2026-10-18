package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.config.ControllerTest
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.graphql.test.tester.entity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals

@ControllerTest
class TransactionConcurrencyTest(
    @Autowired prototypeTester: HttpGraphQlTester,
    @Autowired private val accountService: AccountService,
    @Autowired private val transactionService: TransactionService,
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
        transactionService.deleteAll()
        accountService.deleteAll()
    }

    @Test
    fun patchExpense_concurrentWithWithdrawsAndUpdates_noLostUpdates() {
        val account = tester.createAccount(
            Account("Account", Money(10000, Currency.USD)),
        )
        val expense = tester.withdraw(account.id!!, 100.0, "USD")
        val rounds = 20

        val tasks = (1..rounds).flatMap { i ->
            listOf<Callable<Any>>(
                Callable { tester.withdraw(account.id!!, 1.0, "USD") },
                Callable {
                    tester
                        .patch(
                            "patchExpense",
                            expense.id!!,
                            "amount" to money(100 + i, "USD"),
                        )
                        .path("patchExpense.id")
                        .hasValue()
                },
            )
        }
        val pool = Executors.newFixedThreadPool(8)
        try {
            pool.invokeAll(tasks).forEach { it.get() }
        } finally {
            pool.shutdown()
        }

        val finalAmount = tester.documentName("getTransaction")
            .variable("id", expense.id!!)
            .execute()
            .path("transaction.amount")
            .entity<Money>()
            .get()
        val expected = Money(10000 - rounds, Currency.USD) - finalAmount
        assertEquals(expected, tester.getAccount(account.id!!).balance)
    }

    @Test
    fun patchExpense_concurrentAccountMoves_noLostUpdates() {
        val accounts = listOf("A", "B").map {
            tester.createAccount(Account(it, Money(10000, Currency.USD)))
        }
        val expenses = accounts.map { tester.withdraw(it.id!!, 100.0, "USD") }
        val rounds = 20

        val tasks = (1..rounds).flatMap { i ->
            expenses.mapIndexed { j, expense ->
                val target = accounts[(i + j) % 2]
                listOf<Callable<Any>>(
                    Callable { tester.withdraw(target.id!!, 1.0, "USD") },
                    Callable {
                        tester
                            .patch(
                                "patchExpense",
                                expense.id!!,
                                "fromAccountId" to target.id,
                            )
                            .path("patchExpense.id")
                            .hasValue()
                    },
                )
            }.flatten()
        }
        val pool = Executors.newFixedThreadPool(8)
        try {
            pool.invokeAll(tasks).forEach { it.get() }
        } finally {
            pool.shutdown()
        }

        val charged = expenses.groupingBy {
            tester.documentName("getTransaction")
                .variable("id", it.id!!)
                .execute()
                .path("transaction.from.id")
                .entity<Long>()
                .get()
        }.eachCount()
        accounts.forEach { account ->
            val expected = 10000 - rounds - 100 * (charged[account.id] ?: 0)
            assertEquals(
                Money(expected, Currency.USD),
                tester.getAccount(account.id!!).balance,
            )
        }
    }

    @Test
    fun patchAccount_renameConcurrentWithWithdraws_noLostUpdates() {
        val account = tester.createAccount(
            Account("Account", Money(10000, Currency.USD)),
        )
        val rounds = 20

        val tasks = (1..rounds).flatMap { i ->
            listOf<Callable<Any>>(
                Callable { tester.withdraw(account.id!!, 1.0, "USD") },
                Callable {
                    tester
                        .patch("patchAccount", account.id!!, "name" to "A$i")
                        .path("patchAccount.id")
                        .hasValue()
                },
            )
        }
        val pool = Executors.newFixedThreadPool(8)
        try {
            pool.invokeAll(tasks).forEach { it.get() }
        } finally {
            pool.shutdown()
        }

        assertEquals(
            Money(10000 - rounds, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }
}
