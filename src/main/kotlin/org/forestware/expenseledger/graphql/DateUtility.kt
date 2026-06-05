package org.forestware.expenseledger.graphql

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

fun String.toStartOfDay(): Instant {
    val offsetDateTime = OffsetDateTime.parse(this)
    val zoneId = offsetDateTime.offset
    return offsetDateTime.toLocalDate().atStartOfDay(zoneId).toInstant()
}

fun today(): Instant =
    LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
