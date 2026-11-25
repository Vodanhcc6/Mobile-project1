package com.example.hcmusroommap.state

import com.example.hcmusroommap.domain.model.*
import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.testDate
import org.junit.Assert.*
import org.junit.Test

class MapReducerTest {
    private val reducer = MapReducer(realCampus())
    private val slot = TimeSlot(testDate, 1, 1)
    private fun initial() = reducer.initial(slot, emptyList())

    @Test fun togglePreservesOrderStatusAndNeverDuplicates() {
        val initial = initial()
        var state = reducer.toggleRoom(initial, "E401").state
        state = reducer.toggleRoom(state, "I62").state
        assertEquals(listOf("E401", "I62"), state.selectedIds)
        state = reducer.toggleRoom(state, "E401").state
        state = reducer.toggleRoom(state, "E401").state
        assertEquals(listOf("I62", "E401"), state.selectedIds)
        repeat(100) { i ->
            state = reducer.toggleRoom(state, "B44").state
            assertEquals(i % 2 == 0, "B44" in state.selectedIds)
            assertEquals(state.selectedIds.size, state.selectedIds.distinct().size)
            assertSame(initial.statusMap, state.statusMap)
        }
    }

    @Test fun blockedStatusesEmitInfoAndDoNotChangeState() {
        for (status in listOf(RoomStatus.BOOKED, RoomStatus.MINE, RoomStatus.UNAVAILABLE)) {
            val state = initial().let { it.copy(statusMap = it.statusMap + ("E401" to status)) }
            val result = reducer.toggleRoom(state, "E401")
            assertSame(state, result.state)
            assertEquals(listOf(Effect.ShowRoomInfo("E401", status)), result.effects)
            val selected = state.copy(selectedIds = listOf("E401"))
            assertTrue(reducer.toggleRoom(selected, "E401").state.selectedIds.isEmpty())
        }
    }

    @Test fun slotPrunesNewlyBookedRoomsAndReportsCodes() {
        val state = initial().copy(selectedIds = listOf("E401", "I62"))
        val bookings = listOf(Booking("E401", testDate, 7, 9, BookingOwner.OTHER, "Test"))
        val result = reducer.withSlot(state, TimeSlot(testDate, 8, 8), bookings)
        assertEquals(listOf("I62"), result.state.selectedIds)
        assertEquals(listOf(Effect.SelectionPruned(listOf("E401"))), result.effects)
        assertEquals(RoomStatus.BOOKED, result.state.statusMap["E401"])
        assertEquals(1, result.state.occupancy.getValue("E").used)
        assertEquals(1, result.state.campusOccupancy.used)
    }

    @Test fun focusExitAndFilteredRoomPolicy() {
        val initial = initial()
        assertEquals("E", reducer.focusBuilding(initial, "E").focusedBuildingId)
        assertNull(reducer.exitFocus(reducer.focusBuilding(initial, "I")).focusedBuildingId)
        assertSame(initial, reducer.focusBuilding(initial, "unknown"))
        val filtered = initial.copy(matchingIds = emptySet())
        assertSame(filtered, reducer.toggleRoom(filtered, "E401").state)
        assertTrue(reducer.toggleRoom(filtered.copy(selectedIds = listOf("E401")), "E401").state.selectedIds.isEmpty())
    }
}
