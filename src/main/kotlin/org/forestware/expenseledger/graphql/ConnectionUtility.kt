package org.forestware.expenseledger.graphql

import org.springframework.data.domain.OffsetScrollPosition
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.ScrollPosition
import org.springframework.data.domain.Sort
import org.springframework.graphql.data.query.ScrollSubrange

data class OrderInput(
    val property: String,
    val direction: Sort.Direction,
)

val defaultSort = listOf(OrderInput(property = "id", direction = Sort.Direction.ASC))

fun ScrollSubrange.toPageable(sort: Sort = Sort.unsorted()): PageRequest {
    val position = this.position()
        .orElse(ScrollPosition.offset()) as OffsetScrollPosition
    val limit = this.count().orElse(20)

    val offset =
        if (position.isInitial) 0 else (position.offset / limit).toInt()
    val pageNumber = if (limit > 0) offset / limit else 0

    return PageRequest.of(pageNumber, limit, sort)
}

fun List<OrderInput>.toSort(): Sort {
    val orders = this.map { input ->
        Sort.Order(
            input.direction,
            input.property
        )
    }
    return Sort.by(orders)
}
