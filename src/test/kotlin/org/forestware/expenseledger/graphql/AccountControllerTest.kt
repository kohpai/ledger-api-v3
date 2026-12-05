package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.config.ControllerTest
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.DefaultAccounts
import org.forestware.expenseledger.domain.Money
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.graphql.execution.ErrorType
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.graphql.test.tester.entity
import org.springframework.graphql.test.tester.entityList
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@ControllerTest
class AccountControllerTest(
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
    fun createAccount_correctInput_createsAccount() {
        val account = Account("Account A", Money(1000, Currency.USD))
        val createdAccount = tester.createAccount(account)

        assertNotNull(createdAccount.id)
        assertEquals(account.name, createdAccount.name)
        assertEquals(account.balance, createdAccount.balance)
    }

    @Test
    fun createAccount_takenName_returnsNameTaken() {
        tester.createAccount(Account("Account", Money(1000, Currency.USD)))

        tester
            .documentName("createAccount")
            .variable("name", "Account")
            .variable("amount", 0)
            .variable("currency", "USD")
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
                    ErrorCode.NAME_TAKEN.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun patchAccount_takenName_returnsNameTaken() {
        tester.createAccount(Account("Taken", Money(1000, Currency.USD)))
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )

        tester
            .patch("patchAccount", account.id!!, "name" to "Taken")
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.NAME_TAKEN.name,
                    extensions["code"],
                )
            }
        assertEquals("Account", tester.getAccount(account.id!!).name)
    }

    @Test
    fun createAccount_nameDifferingInCase_returnsNameTaken() {
        tester.createAccount(Account("Wallet", Money(1000, Currency.USD)))

        tester
            .documentName("createAccount")
            .variable("name", "wALLET")
            .variable("amount", 0)
            .variable("currency", "USD")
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
                    ErrorCode.NAME_TAKEN.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun patchAccount_nameDifferingInCase_returnsNameTaken() {
        tester.createAccount(Account("Taken", Money(1000, Currency.USD)))
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )

        tester
            .patch("patchAccount", account.id!!, "name" to "TAKEN")
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.NAME_TAKEN.name,
                    extensions["code"],
                )
            }
        assertEquals("Account", tester.getAccount(account.id!!).name)
    }

    @Test
    fun patchAccount_ownNameRecased_renamesAccount() {
        val account = tester.createAccount(
            Account("wallet", Money(1000, Currency.USD)),
        )

        tester
            .patch("patchAccount", account.id!!, "name" to "Wallet")
            .path("patchAccount.name")
            .entity<String>()
            .isEqualTo("Wallet")
    }

    @Test
    fun createAccount_paddedName_createsTrimmed() {
        tester
            .documentName("createAccount")
            .variable("name", "  Wallet ")
            .variable("amount", 0)
            .variable("currency", "USD")
            .execute()
            .path("createAccount.name")
            .entity<String>()
            .isEqualTo("Wallet")
    }

    @Test
    fun createAccount_paddedTakenName_returnsNameTaken() {
        tester.createAccount(Account("Wallet", Money(1000, Currency.USD)))

        tester
            .documentName("createAccount")
            .variable("name", " Wallet ")
            .variable("amount", 0)
            .variable("currency", "USD")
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
                    ErrorCode.NAME_TAKEN.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun createAccount_blankName_returnsBlankName() {
        tester
            .documentName("createAccount")
            .variable("name", "   ")
            .variable("amount", 0)
            .variable("currency", "USD")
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
                    ErrorCode.BLANK_NAME.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun patchAccount_blankName_returnsBlankName() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )

        tester
            .patch("patchAccount", account.id!!, "name" to "  ")
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.BLANK_NAME.name,
                    extensions["code"],
                )
            }
        assertEquals("Account", tester.getAccount(account.id!!).name)
    }

    @Test
    fun account_existingId_returnsAccount() {
        val expected =
            tester.createAccount(Account("Account B", Money(150, Currency.THB)))

        tester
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
    fun patchAccount_name_renamesAccount() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )

        tester
            .patch("patchAccount", account.id!!, "name" to "Renamed")
            .path("patchAccount")
            .entity<Account>()
            .isEqualTo(
                tester.getAccount(account.id!!).also {
                    assertEquals("Renamed", it.name)
                    assertEquals(Money(1000, Currency.USD), it.balance)
                },
            )
    }

    @Test
    fun patchAccount_balance_correctsBalance() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )

        tester
            .patch(
                "patchAccount",
                account.id!!,
                "balance" to money(42, "USD"),
            )
            .path("patchAccount")
            .entity<Account>()
            .isEqualTo(
                tester.getAccount(account.id!!).also {
                    assertEquals("Account", it.name)
                    assertEquals(Money(42, Currency.USD), it.balance)
                },
            )
    }

    @Test
    fun balanceChecks_newAccount_openingCheckOnly() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )

        val checks = tester.getBalanceChecks(account.id!!)

        assertEquals(1, checks.size)
        assertEquals(Money(1000, Currency.USD), checks[0].balance)
        assertNull(checks[0].expected)
        assertNull(checks[0].adjustment)
    }

    @Test
    fun balanceChecks_patchedBalances_newestFirstWithAdjustments() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )
        tester.withdraw(account.id!!, 100.0, "USD")
        tester.checkBalance(account.id!!, money(850, "USD"))
        tester.checkBalance(account.id!!, money(850, "USD"))

        val checks = tester.getBalanceChecks(account.id!!)

        assertEquals(
            listOf(850, 850, 1000).map { Money(it, Currency.USD) },
            checks.map { it.balance },
        )
        assertEquals(
            listOf(Money(850, Currency.USD), Money(900, Currency.USD), null),
            checks.map { it.expected },
        )
        assertEquals(
            listOf(Money(0, Currency.USD), Money(-50, Currency.USD), null),
            checks.map { it.adjustment },
        )
        assertTrue(checks[0].at >= checks[1].at)
    }

    @Test
    fun balanceChecks_pagination_returnsPaginatedResults() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )
        tester.checkBalance(account.id!!, money(900, "USD"))
        tester.checkBalance(account.id!!, money(800, "USD"))

        val firstPage = tester
            .documentName("getBalanceChecks")
            .variable("id", account.id!!)
            .variable("first", 2)
            .execute()
        firstPage.path("account.balanceChecks.pageInfo.hasNextPage")
            .entity<Boolean>()
            .isEqualTo(true)
        val endCursor = firstPage
            .path("account.balanceChecks.pageInfo.endCursor")
            .entity<String>()
            .get()

        val secondPage = tester.getBalanceChecks(account.id!!, 2, endCursor)

        assertEquals(
            listOf(Money(1000, Currency.USD)),
            secondPage.map { it.balance },
        )
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 51])
    fun balanceChecks_rowLimitExceeded_returnsError(first: Int) {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )

        tester
            .documentName("getBalanceChecks")
            .variable("id", account.id!!)
            .variable("first", first)
            .execute()
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    errors.first().extensions["classification"],
                )
            }
    }

    @Test
    fun patchAccount_balanceInOtherCurrency_returnsCurrencyMismatch() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )

        tester
            .patch(
                "patchAccount",
                account.id!!,
                "name" to "Renamed",
                "balance" to money(42, "EUR"),
            )
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.CURRENCY_MISMATCH.name,
                    extensions["code"],
                )
            }
        assertEquals(account, tester.getAccount(account.id!!))
    }

    @Test
    fun createAccount_subMinorUnitBalance_returnsError() {
        tester
            .documentName("createAccount")
            .variable("name", "Account")
            .variable("amount", 0.005)
            .variable("currency", "THB")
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
                    ErrorCode.SUB_MINOR_UNIT_AMOUNT.name,
                    extensions["code"],
                )
            }
    }

    @Test
    fun patchAccount_subMinorUnitBalance_returnsErrorAndUnchanged() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.JPY)),
        )

        tester
            .patch(
                "patchAccount",
                account.id!!,
                "balance" to money(0.5, "JPY"),
            )
            .errors()
            .satisfy { errors ->
                assertEquals(1, errors.size)
                val extensions = errors.first().extensions
                assertEquals(
                    ErrorType.BAD_REQUEST.name,
                    extensions["classification"],
                )
                assertEquals(
                    ErrorCode.SUB_MINOR_UNIT_AMOUNT.name,
                    extensions["code"],
                )
            }
        assertEquals(account, tester.getAccount(account.id!!))
    }

    @Test
    fun patchAccount_nonExistingId_returnsResourceNotFound() {
        tester
            .patch("patchAccount", 9999L, "name" to "Renamed")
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
    fun deleteAccount_existingId_deletesAccount() {
        val account =
            tester.createAccount(
                Account("Account to Delete", Money(50, Currency.EUR)),
            )
        val accountId = account.id!!

        tester
            .documentName("deleteAccount")
            .variable("id", accountId)
            .execute()
            .path("deleteAccount")
            .entity<Long>()
            .isEqualTo(accountId)

        tester
            .documentName("getAccount")
            .variable("id", accountId)
            .execute()
            .path("account")
            .valueIsNull()
    }

    @Test
    fun deleteAccount_withExpense_expenseDeleted() {
        val account = tester.createAccount(
            Account("Deleted", Money(1000, Currency.USD)),
        )
        val expense = tester.withdraw(account.id!!, 100.0, "USD")

        tester.deleteAccount(account.id!!)

        tester.assertTransactionNotExist(expense.id!!)
    }

    @Test
    fun deleteAccount_withIncome_incomeDeleted() {
        val account = tester.createAccount(
            Account("Deleted", Money(1000, Currency.USD)),
        )
        val income = tester.deposit(account.id!!, 100.0, "USD")

        tester.deleteAccount(account.id!!)

        tester.assertTransactionNotExist(income.id!!)
    }

    @Test
    fun deleteAccount_transferToIt_expenseOnOtherAccount() {
        val other = tester.createAccount(
            Account("Other", Money(100, Currency.USD)),
        )
        val deleted = tester.createAccount(
            Account("Deleted", Money(0, Currency.THB)),
        )
        val transfer = tester.transfer(
            other.id!!,
            deleted.id!!,
            10.0,
            "USD",
            350.0,
            "THB",
            description = "Moving out",
            occurredAt = OCCURRED_AT,
        )

        tester.deleteAccount(deleted.id!!)

        val tx = tester.getTransaction(transfer.id!!)
        tx.path("transaction.__typename").entity<String>().isEqualTo("Expense")
        tx.path("transaction.amount").entity<Money>()
            .isEqualTo(Money(10, Currency.USD))
        tx.path("transaction.from.id").entity<Long>().isEqualTo(other.id!!)
        tx.path("transaction.description").entity<String>()
            .isEqualTo("Moving out")
        tx.path("transaction.occurredAt").entity<String>()
            .isEqualTo(OCCURRED_AT)
        assertEquals(
            Money(90, Currency.USD),
            tester.getAccount(other.id!!).balance,
        )
    }

    @Test
    fun deleteAccount_transferFromIt_incomeOnOtherAccount() {
        val deleted = tester.createAccount(
            Account("Deleted", Money(100, Currency.USD)),
        )
        val other = tester.createAccount(
            Account("Other", Money(0, Currency.THB)),
        )
        val transfer = tester.transfer(
            deleted.id!!,
            other.id!!,
            10.0,
            "USD",
            350.0,
            "THB",
            description = "Moving in",
            occurredAt = OCCURRED_AT,
        )

        tester.deleteAccount(deleted.id!!)

        val tx = tester.getTransaction(transfer.id!!)
        tx.path("transaction.__typename").entity<String>().isEqualTo("Income")
        tx.path("transaction.amount").entity<Money>()
            .isEqualTo(Money(350, Currency.THB))
        tx.path("transaction.to.id").entity<Long>().isEqualTo(other.id!!)
        tx.path("transaction.description").entity<String>()
            .isEqualTo("Moving in")
        tx.path("transaction.occurredAt").entity<String>()
            .isEqualTo(OCCURRED_AT)
        assertEquals(
            Money(350, Currency.THB),
            tester.getAccount(other.id!!).balance,
        )
    }

    @Test
    fun deleteTransaction_rewrittenTransfer_otherAccountRestored() {
        val other = tester.createAccount(
            Account("Other", Money(100, Currency.USD)),
        )
        val deleted = tester.createAccount(
            Account("Deleted", Money(0, Currency.USD)),
        )
        val transfer = tester.transfer(other.id!!, deleted.id!!, 10.0, "USD")
        tester.deleteAccount(deleted.id!!)

        tester.documentName("deleteTransaction")
            .variable("id", transfer.id!!)
            .execute()
            .path("deleteTransaction")
            .entity<Long>()
            .isEqualTo(transfer.id!!)

        assertEquals(
            Money(100, Currency.USD),
            tester.getAccount(other.id!!).balance,
        )
    }

    @Test
    fun accounts_noArgs_returnsAllAccounts() {
        tester.createAccount(Account("Account 1", Money(100, Currency.USD)))
        tester.createAccount(Account("Account 2", Money(200, Currency.USD)))

        tester
            .documentName("getAccounts")
            .variable("first", 10)
            .execute()
            .path("accounts.edges[*].node")
            .entityList<Account>()
            .hasSize(DefaultAccounts.size + 2)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -1])
    fun accounts_requestTooFew_returnsError(first: Int) {
        tester
            .documentName("getAccounts")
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
    fun accounts_pagination_returnsPaginatedResults() {
        tester.createAccount(Account("Account 1", Money(100, Currency.USD)))
        tester.createAccount(Account("Account 2", Money(200, Currency.USD)))
        tester.createAccount(Account("Account 3", Money(300, Currency.USD)))

        // First page: the defaults, then Account 1 and 2
        val firstPage = tester
            .documentName("getAccounts")
            .variable("first", DefaultAccounts.size + 2)
            .execute()

        firstPage.path("accounts.edges[*].node")
            .entityList<Account>()
            .hasSize(DefaultAccounts.size + 2)

        firstPage.path("accounts.pageInfo.hasNextPage")
            .entity<Boolean>()
            .isEqualTo(true)

        val endCursor = firstPage.path("accounts.pageInfo.endCursor")
            .entity<String>()
            .get()

        // Second page
        val accounts = tester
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
        // Named to sort after the default accounts
        tester.createAccount(Account("Z Account", Money(100, Currency.USD)))
        tester.createAccount(Account("X Account", Money(200, Currency.USD)))
        tester.createAccount(Account("Y Account", Money(300, Currency.USD)))

        val accounts = tester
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
            .takeLast(3)

        assertEquals("X Account", accounts[0].name)
        assertEquals("Y Account", accounts[1].name)
        assertEquals("Z Account", accounts[2].name)
    }

    @Test
    fun accounts_sortedAgainstId_eachHasItsOwnBalance() {
        // Named to sort after the default accounts, in reverse of their ids
        tester.createAccount(Account("Z Account", Money(100, Currency.USD)))
        tester.createAccount(Account("Y Account", Money(200, Currency.THB)))
        tester.createAccount(Account("X Account", Money(300, Currency.USD)))

        val accounts = tester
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
            .takeLast(3)

        assertEquals(
            listOf(
                Money(300, Currency.USD),
                Money(200, Currency.THB),
                Money(100, Currency.USD),
            ),
            accounts.map { it.balance },
        )
    }

    @Test
    fun deleteAccount_nonExistingId_throwsException() {
        val nonExistingId = 9999L

        tester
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
    fun account_nonExistingId_returnsNull() {
        val nonExistingId = 9999L

        tester
            .documentName("getAccount")
            .variable("id", nonExistingId)
            .execute()
            .path("account")
            .valueIsNull()
    }

    private fun HttpGraphQlTester.deleteAccount(id: Long) =
        this.documentName("deleteAccount")
            .variable("id", id)
            .execute()
            .path("deleteAccount")
            .entity<Long>()
            .isEqualTo(id)

    private fun HttpGraphQlTester.getTransaction(id: Long) =
        this.documentName("getTransaction")
            .variable("id", id)
            .execute()

    private fun HttpGraphQlTester.assertTransactionNotExist(id: Long) =
        this.getTransaction(id)
            .path("transaction")
            .valueIsNull()

    companion object {
        /** After the opening balance checks, so it moves the balances. */
        private const val OCCURRED_AT = "2099-01-02T03:04:05Z"
    }
}
