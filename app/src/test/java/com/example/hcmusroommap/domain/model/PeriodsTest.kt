package com.example.hcmusroommap.domain.model

import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

/** Checks the NVC timetable and selection at teaching and break boundaries. */
class PeriodsTest {
    @Test fun tableMatchesAllTwelveNvcPeriods() {
        assertEquals(listOf("07:00-07:50", "07:50-08:40", "08:40-09:30", "09:40-10:30",
            "10:30-11:20", "11:20-12:10", "12:50-13:40", "13:40-14:30",
            "14:30-15:20", "15:30-16:20", "16:20-17:10", "17:10-18:00"),
            Periods.table.map { "${it.start}-${it.end}" })
        assertEquals((1..12).toList(), Periods.table.map { it.number })
    }

    @Test fun currentPeriodUsesNextPeriodInBreaksAndNullAtSchoolEnd() {
        mapOf("06:00" to 1, "07:00" to 1, "07:20" to 1, "07:50" to 2,
            "09:30" to 4, "09:35" to 4, "09:40" to 4, "12:10" to 7, "12:30" to 7,
            "12:50" to 7, "15:20" to 10, "15:25" to 10, "17:59" to 12).forEach { (time, number) ->
            assertEquals(time, number, Periods.currentPeriod(LocalTime.parse(time)))
        }
        assertNull(Periods.currentPeriod(LocalTime.of(18, 0)))
        assertNull(Periods.currentPeriod(LocalTime.of(18, 30)))
    }
}
