package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.config.ControllerTest
import org.forestware.expenseledger.domain.Currency
import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.domain.transaction.Category
import org.forestware.expenseledger.domain.transaction.DefaultCategories
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.graphql.execution.ErrorType
import org.springframework.graphql.test.tester.GraphQlTester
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
        assertNotNull(expense.occurredAt)

        // Verify account balance
        val updatedAccount = tester.getAccount(account.id!!)
        assertEquals(Money(900, Currency.USD), updatedAccount.balance)
    }

    @Test
    fun withdraw_moreThanBalance_balanceNegative() {
        val account = tester.createAccount(
            Account("Source", Money(100, Currency.USD)),
        )

        tester.withdraw(account.id!!, 150.0, "USD")

        assertEquals(
            Money(-50, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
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
    fun withdraw_backdated_createsExpenseWithOccurredAt() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )

        val expense = tester.withdraw(
            account.id!!,
            100.0,
            "USD",
            occurredAt = "2026-01-02T10:04:05+07:00",
        )

        assertEquals(backdated, tester.getOccurredAt(expense.id!!))
    }

    @Test
    fun withdraw_beforeOpeningBalance_balanceUnchanged() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )

        tester.withdraw(account.id!!, 100.0, "USD", occurredAt = backdatedInput)

        assertEquals(
            Money(1000, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun withdraw_atBalanceCheck_alreadyInTheCheck() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )
        val check = tester.checkBalance(account.id!!, money(900, "USD"))

        tester.withdraw(account.id!!, 100.0, "USD", occurredAt = check.at)

        assertEquals(
            Money(900, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
        val checked = tester.getBalanceChecks(account.id!!).first()
        assertEquals(Money(900, Currency.USD), checked.expected)
        assertEquals(Money(0, Currency.USD), checked.adjustment)
    }

    @Test
    fun withdraw_invalidOccurredAt_returnsErrorAndBalanceUnchanged() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )

        tester.documentName("withdraw")
            .variable("fromAccountId", account.id!!)
            .variable("amount", 100.0)
            .variable("currency", "USD")
            .variable("occurredAt", "yesterday")
            .execute()
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.INVALID_DATE_TIME)

        assertEquals(
            Money(1000, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun withdraw_subMinorUnitAmount_returnsErrorAndBalanceUnchanged() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.THB)),
        )

        tester.documentName("withdraw")
            .variable("fromAccountId", account.id!!)
            .variable("amount", 0.005)
            .variable("currency", "THB")
            .execute()
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.SUB_MINOR_UNIT_AMOUNT)

        assertEquals(
            Money(1000, Currency.THB),
            tester.getAccount(account.id!!).balance,
        )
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
        assertNotNull(income.occurredAt)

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
    fun deposit_backdated_createsIncomeWithOccurredAt() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.USD)),
        )

        val income = tester.deposit(
            account.id!!,
            200.0,
            "USD",
            occurredAt = "2026-01-02T10:04:05+07:00",
        )

        assertEquals(backdated, tester.getOccurredAt(income.id!!))
    }

    @Test
    fun deposit_beforeOpeningBalance_balanceUnchanged() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )

        tester.deposit(account.id!!, 100.0, "USD", occurredAt = backdatedInput)

        assertEquals(
            Money(1000, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun deposit_atBalanceCheck_alreadyInTheCheck() {
        val account = tester.createAccount(
            Account("Target", Money(1000, Currency.USD)),
        )
        val check = tester.checkBalance(account.id!!, money(1100, "USD"))

        tester.deposit(account.id!!, 100.0, "USD", occurredAt = check.at)

        assertEquals(
            Money(1100, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
        val checked = tester.getBalanceChecks(account.id!!).first()
        assertEquals(Money(1100, Currency.USD), checked.expected)
        assertEquals(Money(0, Currency.USD), checked.adjustment)
    }

    @Test
    fun deposit_invalidOccurredAt_returnsErrorAndBalanceUnchanged() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.USD)),
        )

        tester.documentName("deposit")
            .variable("toAccountId", account.id!!)
            .variable("amount", 200.0)
            .variable("currency", "USD")
            .variable("occurredAt", "yesterday")
            .execute()
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.INVALID_DATE_TIME)

        assertEquals(
            Money(500, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun deposit_subMinorUnitAmount_returnsErrorAndBalanceUnchanged() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.THB)),
        )

        tester.documentName("deposit")
            .variable("toAccountId", account.id!!)
            .variable("amount", 0.005)
            .variable("currency", "THB")
            .execute()
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.SUB_MINOR_UNIT_AMOUNT)

        assertEquals(
            Money(500, Currency.THB),
            tester.getAccount(account.id!!).balance,
        )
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
        assertNotNull(transfer.occurredAt)

        // Verify balances
        val updatedFrom = tester.getAccount(fromAccount.id!!)
        val updatedTo = tester.getAccount(toAccount.id!!)
        assertEquals(Money(700, Currency.USD), updatedFrom.balance)
        assertEquals(Money(800, Currency.USD), updatedTo.balance)
    }

    @Test
    fun transfer_moreThanBalance_fromBalanceNegative() {
        val fromAccount = tester.createAccount(
            Account("From", Money(100, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(0, Currency.USD)),
        )

        tester.transfer(fromAccount.id!!, toAccount.id!!, 150.0, "USD")

        assertEquals(
            Money(-50, Currency.USD),
            tester.getAccount(fromAccount.id!!).balance,
        )
        assertEquals(
            Money(150, Currency.USD),
            tester.getAccount(toAccount.id!!).balance,
        )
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
    fun transfer_backdated_createsTransferWithOccurredAt() {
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
            occurredAt = "2026-01-02T10:04:05+07:00",
        )

        assertEquals(backdated, tester.getOccurredAt(transfer.id!!))
    }

    @Test
    fun transfer_beforeOpeningBalances_balancesUnchanged() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )

        tester.transfer(
            fromAccount.id!!,
            toAccount.id!!,
            300.0,
            "USD",
            occurredAt = backdatedInput,
        )

        assertEquals(
            Money(1000, Currency.USD),
            tester.getAccount(fromAccount.id!!).balance,
        )
        assertEquals(
            Money(500, Currency.USD),
            tester.getAccount(toAccount.id!!).balance,
        )
    }

    @Test
    fun transfer_atBalanceCheck_alreadyInTheCheck() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )
        val check = tester.checkBalance(fromAccount.id!!, money(700, "USD"))

        tester.transfer(
            fromAccount.id!!,
            toAccount.id!!,
            300.0,
            "USD",
            occurredAt = check.at,
        )

        assertEquals(
            Money(700, Currency.USD),
            tester.getAccount(fromAccount.id!!).balance,
        )
        assertEquals(
            Money(800, Currency.USD),
            tester.getAccount(toAccount.id!!).balance,
        )
        val checked = tester.getBalanceChecks(fromAccount.id!!).first()
        assertEquals(Money(700, Currency.USD), checked.expected)
        assertEquals(Money(0, Currency.USD), checked.adjustment)
    }

    @Test
    fun transfer_invalidOccurredAt_returnsErrorAndBalancesUnchanged() {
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
            .variable("occurredAt", "yesterday")
            .execute()
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.INVALID_DATE_TIME)

        assertEquals(
            Money(1000, Currency.USD),
            tester.getAccount(fromAccount.id!!).balance,
        )
        assertEquals(
            Money(500, Currency.USD),
            tester.getAccount(toAccount.id!!).balance,
        )
    }

    @Test
    fun transfer_sameAccount_returnsErrorAndBalanceUnchanged() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )

        tester.documentName("transfer")
            .variable("fromAccountId", account.id!!)
            .variable("toAccountID", account.id!!)
            .variable("amount", 300.0)
            .variable("currency", "USD")
            .execute()
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.INVALID_TRANSACTION)

        assertEquals(
            Money(1000, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun transfer_subMinorUnitAmount_returnsErrorAndBalancesUnchanged() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.THB)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.THB)),
        )

        tester.documentName("transfer")
            .variable("fromAccountId", fromAccount.id!!)
            .variable("toAccountID", toAccount.id!!)
            .variable("amount", 0.005)
            .variable("currency", "THB")
            .execute()
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.SUB_MINOR_UNIT_AMOUNT)

        assertEquals(
            Money(1000, Currency.THB),
            tester.getAccount(fromAccount.id!!).balance,
        )
        assertEquals(
            Money(500, Currency.THB),
            tester.getAccount(toAccount.id!!).balance,
        )
    }

    @Test
    fun transfer_subMinorUnitConvertedAmount_returnsErrorAndUnchanged() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(0, Currency.JPY)),
        )

        tester.documentName("transfer")
            .variable("fromAccountId", fromAccount.id!!)
            .variable("toAccountID", toAccount.id!!)
            .variable("amount", 10.0)
            .variable("currency", "USD")
            .variable("convertedAmount", money(1500.5, "JPY"))
            .execute()
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.SUB_MINOR_UNIT_AMOUNT)

        assertEquals(
            Money(1000, Currency.USD),
            tester.getAccount(fromAccount.id!!).balance,
        )
        assertEquals(
            Money(0, Currency.JPY),
            tester.getAccount(toAccount.id!!).balance,
        )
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
        assertNotNull(transfer.occurredAt)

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
    fun transaction_nonExistingId_returnsNull() {
        tester.documentName("getTransaction")
            .variable("id", 999999)
            .execute()
            .path("transaction")
            .valueIsNull()
    }

    @Test
    fun deleteTransaction_existingExpense_increasesBalance() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )
        val expense = tester.withdraw(account.id!!, 100.0, "USD")

        tester.documentName("deleteTransaction")
            .variable("id", expense.id!!)
            .execute()
            .path("deleteTransaction")
            .entity<Long>()
            .isEqualTo(expense.id!!)

        // Verify transaction is deleted via GraphQL query
        tester.assertNotExist(expense.id!!)

        // Verify account balance restored
        val updatedAccount = tester.getAccount(account.id!!)
        assertEquals(Money(1000, Currency.USD), updatedAccount.balance)
    }

    @Test
    fun deleteTransaction_nonExistingTransaction_throwsError() {
        tester.documentName("deleteTransaction")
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
    fun deleteTransaction_existingIncome_decreasesBalance() {
        val account = tester.createAccount(
            Account("Account", Money(1000, Currency.USD)),
        )
        val income = tester.deposit(account.id!!, 200.0, "USD")

        tester.documentName("deleteTransaction")
            .variable("id", income.id!!)
            .execute()
            .path("deleteTransaction")
            .entity<Long>()
            .isEqualTo(income.id!!)

        // Verify transaction is deleted via GraphQL query
        tester.assertNotExist(income.id!!)

        // Verify account balance restored
        val updatedAccount = tester.getAccount(account.id!!)
        assertEquals(Money(1000, Currency.USD), updatedAccount.balance)
    }

    @Test
    fun deleteTransaction_existingTransfer_restoresBalances() {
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

        tester.documentName("deleteTransaction")
            .variable("id", transfer.id!!)
            .execute()
            .path("deleteTransaction")
            .entity<Long>()
            .isEqualTo(transfer.id!!)

        // Verify transaction is deleted via GraphQL query
        tester.assertNotExist(transfer.id!!)

        // Verify balances restored
        val updatedFrom = tester.getAccount(fromAccount.id!!)
        val updatedTo = tester.getAccount(toAccount.id!!)
        assertEquals(Money(1000, Currency.USD), updatedFrom.balance)
        assertEquals(Money(500, Currency.USD), updatedTo.balance)
    }

    @Test
    fun deleteTransaction_existingTransferCrossCurrency_restoresBalances() {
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

        tester.documentName("deleteTransaction")
            .variable("id", transfer.id!!)
            .execute()
            .path("deleteTransaction")
            .entity<Long>()
            .isEqualTo(transfer.id!!)

        // Verify transaction is deleted via GraphQL query
        tester.assertNotExist(transfer.id!!)

        // Verify balances restored
        val updatedFrom = tester.getAccount(fromAccount.id!!)
        val updatedTo = tester.getAccount(toAccount.id!!)
        assertEquals(Money(100, Currency.USD), updatedFrom.balance)
        assertEquals(Money(0, Currency.THB), updatedTo.balance)
    }

    @Test
    fun patchExpense_amount_balanceAdjustedByDifference() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )
        val expense = tester.withdraw(account.id!!, 100.0, "USD")

        val occurredAt = tester.getOccurredAt(expense.id!!)

        val response = tester.patch(
            "patchExpense",
            expense.id!!,
            "amount" to money(250, "USD"),
        )
        val updated = response
            .path("patchExpense")
            .entity<Expense>()
            .get()

        assertEquals(expense.id, updated.id)
        response
            .path("patchExpense.occurredAt")
            .entity<String>()
            .isEqualTo(occurredAt)
        assertEquals(Money(250, Currency.USD), updated.amount)
        assertEquals(
            Money(750, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun patchIncome_amount_balanceAdjustedByDifference() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.USD)),
        )
        val income = tester.deposit(account.id!!, 200.0, "USD")

        val occurredAt = tester.getOccurredAt(income.id!!)

        val response = tester.patch(
            "patchIncome",
            income.id!!,
            "amount" to money(50, "USD"),
        )
        val updated = response
            .path("patchIncome")
            .entity<Income>()
            .get()

        assertEquals(income.id, updated.id)
        response
            .path("patchIncome.occurredAt")
            .entity<String>()
            .isEqualTo(occurredAt)
        assertEquals(Money(50, Currency.USD), updated.amount)
        assertEquals(
            Money(550, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun patchTransfer_amount_balancesAdjustedByDifference() {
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

        val occurredAt = tester.getOccurredAt(transfer.id!!)

        val response = tester.patch(
            "patchTransfer",
            transfer.id!!,
            "amount" to money(100, "USD"),
        )
        val updated = response
            .path("patchTransfer")
            .entity<Transfer>()
            .get()

        assertEquals(transfer.id, updated.id)
        response
            .path("patchTransfer.occurredAt")
            .entity<String>()
            .isEqualTo(occurredAt)
        assertEquals(Money(100, Currency.USD), updated.amount)
        assertEquals(
            Money(900, Currency.USD),
            tester.getAccount(fromAccount.id!!).balance,
        )
        assertEquals(
            Money(600, Currency.USD),
            tester.getAccount(toAccount.id!!).balance,
        )
    }

    @Test
    fun patchTransfer_crossCurrency_balancesAdjustedByDifference() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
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

        val updated = tester
            .patch(
                "patchTransfer",
                transfer.id!!,
                "amount" to money(20, "USD"),
                "convertedAmount" to money(700, "THB"),
            )
            .path("patchTransfer")
            .entity<Transfer>()
            .get()

        assertEquals(Money(700, Currency.THB), updated.convertedAmount)
        assertEquals(
            Money(980, Currency.USD),
            tester.getAccount(fromAccount.id!!).balance,
        )
        assertEquals(
            Money(700, Currency.THB),
            tester.getAccount(toAccount.id!!).balance,
        )
    }

    @Test
    fun patchTransfer_nonPositiveConvertedAmount_returnsError() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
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

        tester
            .patch(
                "patchTransfer",
                transfer.id!!,
                "convertedAmount" to money(0, "THB"),
            )
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.NON_POSITIVE_AMOUNT)

        assertEquals(
            Money(350, Currency.THB),
            tester.getAccount(toAccount.id!!).balance,
        )
    }

    @Test
    fun patchExpense_fromAccountId_balancesMoved() {
        val oldAccount = tester.createAccount(
            Account("Old", Money(1000, Currency.USD)),
        )
        val newAccount = tester.createAccount(
            Account("New", Money(500, Currency.EUR)),
        )
        val expense = tester.withdraw(oldAccount.id!!, 100.0, "USD")

        val updated = tester
            .patch(
                "patchExpense",
                expense.id!!,
                "fromAccountId" to newAccount.id,
                "amount" to money(10, "EUR"),
            )
            .path("patchExpense")
            .entity<Expense>()
            .get()

        assertEquals(expense.id, updated.id)
        assertEquals(newAccount.id, updated.from.id)
        assertEquals(
            Money(1000, Currency.USD),
            tester.getAccount(oldAccount.id!!).balance,
        )
        assertEquals(
            Money(490, Currency.EUR),
            tester.getAccount(newAccount.id!!).balance,
        )
    }

    @Test
    fun patchIncome_toAccountId_balancesMoved() {
        val oldAccount = tester.createAccount(
            Account("Old", Money(1000, Currency.USD)),
        )
        val newAccount = tester.createAccount(
            Account("New", Money(500, Currency.EUR)),
        )
        val income = tester.deposit(oldAccount.id!!, 100.0, "USD")

        val updated = tester
            .patch(
                "patchIncome",
                income.id!!,
                "toAccountId" to newAccount.id,
                "amount" to money(10, "EUR"),
            )
            .path("patchIncome")
            .entity<Income>()
            .get()

        assertEquals(income.id, updated.id)
        assertEquals(newAccount.id, updated.to.id)
        assertEquals(
            Money(1000, Currency.USD),
            tester.getAccount(oldAccount.id!!).balance,
        )
        assertEquals(
            Money(510, Currency.EUR),
            tester.getAccount(newAccount.id!!).balance,
        )
    }

    @Test
    fun patchTransfer_fromAccountId_balancesMoved() {
        val oldFrom = tester.createAccount(
            Account("Old From", Money(1000, Currency.USD)),
        )
        val newFrom = tester.createAccount(
            Account("New From", Money(300, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )
        val transfer = tester.transfer(
            oldFrom.id!!,
            toAccount.id!!,
            100.0,
            "USD",
        )

        val updated = tester
            .patch(
                "patchTransfer",
                transfer.id!!,
                "fromAccountId" to newFrom.id,
            )
            .path("patchTransfer")
            .entity<Transfer>()
            .get()

        assertEquals(transfer.id, updated.id)
        assertEquals(newFrom.id, updated.from.id)
        assertEquals(
            Money(1000, Currency.USD),
            tester.getAccount(oldFrom.id!!).balance,
        )
        assertEquals(
            Money(200, Currency.USD),
            tester.getAccount(newFrom.id!!).balance,
        )
        assertEquals(
            Money(600, Currency.USD),
            tester.getAccount(toAccount.id!!).balance,
        )
    }

    @Test
    fun patchTransfer_toAccountIdSameAsFrom_returnsErrorAndUnchanged() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val toAccount = tester.createAccount(
            Account("To", Money(500, Currency.USD)),
        )
        val transfer = tester.transfer(
            fromAccount.id!!,
            toAccount.id!!,
            100.0,
            "USD",
        )

        tester
            .patch(
                "patchTransfer",
                transfer.id!!,
                "toAccountId" to fromAccount.id,
            )
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.INVALID_TRANSACTION)

        assertEquals(
            Money(900, Currency.USD),
            tester.getAccount(fromAccount.id!!).balance,
        )
        assertEquals(
            Money(600, Currency.USD),
            tester.getAccount(toAccount.id!!).balance,
        )
    }

    @Test
    fun patchTransfer_toAccountIdCrossCurrency_balancesMoved() {
        val fromAccount = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val oldTo = tester.createAccount(
            Account("Old To", Money(500, Currency.USD)),
        )
        val newTo = tester.createAccount(
            Account("New To", Money(0, Currency.THB)),
        )
        val transfer = tester.transfer(
            fromAccount.id!!,
            oldTo.id!!,
            100.0,
            "USD",
        )

        val updated = tester
            .patch(
                "patchTransfer",
                transfer.id!!,
                "toAccountId" to newTo.id,
                "convertedAmount" to money(3500, "THB"),
            )
            .path("patchTransfer")
            .entity<Transfer>()
            .get()

        assertEquals(newTo.id, updated.to.id)
        assertEquals(
            Money(900, Currency.USD),
            tester.getAccount(fromAccount.id!!).balance,
        )
        assertEquals(
            Money(500, Currency.USD),
            tester.getAccount(oldTo.id!!).balance,
        )
        assertEquals(
            Money(3500, Currency.THB),
            tester.getAccount(newTo.id!!).balance,
        )
    }

    @ParameterizedTest
    @EnumSource(TransactionType::class)
    fun patch_accountOfDifferentCurrency_returnsErrorAndUnchanged(
        type: TransactionType,
    ) {
        val (tx) = createTransaction(type)
        val other = tester.createAccount(
            Account("Other", Money(1000, Currency.JPY)),
        )

        tester
            .patch(type.mutation, tx.id!!, type.accountArgument to other.id)
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.CURRENCY_MISMATCH)

        assertEquals(
            Money(1000, Currency.JPY),
            tester.getAccount(other.id!!).balance,
        )
    }

    @ParameterizedTest
    @EnumSource(TransactionType::class)
    fun patch_nonExistingAccount_returnsNotFound(type: TransactionType) {
        val (tx) = createTransaction(type)

        tester
            .patch(type.mutation, tx.id!!, type.accountArgument to 999999)
            .assertError(ErrorType.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND)

        assertEquals(Money(100, Currency.USD), tester.getTransactionAmount(tx))
    }

    @ParameterizedTest
    @EnumSource(TransactionType::class)
    fun patch_omittedArguments_fieldsUnchanged(type: TransactionType) {
        val (tx, category) = createTransaction(type)

        val updated = tester
            .patch(type.mutation, tx.id!!, "amount" to money(50, "USD"))
            .path(type.mutation)
            .entity<Map<String, Any?>>()
            .get()

        assertEquals("Kept", updated["description"])
        assertEquals(
            category.id.toString(),
            (updated["category"] as Map<*, *>)["id"],
        )
    }

    @ParameterizedTest
    @EnumSource(TransactionType::class)
    fun patch_nullCategoryAndDescription_cleared(type: TransactionType) {
        val (tx) = createTransaction(type)

        val updated = tester
            .patch(
                type.mutation,
                tx.id!!,
                "categoryId" to null,
                "description" to null,
            )
            .path(type.mutation)
            .entity<Map<String, Any?>>()
            .get()

        assertNull(updated["description"])
        assertEquals(
            DefaultCategories.OTHER.name,
            (updated["category"] as Map<*, *>)["name"],
        )
    }

    @ParameterizedTest
    @EnumSource(TransactionType::class)
    fun patch_occurredAt_backdated(type: TransactionType) {
        val (tx) = createTransaction(type)

        tester
            .patch(
                type.mutation,
                tx.id!!,
                "occurredAt" to "2026-01-02T10:04:05+07:00",
            )
            .path("${type.mutation}.occurredAt")
            .entity<String>()
            .isEqualTo(backdated)

        assertEquals(backdated, tester.getOccurredAt(tx.id!!))
        assertEquals(Money(100, Currency.USD), tester.getTransactionAmount(tx))
    }

    @ParameterizedTest
    @EnumSource(TransactionType::class)
    fun patch_invalidOccurredAt_returnsErrorAndUnchanged(
        type: TransactionType,
    ) {
        val (tx) = createTransaction(type)
        val occurredAt = tester.getOccurredAt(tx.id!!)

        tester
            .patch(type.mutation, tx.id!!, "occurredAt" to "yesterday")
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.INVALID_DATE_TIME)

        assertEquals(occurredAt, tester.getOccurredAt(tx.id!!))
    }

    @ParameterizedTest
    @EnumSource(TransactionType::class)
    fun patch_differentCurrency_returnsErrorAndUnchanged(
        type: TransactionType,
    ) {
        val (tx) = createTransaction(type)

        tester
            .patch(type.mutation, tx.id!!, "amount" to money(50, "JPY"))
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.CURRENCY_MISMATCH)

        assertEquals(Money(100, Currency.USD), tester.getTransactionAmount(tx))
    }

    @ParameterizedTest
    @EnumSource(TransactionType::class)
    fun patch_subMinorUnitAmount_returnsErrorAndUnchanged(
        type: TransactionType,
    ) {
        val (tx) = createTransaction(type)

        tester
            .patch(type.mutation, tx.id!!, "amount" to money(0.005, "USD"))
            .assertError(ErrorType.BAD_REQUEST, ErrorCode.SUB_MINOR_UNIT_AMOUNT)

        assertEquals(Money(100, Currency.USD), tester.getTransactionAmount(tx))
    }

    @ParameterizedTest
    @EnumSource(TransactionType::class)
    fun patch_nonPositiveAmount_returnsErrorAndUnchanged(
        type: TransactionType,
    ) {
        val (tx) = createTransaction(type)

        listOf(0, -5).forEach { amount ->
            tester
                .patch(
                    type.mutation,
                    tx.id!!,
                    "amount" to money(amount, "USD"),
                )
                .assertError(
                    ErrorType.BAD_REQUEST,
                    ErrorCode.NON_POSITIVE_AMOUNT,
                )
        }

        assertEquals(Money(100, Currency.USD), tester.getTransactionAmount(tx))
    }

    @Test
    fun patchExpense_incomeId_returnsNotFoundAndUnchanged() {
        val account = tester.createAccount(
            Account("Destination", Money(500, Currency.USD)),
        )
        val income = tester.deposit(account.id!!, 200.0, "USD")

        tester
            .patch("patchExpense", income.id!!, "amount" to money(50, "USD"))
            .assertError(ErrorType.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND)

        assertEquals(
            Money(700, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun patchIncome_expenseId_returnsNotFoundAndUnchanged() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )
        val expense = tester.withdraw(account.id!!, 100.0, "USD")

        tester
            .patch("patchIncome", expense.id!!, "amount" to money(50, "USD"))
            .assertError(ErrorType.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND)

        assertEquals(
            Money(900, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @Test
    fun patchTransfer_expenseId_returnsNotFoundAndUnchanged() {
        val account = tester.createAccount(
            Account("Source", Money(1000, Currency.USD)),
        )
        val expense = tester.withdraw(account.id!!, 100.0, "USD")

        tester
            .patch(
                "patchTransfer",
                expense.id!!,
                "amount" to money(50, "USD"),
            )
            .assertError(ErrorType.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND)

        assertEquals(
            Money(900, Currency.USD),
            tester.getAccount(account.id!!).balance,
        )
    }

    @ParameterizedTest
    @EnumSource(TransactionType::class)
    fun patch_nonExistingId_returnsError(type: TransactionType) {
        tester
            .patch(type.mutation, 999999, "amount" to money(50, "USD"))
            .assertError(ErrorType.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND)
    }

    /** The instant of the back-dated inputs, as the API returns it. */
    private val backdated = "2026-01-02T03:04:05Z"
    private val backdatedInput = "2026-01-02T10:04:05+07:00"

    private val TransactionType.mutation
        get() = "patch" + name.lowercase().replaceFirstChar(Char::titlecase)

    /** The patch argument that moves the account [amount] leaves or enters. */
    private val TransactionType.accountArgument
        get() = if (this == TransactionType.INCOME) {
            "toAccountId"
        } else {
            "fromAccountId"
        }

    /**
     * Creates a 100 USD transaction of [type] with category
     * "Kept Category" and description "Kept".
     */
    private fun createTransaction(
        type: TransactionType,
    ): Pair<Transaction, Category> {
        val category = tester.createCategory("Kept Category")
        val from = tester.createAccount(
            Account("From", Money(1000, Currency.USD)),
        )
        val to = tester.createAccount(
            Account("To", Money(1000, Currency.USD)),
        )
        val tx = when (type) {
            TransactionType.EXPENSE ->
                tester.withdraw(from.id!!, 100.0, "USD", category.id, "Kept")
            TransactionType.INCOME ->
                tester.deposit(to.id!!, 100.0, "USD", category.id, "Kept")
            TransactionType.TRANSFER ->
                tester.transfer(
                    from.id!!,
                    to.id!!,
                    100.0,
                    "USD",
                    categoryId = category.id,
                    description = "Kept",
                )
        }
        return tx to category
    }

    private fun HttpGraphQlTester.getOccurredAt(id: Long): String =
        this.documentName("getTransaction")
            .variable("id", id)
            .execute()
            .path("transaction.occurredAt")
            .entity<String>()
            .get()

    private fun HttpGraphQlTester.getTransactionAmount(tx: Transaction) =
        this.documentName("getTransaction")
            .variable("id", tx.id!!)
            .execute()
            .path("transaction.amount")
            .entity<Money>()
            .get()

    private fun GraphQlTester.Response.assertError(
        type: ErrorType,
        code: ErrorCode,
    ) {
        this.errors().satisfy { errors ->
            assertEquals(1, errors.size)
            val extensions = errors.first().extensions
            assertEquals(type.name, extensions["classification"])
            assertEquals(code.name, extensions["code"])
        }
    }

    private fun HttpGraphQlTester.assertNotExist(id: Long) {
        this.documentName("getTransaction")
            .variable("id", id)
            .execute()
            .path("transaction")
            .valueIsNull()
    }
}
