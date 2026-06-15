package org.forestware.expenseledger.graphql

import java.time.Instant
import java.time.OffsetDateTime

fun String.toStartOfDay(): Instant {
    val offsetDateTime = OffsetDateTime.parse(this)
    val zoneId = offsetDateTime.offset
    return offsetDateTime.toLocalDate().atStartOfDay(zoneId).toInstant()
}
