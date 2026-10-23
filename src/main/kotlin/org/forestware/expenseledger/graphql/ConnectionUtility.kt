package org.forestware.expenseledger.graphql

import org.springframework.data.domain.OffsetScrollPosition
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.ScrollPosition
import org.springframework.data.domain.Sort
import org.springframework.graphql.data.query.ScrollSubrange

data class OrderInput(val property: String, val direction: Sort.Direction)

val defaultSort =
    listOf(OrderInput(property = "id", direction = Sort.Direction.ASC)).toSort()

/**
 * Takes the page size from [first] rather than [ScrollSubrange.count],
 * which drops a negative count as if it were absent.
 */
fun ScrollSubrange.toPageable(
    first: Int,
    sort: Sort = Sort.unsorted(),
): PageRequest {
    val position = this.position()
        .orElse(ScrollPosition.offset()) as OffsetScrollPosition
    val limit = first

    if (limit > 50) {
        throw TooManyRowsException(
            "Querying more than 50 rows at once is not allowed",
        )
    }
    if (limit < 1) {
        throw TooFewRowsException("Querying fewer than 1 row is not allowed")
    }

    val offset =
        if (position.isInitial) 0 else position.offset + 1
    val pageNumber = (offset / limit).toInt()

    return PageRequest.of(pageNumber, limit, sort)
}

fun List<OrderInput>.toSort(): Sort {
    val orders = this.map { Sort.Order(it.direction, it.property) }
    return Sort.by(orders)
}
