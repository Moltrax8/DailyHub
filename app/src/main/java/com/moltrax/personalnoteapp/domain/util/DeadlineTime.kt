package com.moltrax.personalnoteapp.domain.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Material date pickers represent calendar dates as UTC midnight, independently of the local zone. */
internal fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun pickerDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** The alarm uses the instant of the chosen date and time in the user's local zone. */
internal fun deadlineMillis(date: LocalDate, hour: Int, minute: Int, zone: ZoneId): Long =
    date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
