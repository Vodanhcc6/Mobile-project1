package com.example.hcmusroommap.state

import com.example.hcmusroommap.domain.model.*
import com.example.hcmusroommap.domain.FilterCriteria
import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.testDate
import org.junit.Assert.*
import org.junit.Test

class MapReducerTest {
    private val reducer = MapReducer(realCampus())
    private val slot = TimeSlot(testDate, 1, 1)
    private fun initial() = reducer.initial(slot, emptyList())

    @Test fun pinsOnlyChangeTheirRoomAndEqualGlobalRemovesThePin() {
        val initial = initial().copy(selectedIds = listOf("E401", "I62"))
        val ownSlot = TimeSlot(testDate.plusDays(1), 3, 5)
        val pinned = reducer.setRoomSlot(initial, "E401", ownSlot)
        assertEquals(initial.selectedIds, pinned.selectedIds)
        assertEquals(ownSlot, pinned.slotOf("E401"))
        assertEquals(slot, pinned.slotOf("I62"))
        assertSame(initial.statusMap, pinned.statusMap)
        assertEquals(initial, reducer.setRoomSlot(pinned, "E401", slot))
        assertSame(initial, reducer.setRoomSlot(initial, "unknown", ownSlot))
    }

    @Test fun globalChangePrunesOnlyUnpinnedRooms() {
        val pinned = reducer.setRoomSlot(initial().copy(selectedIds = listOf("E401", "I62")),
            "E401", TimeSlot(testDate.plusDays(1), 2, 4))
        val bookings = listOf("E401", "I62").map { Booking(it, testDate, 8, 8, BookingOwner.OTHER, "Test") }
        val result = reducer.withSlot(pinned, TimeSlot(testDate, 8, 8), bookings)
        assertEquals(listOf("E401"), result.state.selectedIds)
        assertEquals(pinned.roomSlots, result.state.roomSlots)
        assertEquals(listOf(Effect.SelectionPruned(listOf("I62"))), result.effects)
        assertEquals(RoomStatus.BOOKED, result.state.statusMap["E401"])
    }

    @Test fun selectionAndInfoUseOwnSlotWhileFilterAndDeselectionRulesStayTheSame() {
        val bookings = listOf(Booking("E401", testDate, 1, 1, BookingOwner.OTHER, "Test"))
        val busy = reducer.initial(slot, bookings)
        val ownSlot = TimeSlot(testDate.plusDays(1), 2, 4)
        val pinned = reducer.setRoomSlot(busy, "E401", ownSlot)
        assertEquals(listOf("E401"), reducer.toggleRoom(pinned, "E401", bookings).state.selectedIds)
        val filtered = reducer.toggleRoom(pinned.copy(matchingIds = emptySet()), "E401", bookings)
        assertTrue(filtered.state.selectedIds.isEmpty())
        assertEquals(listOf(Effect.ShowRoomInfo("E401", RoomStatus.FREE)), filtered.effects)
        val ownBusy = bookings + Booking("E401", ownSlot.date, 3, 3, BookingOwner.OTHER, "Test")
        val blocked = reducer.toggleRoom(pinned, "E401", ownBusy)
        assertEquals(listOf(Effect.ShowRoomInfo("E401", RoomStatus.BOOKED)), blocked.effects)
        assertTrue(reducer.toggleRoom(pinned.copy(selectedIds = listOf("E401"), matchingIds = emptySet()),
            "E401", ownBusy).state.selectedIds.isEmpty())
    }

    @Test fun togglePreservesOrderStatusAndNeverDuplicates() {
        val initial = initial()
        var state = reducer.toggleRoom(initial, "E401", emptyList()).state
        state = reducer.toggleRoom(state, "I62", emptyList()).state
        assertEquals(listOf("E401", "I62"), state.selectedIds)
        state = reducer.toggleRoom(state, "E401", emptyList()).state
        state = reducer.toggleRoom(state, "E401", emptyList()).state
        assertEquals(listOf("I62", "E401"), state.selectedIds)
        repeat(100) { i ->
            state = reducer.toggleRoom(state, "B44", emptyList()).state
            assertEquals(i % 2 == 0, "B44" in state.selectedIds)
            assertEquals(state.selectedIds.size, state.selectedIds.distinct().size)
            assertSame(initial.statusMap, state.statusMap)
        }
    }

