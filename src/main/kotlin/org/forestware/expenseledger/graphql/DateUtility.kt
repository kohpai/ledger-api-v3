package org.forestware.expenseledger.graphql

import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

fun String.toStartOfDay(): Instant {
    val offsetDateTime = toOffsetDateTime()
    val zoneId = offsetDateTime.offset
    return offsetDateTime.toLocalDate().atStartOfDay(zoneId).toInstant()
}

/** Parses an ISO-8601 date-time with offset, e.g. `2026-01-02T10:04:05Z`. */
fun String.toInstant(): Instant =
    toOffsetDateTime().toInstant()

private fun String.toOffsetDateTime(): OffsetDateTime =
    try {
        OffsetDateTime.parse(this)
    } catch (_: DateTimeParseException) {
        throw InvalidDateTimeException(
            "Invalid date-time '$this', expected ISO-8601 with offset",
        )
    }
