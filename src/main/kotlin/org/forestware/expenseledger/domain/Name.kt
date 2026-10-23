package org.forestware.expenseledger.domain

/**
 * This string as an account or category name: trimmed, and never blank.
 */
fun String.toName(): String {
    val name = trim()
    if (name.isEmpty()) {
        throw BlankNameException()
    }
    return name
}

class BlankNameException : RuntimeException("A name can't be blank")
