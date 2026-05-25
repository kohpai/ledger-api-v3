package org.forestware.expenseledger.domain.transaction

import jakarta.persistence.Entity
import jakarta.persistence.Id

@Entity
class Category(val name: String) {
    @Id
    val id: Long? = null

    override fun toString(): String =
        "Category(id=$id, name='$name')"
}
