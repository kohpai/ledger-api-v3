package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.config.ControllerTest
import org.forestware.expenseledger.domain.Account
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.domain.transaction.Expense
import org.forestware.expenseledger.domain.transaction.Income
import org.forestware.expenseledger.domain.transaction.Transfer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.graphql.execution.ErrorType
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.graphql.test.tester.entity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@ControllerTest
class TransactionControllerTest(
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
        tester.initializeUser()
    }

    @AfterEach
    fun teardown() {
        SecurityContextHolder.getContext().authentication = authentication
        transactionService.deleteAll()
        accountService.deleteAll()
        categoryService.deleteAll()
    }

    @Test
    fun withdraw_correctInput_createsExpense() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )

        val expense = tester.withdraw(account.id!!, 100.0, "USD")

        assertEquals(Money(100, Currency.USD), expense.amount)
        assertNotNull(expense.committedAt)

        // Verify account balance
        val updatedAccount = tester.getAccount(account.id!!)
        assertEquals(Money(900, Currency.USD), updatedAccount.balance)
    }

    @Test
    fun withdraw_withCategoryId_createsExpenseWithCategory() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )
        val category = tester.createCategory("Extra Food")

        val expense = tester.withdraw(account.id!!, 100.0, "USD", category.id)

        assertEquals(Money(100, Currency.USD), expense.amount)
        assertEquals(category.id, expense.category.id)
        assertEquals("Extra Food", expense.category.name)
    }

    @Test
    fun withdraw_withDescription_createsExpenseWithDescription() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )

        val expense = tester.withdraw(
            account.id!!,
            100.0,
            "USD",
            description = "Lunch",
        )

        assertEquals("Lunch", expense.description)
    }

    @Test
    fun withdraw_withoutDescription_createsExpenseWithNullDescription() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )

        val expense = tester.withdraw(account.id!!, 100.0, "USD")

        assertNull(expense.description)
    }

    @Test
    fun withdraw_withNonExistingCategoryId_returnsError() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )

        tester.documentName("withdraw")
            .variable("fromAccountId", account.id!!)
            .variable("amount", 100.0)
            .variable("currency", "USD")
            .variable("categoryId", 999999)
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
    fun withdraw_nonExistingAccountId_returnsError() {
        tester.documentName("withdraw")
            .variable("fromAccountId", 999999)
            .variable("amount", 100.0)
            .variable("currency", "USD")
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
    fun deposit_correctInput_createsIncome() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.USD)),
        )

        val income = tester.deposit(account.id!!, 200.0, "USD")

        assertEquals(Money(200, Currency.USD), income.amount)
        assertNotNull(income.committedAt)

        // Verify account balance
        val updatedAccount = tester.getAccount(account.id!!)
        assertEquals(Money(700, Currency.USD), updatedAccount.balance)
    }

    @Test
    fun deposit_withCategoryId_createsIncomeWithCategory() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.USD)),
        )
        val category = tester.createCategory("Bonus")

        val income = tester.deposit(account.id!!, 200.0, "USD", category.id)

        assertEquals(Money(200, Currency.USD), income.amount)
        assertEquals(category.id, income.category.id)
        assertEquals("Bonus", income.category.name)
    }

    @Test
    fun deposit_withDescription_createsIncomeWithDescription() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.USD)),
        )

        val income = tester.deposit(
            account.id!!,
            200.0,
            "USD",
            description = "Salary",
        )

        assertEquals("Salary", income.description)
    }

    @Test
    fun deposit_withoutDescription_createsIncomeWithNullDescription() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.USD)),
        )

        val income = tester.deposit(account.id!!, 200.0, "USD")

        assertNull(income.description)
    }

    @Test
    fun deposit_withNonExistingCategoryId_returnsError() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.USD)),
        )

        tester.documentName("deposit")
            .variable("toAccountId", account.id!!)
            .variable("amount", 200.0)
            .variable("currency", "USD")
            .variable("categoryId", 999999)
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
    fun deposit_nonExistingAccountId_returnsError() {
        tester.documentName("deposit")
            .variable("toAccountId", 999999)
            .variable("amount", 200.0)
            .variable("currency", "USD")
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
    fun transfer_sameCurrency_createsTransfer() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )

        val transfer = tester.transfer(
            fromAccount.id!!,
            toAccount.id!!,
            300.0,
            "USD",
        )

        assertEquals(Money(300, Currency.USD), transfer.amount)
        assertNotNull(transfer.committedAt)

        // Verify balances
        val updatedFrom = tester.getAccount(fromAccount.id!!)
        val updatedTo = tester.getAccount(toAccount.id!!)
        assertEquals(Money(700, Currency.USD), updatedFrom.balance)
        assertEquals(Money(800, Currency.USD), updatedTo.balance)
    }

    @Test
    fun transfer_withCategoryId_createsTransferWithCategory() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )
        val category = tester.createCategory("Gift")

        val transfer = tester.transfer(
            fromAccount.id!!,
            toAccount.id!!,
            300.0,
            "USD",
            categoryId = category.id,
        )

        assertEquals(Money(300, Currency.USD), transfer.amount)
        assertEquals(category.id, transfer.category.id)
        assertEquals("Gift", transfer.category.name)
    }

    @Test
    fun transfer_withDescription_createsTransferWithDescription() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )

        val transfer = tester.transfer(
            fromAccount.id!!,
            toAccount.id!!,
            300.0,
            "USD",
            description = "Savings",
        )

        assertEquals("Savings", transfer.description)
    }

    @Test
    fun transfer_withoutDescription_createsTransferWithNullDescription() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )

        val transfer = tester.transfer(
            fromAccount.id!!,
            toAccount.id!!,
            300.0,
            "USD",
        )

        assertNull(transfer.description)
    }

    @Test
    fun transfer_withNonExistingCategoryId_returnsError() {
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
            .variable("categoryId", 999999)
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
    fun transfer_nonExistingFromAccountId_returnsError() {
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )

        tester.documentName("transfer")
            .variable("fromAccountId", 999999)
            .variable("toAccountID", toAccount.id!!)
            .variable("amount", 300.0)
            .variable("currency", "USD")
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
    fun transfer_nonExistingToAccountId_returnsError() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )

        tester.documentName("transfer")
            .variable("fromAccountId", fromAccount.id!!)
            .variable("toAccountID", 999999)
            .variable("amount", 300.0)
            .variable("currency", "USD")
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
    fun transfer_crossCurrency_createsTransferWithConvertedAmount() {
        val fromAccount = tester.createAccount(
            Account("From", Money(100, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(0, Currency.THB)),
        )

        val transfer = tester.transfer(
            fromAccount.id!!,
            toAccount.id!!,
            10.0,
            "USD",
            350.0,
            "THB",
        )

        assertEquals(Money(10, Currency.USD), transfer.amount)
        assertEquals(Money(350, Currency.THB), transfer.convertedAmount)
        assertNotNull(transfer.committedAt)

        // Verify balances
        val updatedFrom = tester.getAccount(fromAccount.id!!)
        val updatedTo = tester.getAccount(toAccount.id!!)
        assertEquals(Money(90, Currency.USD), updatedFrom.balance)
        assertEquals(Money(350, Currency.THB), updatedTo.balance)
    }

    @Test
    fun transaction_existingId_returnsTransaction() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )
        val expense = tester.withdraw(account.id!!, 100.0, "USD")

        val tx = tester.documentName("getTransaction")
            .variable("id", expense.id!!)
            .execute()
            .path("transaction")
            .entity<Expense>()
            .get()

        assertEquals(expense.id, tx.id)
        assertEquals(Money(100, Currency.USD), tx.amount)
    }

    @Test
    fun transaction_withDescription_returnsDescription() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )
        val expense = tester.withdraw(
            account.id!!,
            100.0,
            "USD",
            description = "Adjust balance",
        )

        val tx = tester.documentName("getTransaction")
            .variable("id", expense.id!!)
            .execute()
            .path("transaction")
            .entity<Expense>()
            .get()

        assertEquals("Adjust balance", tx.description)
    }

    @Test
    fun transaction_nonExistingId_returnsError() {
        tester.documentName("getTransaction")
            .variable("id", 999999)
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
    fun rollBack_existingExpense_increasesBalance() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )
        val expense = tester.withdraw(account.id!!, 100.0, "USD")

        val tx = tester.documentName("rollBack")
            .variable("transactionId", expense.id!!)
            .execute()
            .path("rollBack")
            .entity<Expense>()
            .get()

        assertNull(tx.committedAt)

        // Verify transaction is deleted via GraphQL query
        tester.assertNotExist(expense.id!!)

        // Verify account balance restored
        val updatedAccount = tester.getAccount(account.id!!)
        assertEquals(Money(1000, Currency.USD), updatedAccount.balance)
    }

    @Test
    fun rollBack_nonExistingTransaction_throwsError() {
        tester.documentName("rollBack")
            .variable("transactionId", 999999)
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
    fun rollBack_existingIncome_decreasesBalance() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )
        val income = tester.deposit(account.id!!, 200.0, "USD")

        val tx = tester.documentName("rollBack")
            .variable("transactionId", income.id!!)
            .execute()
            .path("rollBack")
            .entity<Income>()
            .get()

        assertNull(tx.committedAt)

        // Verify transaction is deleted via GraphQL query
        tester.assertNotExist(income.id!!)

        // Verify account balance restored
        val updatedAccount = tester.getAccount(account.id!!)
        assertEquals(Money(1000, Currency.USD), updatedAccount.balance)
    }

    @Test
    fun rollBack_existingTransfer_restoresBalances() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )
        val transfer = tester.transfer(
            fromAccount.id!!,
            toAccount.id!!,
            300.0,
            "USD",
        )

        val tx = tester.documentName("rollBack")
            .variable("transactionId", transfer.id!!)
            .execute()
            .path("rollBack")
            .entity<Transfer>()
            .get()

        assertNull(tx.committedAt)

        // Verify transaction is deleted via GraphQL query
        tester.assertNotExist(transfer.id!!)

        // Verify balances restored
        val updatedFrom = tester.getAccount(fromAccount.id!!)
        val updatedTo = tester.getAccount(toAccount.id!!)
        assertEquals(Money(1000, Currency.USD), updatedFrom.balance)
        assertEquals(Money(500, Currency.USD), updatedTo.balance)
    }

    @Test
    fun rollBack_existingTransferCrossCurrency_restoresBalances() {
        val fromAccount = tester.createAccount(
            Account("From", Money(100, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(0, Currency.THB)),
        )

        val transfer = tester.transfer(
            fromAccount.id!!,
            toAccount.id!!,
            10.0,
            "USD",
            350.0,
            "THB",
        )

        val tx = tester.documentName("rollBack")
            .variable("transactionId", transfer.id!!)
            .execute()
            .path("rollBack")
            .entity<Transfer>()
            .get()

        assertNull(tx.committedAt)

        // Verify transaction is deleted via GraphQL query
        tester.assertNotExist(transfer.id!!)

        // Verify balances restored
        val updatedFrom = tester.getAccount(fromAccount.id!!)
        val updatedTo = tester.getAccount(toAccount.id!!)
        assertEquals(Money(100, Currency.USD), updatedFrom.balance)
        assertEquals(Money(0, Currency.THB), updatedTo.balance)
    }

    private fun HttpGraphQlTester.getAccount(id: Long): Account =
        this.documentName("getAccount")
            .variable("id", id)
            .execute()
            .path("account")
            .entity<Account>()
            .get()

    private fun HttpGraphQlTester.assertNotExist(id: Long) {
        this.documentName("getTransaction")
            .variable("id", id)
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
}
