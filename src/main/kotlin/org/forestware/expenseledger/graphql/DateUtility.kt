package org.forestware.expenseledger.graphql

import java.time.Instant
import java.time.OffsetDateTime

fun String.toStartOfDay(): Instant {
    val offsetDateTime = OffsetDateTime.parse(this)
    val zoneId = offsetDateTime.offset
    return offsetDateTime.toLocalDate().atStartOfDay(zoneId).toInstant()
}

/** Parses an ISO-8601 date-time with offset, e.g. `2026-01-02T10:04:05Z`. */
fun String.toInstant(): Instant =
    OffsetDateTime.parse(this).toInstant()
