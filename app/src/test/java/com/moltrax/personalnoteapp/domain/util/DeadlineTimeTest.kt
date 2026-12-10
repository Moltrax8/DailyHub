package com.moltrax.personalnoteapp.domain.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DeadlineTimeTest {
    @Test fun pickerDayAndLocalDeadlineStayOnTheChosenDateAcrossUtcMidnight() {
        val chosen = LocalDate.of(2026, 12, 10)
        assertEquals(chosen, pickerDate(chosen.toPickerMillis()))
        val istanbul = deadlineMillis(chosen, 0, 15, ZoneId.of("Europe/Istanbul"))
        assertEquals(Instant.parse("2026-12-09T21:15:00Z").toEpochMilli(), istanbul)
        val newYork = deadlineMillis(chosen, 23, 15, ZoneId.of("America/New_York"))
        assertEquals(Instant.parse("2026-12-11T04:15:00Z").toEpochMilli(), newYork)
    }
}
