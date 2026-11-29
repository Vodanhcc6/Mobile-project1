package com.example.hcmusroommap.state

import com.example.hcmusroommap.domain.model.*
import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.testDate
import com.example.hcmusroommap.ui.RoomLabels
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
        val roomLabels = RoomLabels(templates.getValue("named_room_code"), templates.getValue("room_summary"))
        override fun occupancy(scope: String?, used: Int, total: Int) =
            text("occupancy_summary", scope ?: text("campus_scope"), used, total)
        override fun room(room: Room, buildingName: String, status: RoomStatus) =
            roomLabels.summary(room, buildingName, text("type_lecture"), text("status_free"))
        override fun multiple(count: Int, capacity: Int) = text("multi_summary", count, capacity)
    }

    @Test fun emptySelectionShowsCampusOccupancyAndSlot() {
        val summary = SheetSummary.from(state, campus, strings)
        assertEquals("Toàn trường: 0/218 phòng đang dùng", summary.text)
        assertTrue(summary.showSlot)
        assertFalse(summary.canBook)
    }
    @Test fun focusShowsBuildingOccupancy() {
        val booked = MapReducer(campus).initial(state.slot,
            listOf(Booking("E401", testDate, 1, 3, BookingOwner.OTHER, "Test"))).copy(focusedBuildingId = "E")
        assertEquals("Tòa E: 1/30 phòng đang dùng", SheetSummary.from(booked, campus, strings).text)
    }
    @Test fun singleHallFocusAndSelectionUseDifferentSummaryScopes() {
        val focused = state.copy(focusedBuildingId = "GD1")
        assertEquals("Giảng đường 1: 0/1 phòng đang dùng", SheetSummary.from(focused, campus, strings).text)
        val selected = SheetSummary.from(focused.copy(selectedIds = listOf("GD1")), campus, strings)
        assertTrue(selected.text.startsWith("GD1 · Giảng đường 1"))
        assertTrue(selected.canBook)
        assertFalse(selected.showSlot)
        assertEquals(300, campus.roomById("GD1")!!.capacity)
    }

    @Test fun singleSelectionShowsAllRoomFields() {
        val summary = SheetSummary.from(state.copy(selectedIds = listOf("E401")), campus, strings)
        assertEquals("E401 · Tòa E, tầng 4 · Lý thuyết · 80 chỗ · Trống", summary.text)
        assertFalse(summary.showSlot)
        assertTrue(summary.canBook)
    }

    @Test fun singleSelectionUsesOwnStatus() {
        val statusStrings = object : SheetSummary.Strings {
            override fun occupancy(scope: String?, used: Int, total: Int) = "occupancy"
            override fun room(room: Room, buildingName: String, status: RoomStatus) = status.name
            override fun multiple(count: Int, capacity: Int) = "multiple"
        }
        val selected = state.copy(selectedIds = listOf("E401"), selectedStatuses = mapOf("E401" to RoomStatus.BOOKED))
        assertEquals("BOOKED", SheetSummary.from(selected, campus, statusStrings).text)
    }
    @Test fun multipleSelectionTotalsCapacityEvenIfFilteredOut() {
        val summary = SheetSummary.from(state.copy(selectedIds = listOf("E401", "C35"), matchingIds = emptySet()), campus, strings)
        assertEquals("2 phòng đã chọn · tổng sức chứa 140", summary.text)
        assertTrue(summary.canBook)
        assertFalse(summary.showSlot)
    }

    @Test fun namedRoomTitlesAndDescriptionsIncludeNameWithoutChangingTheCode() {
        val room = campus.roomById("I84")!!
        assertEquals("I84 · BM Hệ thống thông tin", strings.roomLabels.title(room))
        assertEquals("I84", room.code)
        assertEquals("I84 · BM Hệ thống thông tin · Tòa I, tầng 8 · Lý thuyết · 20 chỗ · Trống",
            SheetSummary.from(state.copy(selectedIds = listOf("I84")), campus, strings).text)
        assertEquals("I54 · Văn phòng khoa CNTT", strings.roomLabels.title(campus.roomById("I54")!!))
        assertEquals("I16", strings.roomLabels.title(campus.roomById("I16")!!))
        assertEquals("E401", strings.roomLabels.title(campus.roomById("E401")!!))
    }
}
