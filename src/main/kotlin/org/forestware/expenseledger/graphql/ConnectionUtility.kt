package org.forestware.expenseledger.graphql

import org.springframework.data.domain.OffsetScrollPosition
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.ScrollPosition
import org.springframework.graphql.data.query.ScrollSubrange

fun ScrollSubrange.toPageable(): PageRequest {
    val position = this.position()
        .orElse(ScrollPosition.offset()) as OffsetScrollPosition
    val limit = this.count().orElse(20)

    val offset =
        if (position.isInitial) 0 else (position.offset / limit).toInt()
    val pageNumber = if (limit > 0) offset / limit else 0

    return PageRequest.of(pageNumber, limit)
}
