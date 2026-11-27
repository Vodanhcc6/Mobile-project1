package com.example.hcmusroommap.state

import androidx.lifecycle.SavedStateHandle
import com.example.hcmusroommap.campusJson
import com.example.hcmusroommap.data.BookingGenerator
import com.example.hcmusroommap.data.CampusRepository
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.domain.FilterCriteria
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import com.example.hcmusroommap.geometry.CameraSnapshot
import com.example.hcmusroommap.ui.controls.FabPlacement
import com.example.hcmusroommap.ui.controls.FabPosition
import com.example.hcmusroommap.testDate
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.json.JSONObject

class MapViewModelTest {
    private fun clock(utc: String) = Clock.fixed(Instant.parse(utc), ZoneId.of("Asia/Ho_Chi_Minh"))
    private fun repository() = CampusRepository(campusJson(), BookingGenerator(), testDate)

    private fun effectFrom(vm: MapViewModel, action: () -> Unit): Effect = runBlocking {
        val effect = async(start = CoroutineStart.UNDISPATCHED) { vm.effects.first() }
        action()
        withTimeout(1000) { effect.await() }
    }

    @Test fun rapidRepeatedTapsKeepParityAndUniqueSavedRows() {
        val saved = SavedStateHandle()
        val time = clock("2026-11-25T06:45:00Z")
        val vm = MapViewModel(repository(), time, saved)
        val ids = vm.state.value.statusMap.filterValues { it == RoomStatus.FREE }.keys.take(2)
        vm.toggleRoom(ids.first())
        repeat(101) { index ->
            vm.toggleRoom(ids.last())
            val expected = if (index % 2 == 0) ids else ids.take(1)
            assertEquals(expected, vm.state.value.selectedIds)
            assertEquals(expected, saved.get<ArrayList<String>>(MapViewModel.SELECTED))
        }
        assertEquals(ids, MapViewModel(repository(), time, saved).state.value.selectedIds)
    }