    @Test fun emptyCombinedFiltersKeepSelectionDetailAndExpandedSheet() {
        val selected = reducer.toggleRoom(initial(), "E401", emptyList()).state.copy(sheetExpanded = true)
        val filtered = reducer.setFilter(selected, FilterCriteria(buildingIds = setOf("I"),
            types = setOf(RoomType.COMPUTER_LAB), statuses = setOf(RoomStatus.BOOKED), query = "i6"))
        assertTrue(filtered.matchingIds!!.isEmpty())
        assertEquals(selected.copy(filter = filtered.filter, matchingIds = emptySet()), filtered)
        assertEquals(selected, reducer.setFilter(filtered, FilterCriteria()))
    }

    @Test fun blockedStatusesEmitInfoAndOnlyChangeDetail() {
        for (status in listOf(RoomStatus.BOOKED, RoomStatus.MINE, RoomStatus.UNAVAILABLE)) {
            val state = initial().let { it.copy(statusMap = it.statusMap + ("E401" to status)) }
            val result = reducer.toggleRoom(state, "E401", emptyList())
            assertEquals(state.copy(detailRoomId = "E401"), result.state)
            assertEquals(listOf(Effect.ShowRoomInfo("E401", status)), result.effects)
            val selected = state.copy(selectedIds = listOf("E401"))
            assertTrue(reducer.toggleRoom(selected, "E401", emptyList()).state.selectedIds.isEmpty())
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
        assertEquals(filtered.copy(detailRoomId = "E401"), reducer.toggleRoom(filtered, "E401", emptyList()).state)
        assertTrue(reducer.toggleRoom(filtered.copy(selectedIds = listOf("E401")), "E401", emptyList()).state.selectedIds.isEmpty())
    }

    @Test fun filtersMatchEachCriterionAndCombineWithAnd() {
        val campus = realCampus()
        val state = reducer.initial(slot, listOf(Booking("I62", testDate, 1, 1, BookingOwner.OTHER, "Test")))
        val building = reducer.setFilter(state, FilterCriteria(buildingIds = setOf("I")))
        assertEquals(campus.building("I")!!.rooms.map { it.id }.toSet(), building.matchingIds)
        val type = reducer.setFilter(state, FilterCriteria(types = setOf(RoomType.COMPUTER_LAB)))
        assertEquals(campus.allRooms.filter { it.type == RoomType.COMPUTER_LAB }.map { it.id }.toSet(), type.matchingIds)
        val status = reducer.setFilter(state, FilterCriteria(statuses = setOf(RoomStatus.BOOKED)))
        assertEquals(setOf("I62"), status.matchingIds)
        val query = reducer.setFilter(state, FilterCriteria(query = " i6 "))
        assertEquals((1..6).map { "I6$it" }.toSet(), query.matchingIds)
        val combined = reducer.setFilter(state, FilterCriteria(setOf("I"), setOf(RoomType.COMPUTER_LAB), setOf(RoomStatus.BOOKED), "i6"))
        assertEquals(setOf("I62"), combined.matchingIds)
        assertTrue(reducer.setFilter(state, combined.filter.copy(buildingIds = setOf("E"))).matchingIds!!.isEmpty())
        assertNull(reducer.setFilter(combined, FilterCriteria()).matchingIds)
        assertNull(reducer.setFilter(combined, FilterCriteria(query = "  ")).matchingIds)
    }

    @Test fun filtersPreserveSelectionAndRemovalOnlyRemovesRequestedRoom() {
        val state = initial().copy(selectedIds = listOf("E401", "I62"))
        val filtered = reducer.setFilter(state, FilterCriteria(buildingIds = setOf("I")))
        assertEquals(state.selectedIds, filtered.selectedIds)
        assertFalse("E401" in filtered.matchingIds!!)
        val removed = reducer.removeSelected(filtered, "E401")
        assertEquals(listOf("I62"), removed.selectedIds)
        assertSame(filtered.statusMap, removed.statusMap)
        assertEquals(removed, reducer.removeSelected(removed, "unknown"))
    }

    @Test fun freeAndBookedTapsSetDetailAndUnknownIdsAreIgnored() {
        val state = initial()
        val free = reducer.toggleRoom(state, "E401", emptyList()).state
        assertEquals("E401", free.detailRoomId)
        assertEquals(listOf("E401"), free.selectedIds)
        val booked = free.copy(statusMap = free.statusMap + ("I62" to RoomStatus.BOOKED))
        val result = reducer.toggleRoom(booked, "I62", emptyList())
        assertEquals("I62", result.state.detailRoomId)
        assertEquals(booked.selectedIds, result.state.selectedIds)
        assertEquals("E401", reducer.setDetailRoom(result.state, "E401").detailRoomId)
        assertSame(state, reducer.setDetailRoom(state, "unknown"))
        assertSame(state, reducer.toggleRoom(state, "unknown", emptyList()).state)
    }
}
