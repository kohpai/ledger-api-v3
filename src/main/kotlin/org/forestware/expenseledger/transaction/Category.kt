package org.forestware.expenseledger.transaction

data class Category(val name: String)
class Category(val name: String) {
    override fun toString(): String =
        "Category(id=$id, name='$name')"
}
