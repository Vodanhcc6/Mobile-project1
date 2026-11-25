package com.example.hcmusroommap.state

import com.example.hcmusroommap.domain.model.*
import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.testDate
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class SheetSummaryTest {
    private val campus = realCampus()
    private val state = MapReducer(campus).initial(TimeSlot(testDate, 1, 3), emptyList())
    // Read the real resource templates without loading Android, so wording regressions are caught.
    private val strings = object : SheetSummary.Strings {
        private val resources = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/values/strings.xml")).getElementsByTagName("string")
        private val templates = (0 until resources.length).associate {
            val node = resources.item(it)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
        private fun text(key: String, vararg args: Any) = templates.getValue(key).format(*args)
        override fun occupancy(scope: String?, used: Int, total: Int) =
            text("occupancy_summary", scope ?: text("campus_scope"), used, total)
        override fun room(room: Room, buildingName: String, status: RoomStatus) =
            text("room_summary", room.code, buildingName, room.floor, text("type_lecture"), room.capacity, text("status_free"))
        override fun multiple(count: Int, capacity: Int) = text("multi_summary", count, capacity)
    }

    @Test fun emptySelectionShowsCampusOccupancyAndSlot() {
        val summary = SheetSummary.from(state, campus, strings)
        assertEquals("Toàn trường: 0/180 phòng đang dùng", summary.text)
        assertTrue(summary.showSlot)
        assertFalse(summary.canBook)
    }
    @Test fun focusShowsBuildingOccupancy() {
        val booked = MapReducer(campus).initial(state.slot,
            listOf(Booking("E401", testDate, 1, 3, BookingOwner.OTHER, "Test"))).copy(focusedBuildingId = "E")
        assertEquals("Tòa E: 1/40 phòng đang dùng", SheetSummary.from(booked, campus, strings).text)
    }
    @Test fun singleSelectionShowsAllRoomFields() {
        val summary = SheetSummary.from(state.copy(selectedIds = listOf("E401")), campus, strings)
        assertEquals("E401 · Tòa E, tầng 4 · Lý thuyết · 80 chỗ · Trống", summary.text)
        assertFalse(summary.showSlot)
        assertTrue(summary.canBook)
    }
    @Test fun multipleSelectionTotalsCapacityEvenIfFilteredOut() {
        val summary = SheetSummary.from(state.copy(selectedIds = listOf("E401", "C35"), matchingIds = emptySet()), campus, strings)
        assertEquals("2 phòng đã chọn · tổng sức chứa 140", summary.text)
        assertTrue(summary.canBook)
        assertFalse(summary.showSlot)
    }
}
