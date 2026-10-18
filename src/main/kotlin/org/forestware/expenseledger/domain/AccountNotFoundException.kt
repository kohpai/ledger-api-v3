package org.forestware.expenseledger.domain

class AccountNotFoundException(id: Long) :
    RuntimeException("Account $id not found")
