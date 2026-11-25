package com.example.hcmusroommap.ui

import com.example.hcmusroommap.domain.model.Periods
import java.time.format.DateTimeFormatter

/** Shared, JVM-testable period wording; Vietnamese templates come from strings.xml. */
class PeriodLabels(private val labelTemplate: String, private val timesTemplate: String) {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    fun label(start: Int, end: Int): String {
        require(start in 1..12 && end in start..12)
        val range = if (start == end) start.toString() else "$start–$end"
        return labelTemplate.format(range)
    }

    fun withTimes(start: Int, end: Int): String = timesTemplate.format(label(start, end),
        Periods.table[start - 1].start.format(timeFormat), Periods.table[end - 1].end.format(timeFormat))
}
