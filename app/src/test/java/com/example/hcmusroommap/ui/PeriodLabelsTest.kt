package com.example.hcmusroommap.ui

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class PeriodLabelsTest {
    private val resources = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/res/values/strings.xml")).getElementsByTagName("string")
    private val templates = (0 until resources.length).associate {
        val node = resources.item(it)
        node.attributes.getNamedItem("name").nodeValue to node.textContent
    }
    private fun text(key: String, vararg args: Any) = templates.getValue(key).format(*args)
    private val labels = PeriodLabels(templates.getValue("period_label"), templates.getValue("period_times"))

    @Test fun everySinglePeriodUsesOneNumber() {
        for (period in 1..12) assertEquals("Tiết $period", labels.label(period, period))
        assertEquals("Tiết 1 (07:00–07:50)", labels.withTimes(1, 1))
        assertEquals("Tiết 12 (17:10–18:00)", labels.withTimes(12, 12))
    }

    @Test fun multiplePeriodsKeepInclusiveRangeAndCorrectClockBoundaries() {
        assertEquals("Tiết 1–3", labels.label(1, 3))
        assertEquals("Tiết 1–3 (07:00–09:30)", labels.withTimes(1, 3))
        assertEquals("Tiết 6–7 (11:20–13:40)", labels.withTimes(6, 7))
        assertEquals("Tiết 1–12 (07:00–18:00)", labels.withTimes(1, 12))
    }

    @Test fun slotBookingHistoryAndInfoTemplatesUseSharedLabelWithoutRepeatingPeriod() {
        assertEquals("Hôm nay 25/11 · Tiết 1 (07:00–07:50)",
            text("slot_label", "Hôm nay 25/11", labels.withTimes(1, 1)))
        assertEquals("Đã đặt 2 phòng: E401 (Ngày mai 26/11 · Tiết 2–4), C35 (Ngày mai 26/11 · Tiết 12)",
            text("booking_completed", 2, "E401 (Ngày mai 26/11 · ${labels.label(2, 4)}), C35 (Ngày mai 26/11 · ${labels.label(12, 12)})"))
        assertEquals("25/11 · Tiết 1 · Đặt phòng mẫu · Bạn",
            text("history_row", "25/11", labels.label(1, 1), "Đặt phòng mẫu", "Bạn"))
        assertEquals("E401 · Đã đặt (Tiết 1–3)",
            text("room_booking_info", "E401", "Đã đặt", labels.label(1, 3)))
    }
}
