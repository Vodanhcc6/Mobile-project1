package com.example.hcmusroommap.domain.model

import java.time.LocalTime

/** The NVC timetable, with start-inclusive and end-exclusive clock intervals. */
object Periods {
    /** Clock boundaries for a one-based teaching period. */
    data class Period(val number: Int, val start: LocalTime, val end: LocalTime)

    val table: List<Period> = listOf(
        "07:00" to "07:50", "07:50" to "08:40", "08:40" to "09:30",
        "09:40" to "10:30", "10:30" to "11:20", "11:20" to "12:10",
        "12:50" to "13:40", "13:40" to "14:30", "14:30" to "15:20",
        "15:30" to "16:20", "16:20" to "17:10", "17:10" to "18:00",
    ).mapIndexed { index, (start, end) ->
        Period(index + 1, LocalTime.parse(start), LocalTime.parse(end))
    }

    /** Returns the current or next period, including before school; null from 18:00. */
    fun currentPeriod(time: LocalTime): Int? = table.firstOrNull { time < it.end }?.number
}
