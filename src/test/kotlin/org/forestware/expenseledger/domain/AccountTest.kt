package org.forestware.expenseledger.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class AccountTest {
    @Test
    fun setName_newName_nameChanged() {
        val account = Account("Test Account", Currency.USD)

        account.name = "Renamed"
        assertEquals("Renamed", account.name)
    }

    @Test
    fun constructor_paddedName_nameTrimmed() {
        val account = Account("  Wallet ", Currency.USD)

        assertEquals("Wallet", account.name)
    }

    @Test
    fun constructor_blankName_exceptionThrown() {
        assertThrows(BlankNameException::class.java) {
            Account(" \t ", Currency.USD)
        }
    }

    @Test
    fun setName_paddedName_nameTrimmed() {
        val account = Account("Test Account", Currency.USD)

        account.name = " Renamed  "
        assertEquals("Renamed", account.name)
    }

    @Test
    fun setName_blankName_exceptionThrown() {
        val account = Account("Test Account", Currency.USD)

        assertThrows(BlankNameException::class.java) { account.name = "  " }
        assertEquals("Test Account", account.name)
    }
}