    @Test fun leavingFocusPreservesCombinedEmptyFiltersSelectionAndSheetContent() {
        val vm = MapViewModel(repository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        val id = vm.state.value.statusMap.entries.first { it.value == RoomStatus.FREE }.key
        vm.toggleRoom(id)
        vm.setSheetExpanded(true)
        vm.focusBuilding("I")
        vm.setFilter(FilterCriteria(buildingIds = setOf("E"), types = setOf(RoomType.COMPUTER_LAB),
            statuses = setOf(RoomStatus.BOOKED), query = "Z99"))
        val before = vm.state.value
        assertTrue(before.matchingIds!!.isEmpty())
        assertEquals(listOf(id), before.selectedIds)
        vm.exitFocus()
        assertEquals(before.copy(focusedBuildingId = null), vm.state.value)
    }

    @Test fun bookingChangesStatusClearsSelectionIncrementsOccupancyAndKeepsDetail() {
        val vm = MapViewModel(repository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        val ids = vm.state.value.statusMap.filterValues { it == RoomStatus.FREE }.keys.take(2)
        ids.forEach(vm::toggleRoom)
        val before = vm.state.value
        val effect = effectFrom(vm, vm::bookSelected)
        assertEquals(Effect.BookingCompleted(ids, before.slot), effect)
        assertTrue(vm.state.value.selectedIds.isEmpty())
        ids.forEach { assertEquals(RoomStatus.MINE, vm.state.value.statusMap[it]) }
        assertEquals(before.campusOccupancy.used + 2, vm.state.value.campusOccupancy.used)
        assertEquals(ids.last(), vm.state.value.detailRoomId)
        assertEquals(RoomStatus.MINE, vm.state.value.detailPeriods[before.slot.startPeriod - 1])
        assertTrue(vm.state.value.detailHistory.any { it.owner == BookingOwner.ME && it.purpose == "Đặt phòng mẫu" })
        assertEquals(2, vm.repository.bookings.count { it.owner == BookingOwner.ME })
        vm.bookSelected()
        assertEquals(2, vm.repository.bookings.count { it.owner == BookingOwner.ME })
    }

    @Test fun pastDatePastPeriodAndAfterSchoolAreRejectedWithoutStateChanges() {
        for ((utc, slot) in listOf(
            "2026-11-25T06:45:00Z" to TimeSlot(testDate.minusDays(1), 12, 12),
            "2026-11-25T06:45:00Z" to TimeSlot(testDate, 1, 7),
            "2026-11-25T11:00:00Z" to TimeSlot(testDate, 12, 12))) {
            val vm = MapViewModel(repository(), clock(utc), SavedStateHandle())
            vm.setSlot(slot)
            val id = vm.state.value.statusMap.entries.first { it.value == RoomStatus.FREE }.key
            vm.toggleRoom(id)
            val before = vm.state.value
            assertEquals(Effect.PastSlotRejected, effectFrom(vm, vm::bookSelected))
            assertSame(before, vm.state.value)
            assertTrue(vm.repository.bookings.none { it.owner == BookingOwner.ME })
        }
    }

    @Test fun bookingsFilterDetailAndSheetRestoreIntoFreshRepositoryAndHandle() {
        val handle = SavedStateHandle()
        val time = clock("2026-11-25T06:45:00Z")
        val first = MapViewModel(repository(), time, handle)
        val id = first.state.value.statusMap.entries.first { it.value == RoomStatus.FREE }.key
        first.toggleRoom(id)
        first.bookSelected()
        first.setFilter(FilterCriteria(setOf("I", "E"), setOf(RoomType.COMPUTER_LAB), setOf(RoomStatus.MINE), "i6"))
        first.setSheetExpanded(true)
        val second = MapViewModel(repository(), time, handle)
        assertEquals(first.state.value, second.state.value)
        assertEquals(RoomStatus.MINE, second.state.value.statusMap[id])
        assertEquals(listOf("$id|2026-11-25|8|8"), handle.get<ArrayList<String>>(MapViewModel.BOOKINGS))
        val copy = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
        val third = MapViewModel(repository(), time, copy)
        assertEquals(first.state.value, third.state.value)
        // Reusing a live repository must not append the restored records twice.
        MapViewModel(third.repository, time, copy)
        assertEquals(1, third.repository.bookings.count { it.owner == BookingOwner.ME })
    }

    @Test fun setSlotPrunesAndEmitsCodesWhileKeepingDetail() {
        val vm = MapViewModel(repository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        val current = vm.state.value
        val candidate = vm.repository.bookings.first { it.date == testDate &&
            current.statusMap[it.roomId] == RoomStatus.FREE }
        vm.toggleRoom(candidate.roomId)
        val effect = effectFrom(vm) { vm.setSlot(TimeSlot(testDate, candidate.startPeriod, candidate.endPeriod)) }
        assertEquals(Effect.SelectionPruned(listOf(candidate.roomId)), effect)
        assertTrue(vm.state.value.selectedIds.isEmpty())
        assertEquals(candidate.roomId, vm.state.value.detailRoomId)
        assertEquals(RoomStatus.BOOKED, vm.state.value.statusMap[candidate.roomId])
    }

    @Test fun filteredSelectionRemovalAndDetailChangesUseSameState() {
        val vm = MapViewModel(repository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        val ids = vm.state.value.statusMap.filterValues { it == RoomStatus.FREE }.keys.take(2)
        ids.forEach(vm::toggleRoom)
        vm.setFilter(FilterCriteria(query = "Z99"))
        assertEquals(ids, vm.state.value.selectedIds)
        assertTrue(vm.state.value.matchingIds!!.isEmpty())
        vm.removeSelected(ids.first())
        vm.setDetailRoom(ids.first())
        assertEquals(listOf(ids.last()), vm.state.value.selectedIds)
        assertEquals(ids.first(), vm.state.value.detailRoomId)
        assertEquals(12, vm.state.value.detailPeriods.size)
        assertTrue(vm.state.value.detailHistory.size <= 20)
        assertEquals(vm.state.value.detailHistory.sortedWith(compareByDescending<com.example.hcmusroommap.domain.model.Booking> { it.date }
            .thenByDescending { it.startPeriod }.thenByDescending { it.endPeriod }), vm.state.value.detailHistory)
    }

    @Test fun defaultSlotUsesInjectedClockAndTomorrowAfterSchool() {
        val current = MapViewModel(repository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        assertEquals(TimeSlot(testDate, 8, 8), current.state.value.slot)
        assertEquals(218, current.state.value.campusOccupancy.total)
        assertEquals(9, current.state.value.occupancy.size)
        val evening = MapViewModel(repository(), clock("2026-11-25T11:00:00Z"), SavedStateHandle())
        assertEquals(TimeSlot(testDate.plusDays(1), 1, 1), evening.state.value.slot)
    }

    @Test fun sharedBuildingAndRoomIdKeepsSelectionFocusFiltersBookingsAndSavedStateSeparate() {
        // Guaranteed availability for this identity test; the asset's real rates are tested separately.
        val json = JSONObject(campusJson())
        val buildings = json.getJSONArray("buildings")
        for (i in 0 until buildings.length()) {
            val building = buildings.getJSONObject(i)
            if (building.optBoolean("singleRoom")) building.put("busyRate", 0.0)
        }
        fun freshRepository() = CampusRepository(json.toString(), BookingGenerator(), testDate)
        val handle = SavedStateHandle()
        val time = clock("2026-11-25T06:45:00Z")
        val first = MapViewModel(freshRepository(), time, handle)
        first.focusBuilding("GD1")
        assertTrue(first.state.value.selectedIds.isEmpty())
        first.toggleRoom("GD1")
        assertEquals(listOf("GD1"), first.state.value.selectedIds)
        assertEquals("GD1", first.state.value.detailRoomId)
        assertEquals("GD1", first.state.value.focusedBuildingId)
        first.setFilter(FilterCriteria(buildingIds = setOf("GD1"), query = "GD1"))
        assertEquals(setOf("GD1"), first.state.value.matchingIds)
        first.setFilter(first.state.value.filter.copy(query = "Giảng đường 1"))
        assertEquals(setOf("GD1"), first.state.value.matchingIds)
        val copy = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
        val restored = MapViewModel(freshRepository(), time, copy)
        assertEquals(first.state.value, restored.state.value)
        restored.exitFocus()
        assertEquals(listOf("GD1"), restored.state.value.selectedIds)
        assertEquals("GD1", restored.state.value.detailRoomId)
        restored.focusBuilding("GD2")
        assertEquals(listOf("GD1"), restored.state.value.selectedIds)
        restored.bookSelected()
        assertEquals("GD2", restored.state.value.focusedBuildingId)
        assertEquals("GD1", restored.state.value.detailRoomId)
        assertEquals(RoomStatus.MINE, restored.state.value.statusMap["GD1"])
        assertEquals(RoomStatus.FREE, restored.state.value.statusMap["GD2"])
        assertEquals(1, restored.state.value.occupancy.getValue("GD1").used)
        assertEquals(0, restored.state.value.occupancy.getValue("GD2").used)
        assertTrue(restored.state.value.selectedIds.isEmpty())
        val bookedCopy = SavedStateHandle(copy.keys().associateWith { copy.get<Any?>(it) })
        assertEquals(restored.state.value, MapViewModel(freshRepository(), time, bookedCopy).state.value)
    }

    @Test fun resetButtonPositionSurvivesNewViewModelWithSameHandle() {
        val saved = SavedStateHandle()
        val time = clock("2026-11-25T06:45:00Z")
        val first = MapViewModel(repository(), time, saved)
        assertEquals(FabPlacement.DEFAULT, first.resetButtonPosition)
        val position = FabPosition(0, 0.25f)
        first.saveResetButtonPosition(position)
        assertArrayEquals(floatArrayOf(0f, 0.25f), saved.get<FloatArray>(MapViewModel.RESET_FAB), 0f)
        assertEquals(position, MapViewModel(repository(), time, saved).resetButtonPosition)
        val copy = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })
        assertEquals(position, MapViewModel(repository(), time, copy).resetButtonPosition)
    }

    @Test fun selectionFocusSlotAndCameraSurviveNewViewModelWithSameHandle() {
        val saved = SavedStateHandle()
        val clock = clock("2026-11-25T06:45:00Z")
        val repository = repository()
        val first = MapViewModel(repository, clock, saved)
        first.withSlot(TimeSlot(testDate.plusDays(1), 3, 5))
        val ids = first.state.value.statusMap.filterValues { it == RoomStatus.FREE }.keys.take(3)
        assertEquals(3, ids.size)
        ids.forEach(first::toggleRoom)
        first.focusBuilding("I")
        val snapshot = CameraSnapshot(300f, 600f, 3f)
        first.saveCamera(snapshot)
        assertEquals(ids, saved.get<ArrayList<String>>(MapViewModel.SELECTED))
        val second = MapViewModel(repository, clock, saved)
        assertEquals(first.state.value, second.state.value)
        assertEquals(snapshot, second.cameraSnapshot)
        // Bundle-compatible values copied into a new handle also recover after process death.
        val copy = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })
        assertEquals(first.state.value, MapViewModel(repository(), clock, copy).state.value)
    }
}
