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
import com.example.hcmusroommap.domain.StatusResolver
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
    private fun quietRepository(): CampusRepository {
        val json = JSONObject(campusJson())
        val buildings = json.getJSONArray("buildings")
        for (i in 0 until buildings.length()) buildings.getJSONObject(i).put("busyRate", 0.0)
        return CampusRepository(json.toString(), BookingGenerator(), testDate)
    }

    private fun effectFrom(vm: MapViewModel, action: () -> Unit): Effect = runBlocking {
        val effect = async(start = CoroutineStart.UNDISPATCHED) { vm.effects.first() }
        action()
        withTimeout(1000) { effect.await() }
    }

    @Test fun differentRoomSlotsAreBookedIndividuallyAndOnlyDetailPinRemains() {
        val saved = SavedStateHandle()
        val time = clock("2026-11-25T06:45:00Z")
        val vm = MapViewModel(quietRepository(), time, saved)
        val global = vm.state.value
        val first = TimeSlot(testDate.plusDays(1), 2, 4)
        val second = TimeSlot(testDate.plusDays(2), 7, 9)
        vm.toggleRoom("E401")
        vm.setRoomSlot("E401", first)
        vm.toggleRoom("I62")
        vm.setRoomSlot("I62", second)
        assertEquals(global.slot, vm.state.value.slot)
        assertEquals(global.statusMap, vm.state.value.statusMap)
        assertEquals(global.occupancy, vm.state.value.occupancy)
        assertEquals(global.campusOccupancy, vm.state.value.campusOccupancy)
        assertEquals(Effect.BookingCompleted(listOf("E401" to first, "I62" to second)), effectFrom(vm, vm::bookSelected))
        assertTrue(vm.state.value.selectedIds.isEmpty())
        assertTrue(vm.state.value.selectedStatuses.isEmpty())
        assertEquals(mapOf("I62" to second), vm.state.value.roomSlots)
        assertEquals(RoomStatus.MINE, vm.state.value.detailStatus)
        for ((id, slot) in mapOf("E401" to first, "I62" to second)) {
            val booking = vm.repository.bookingsFor(id).single()
            assertEquals(slot.date, booking.date)
            assertEquals(slot.startPeriod, booking.startPeriod)
            assertEquals(slot.endPeriod, booking.endPeriod)
            assertEquals(BookingOwner.ME, booking.owner)
        }
        assertEquals(global.statusMap, vm.state.value.statusMap)
        assertEquals(listOf(vm.repository.bookingsFor("E401").single(), vm.repository.bookingsFor("I62").single()),
            vm.state.value.myBookings)
        val copy = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })
        val restored = MapViewModel(quietRepository(), time, copy)
        assertEquals(vm.state.value, restored.state.value)
        assertEquals(vm.state.value.myBookings, restored.repository.myBookings())
        val laterCopy = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })
        val later = MapViewModel(quietRepository(), clock("2026-11-27T06:45:00Z"), laterCopy)
        assertEquals(listOf(vm.repository.bookingsFor("I62").single()), later.state.value.myBookings)

        val other = restored.state.value.statusMap.entries.first {
            it.value == RoomStatus.FREE && it.key !in listOf("E401", "I62")
        }.key
        restored.toggleRoom(other)
        val selection = restored.state.value.selectedIds
        assertNotEquals("E401", restored.state.value.detailRoomId)
        assertFalse(restored.state.value.sheetExpanded)
        restored.openBooking("E401", first)
        assertEquals("E401", restored.state.value.detailRoomId)
        assertEquals(first, restored.state.value.slotOf("E401"))
        assertEquals(RoomStatus.MINE, restored.state.value.detailStatus)
        assertEquals((1..12).map {
            if (it in first.startPeriod..first.endPeriod) RoomStatus.MINE else RoomStatus.FREE
        }, restored.state.value.detailPeriods)
        assertEquals(selection, restored.state.value.selectedIds)
        assertTrue(restored.state.value.sheetExpanded)
    }

    @Test fun commonPinnedSlotIsCarriedByBookingCompleted() {
        val vm = MapViewModel(quietRepository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        val slot = TimeSlot(testDate.plusDays(1), 3, 5)
        for (id in listOf("E401", "I62")) { vm.toggleRoom(id); vm.setRoomSlot(id, slot) }
        assertEquals(Effect.BookingCompleted(listOf("E401" to slot, "I62" to slot)), effectFrom(vm, vm::bookSelected))
    }

    @Test fun threeSelectedRoomsProduceThreeBookingEntriesInOneCall() {
        val vm = MapViewModel(quietRepository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        val slot = TimeSlot(testDate.plusDays(1), 3, 5)
        vm.setSlot(slot)
        val ids = vm.state.value.statusMap.filterValues { it == RoomStatus.FREE }.keys.take(3).reversed()
        assertEquals(3, ids.size)
        ids.forEach(vm::toggleRoom)
        assertEquals(Effect.BookingCompleted(ids.map { vm.repository.campus.roomById(it)!!.code to slot }),
            effectFrom(vm, vm::bookSelected))
        assertEquals(ids.sorted(), vm.state.value.myBookings.map { it.roomId })
        assertEquals(3, vm.repository.myBookings().size)
    }

    @Test fun upcomingBookingsExcludePastDeduplicateAndSortWithoutDetailRoom() {
        val repo = quietRepository()
        repo.addMyBookings(listOf("E401"), TimeSlot(testDate.minusDays(1), 1, 2), "Past")
        val later = TimeSlot(testDate.plusDays(2), 1, 2)
        val latePeriod = TimeSlot(testDate.plusDays(1), 7, 9)
        val earlyPeriod = TimeSlot(testDate.plusDays(1), 2, 4)
        repo.addMyBookings(listOf("E401"), later, "Later")
        repo.addMyBookings(listOf("E401"), latePeriod, "Late period")
        repo.addMyBookings(listOf("I62", "E401"), earlyPeriod, "Early period")
        repo.addMyBookings(listOf("E401"), earlyPeriod, "Duplicate with different purpose")
        repo.addMyBookings(listOf("I62"), TimeSlot(testDate, 1, 1), "Today")
        val snapshot = repo.myBookings()
        val vm = MapViewModel(repo, clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        val expected = listOf(snapshot[6], snapshot[4], snapshot[3], snapshot[2], snapshot[1])
        assertNull(vm.state.value.detailRoomId)
        assertEquals(expected, vm.state.value.myBookings)
        repo.addMyBookings(listOf("I62"), later, "Another booking")
        assertEquals(7, snapshot.size)
        vm.setSheetExpanded(true)
        assertEquals(expected + repo.myBookings().last(), vm.state.value.myBookings)
    }

    @Test fun openBookingIgnoresUnknownRoomAndInvalidDatesAndUnpinsGlobalSlot() {
        val vm = MapViewModel(quietRepository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        vm.toggleRoom("I62")
        val before = vm.state.value
        vm.openBooking("unknown", TimeSlot(testDate, 1, 1))
        vm.openBooking("E401", TimeSlot(testDate.minusDays(1), 1, 1))
        vm.openBooking("E401", TimeSlot(testDate.plusDays(14), 1, 1))
        assertSame(before, vm.state.value)
        val lastDay = TimeSlot(testDate.plusDays(13), 12, 12)
        vm.openBooking("E401", lastDay)
        assertEquals("E401", vm.state.value.detailRoomId)
        assertEquals(lastDay, vm.state.value.slotOf("E401"))
        assertEquals(before.selectedIds, vm.state.value.selectedIds)
        assertTrue(vm.state.value.sheetExpanded)
        vm.openBooking("E401", before.slot)
        assertFalse("E401" in vm.state.value.roomSlots)
        assertEquals(before.slot, vm.state.value.slotOf("E401"))
        assertEquals(before.selectedIds, vm.state.value.selectedIds)
    }

    @Test fun globalChangeKeepsPinnedAndPrunesUnpinnedSelection() {
        val repo = quietRepository()
        val vm = MapViewModel(repo, clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        vm.toggleRoom("E401")
        val ownSlot = TimeSlot(testDate.plusDays(1), 2, 3)
        vm.setRoomSlot("E401", ownSlot)
        vm.toggleRoom("I62")
        val global = TimeSlot(testDate, 9, 10)
        repo.addMyBookings(listOf("E401", "I62"), global, "Conflict")
        assertEquals(Effect.SelectionPruned(listOf("I62")), effectFrom(vm) { vm.setSlot(global) })
        assertEquals(listOf("E401"), vm.state.value.selectedIds)
        assertEquals(ownSlot, vm.state.value.slotOf("E401"))
        assertEquals(RoomStatus.MINE, vm.state.value.statusMap["E401"])
        assertEquals(RoomStatus.FREE, vm.state.value.selectedStatuses["E401"])
    }

    @Test fun busyAtOwnSlotBlocksWholeBookingWithoutChangingStateOrBookings() {
        val vm = MapViewModel(repository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        val conflict = vm.repository.bookings.first { it.date > testDate &&
            vm.state.value.statusMap[it.roomId] == RoomStatus.FREE }
        val other = vm.state.value.statusMap.entries.first { it.value == RoomStatus.FREE && it.key != conflict.roomId }.key
        vm.toggleRoom(other)
        vm.toggleRoom(conflict.roomId)
        vm.setRoomSlot(conflict.roomId, TimeSlot(conflict.date, conflict.startPeriod, conflict.endPeriod))
        assertEquals(RoomStatus.BOOKED, vm.state.value.selectedStatuses[conflict.roomId])
        assertEquals(RoomStatus.BOOKED, vm.state.value.detailStatus)
        val before = vm.state.value
        val bookings = vm.repository.bookings
        assertEquals(Effect.BookingBlocked(listOf(conflict.roomId)), effectFrom(vm, vm::bookSelected))
        assertSame(before, vm.state.value)
        assertEquals(bookings, vm.repository.bookings)
        assertEquals(2, vm.state.value.selectedIds.size)
    }

    @Test fun bookingRechecksAvailabilityEvenWhenCachedSelectedStatusWasFree() {
        val repo = quietRepository()
        val vm = MapViewModel(repo, clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        vm.toggleRoom("E401")
        val slot = TimeSlot(testDate.plusDays(1), 2, 4)
        vm.setRoomSlot("E401", slot)
        vm.toggleRoom("I62")
        repo.addMyBookings(listOf("E401"), slot, "Conflict")
        val before = vm.state.value
        val bookings = repo.bookings
        assertEquals(Effect.BookingBlocked(listOf("E401")), effectFrom(vm, vm::bookSelected))
        assertSame(before, vm.state.value)
        assertEquals(bookings, repo.bookings)
    }

    @Test fun anyPastRoomSlotRejectsAllRoomsEvenWithFutureGlobalSlot() {
        val vm = MapViewModel(quietRepository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        vm.setSlot(TimeSlot(testDate.plusDays(1), 1, 1))
        vm.toggleRoom("E401")
        vm.setRoomSlot("E401", TimeSlot(testDate, 1, 7))
        vm.toggleRoom("I62")
        val before = vm.state.value
        assertEquals(Effect.PastSlotRejected, effectFrom(vm, vm::bookSelected))
        assertSame(before, vm.state.value)
        assertTrue(vm.repository.bookings.isEmpty())
    }

    @Test fun pastGlobalSlotDoesNotBlockFuturePinnedRoom() {
        val vm = MapViewModel(quietRepository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        vm.setSlot(TimeSlot(testDate.minusDays(1), 1, 1))
        vm.setDetailRoom("E401")
        val slot = TimeSlot(testDate.plusDays(1), 2, 3)
        vm.setRoomSlot("E401", slot)
        vm.toggleRoom("E401")
        assertEquals(Effect.BookingCompleted(listOf("E401" to slot)), effectFrom(vm, vm::bookSelected))
    }

    @Test fun globalBusyRoomCanBeSelectedAtFreePinAndDetailPeriodsFollowItsDate() {
        val vm = MapViewModel(repository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        val room = vm.repository.campus.allRooms.first { room ->
            vm.state.value.statusMap[room.id] == RoomStatus.BOOKED && (1..12).any {
                StatusResolver.status(room, TimeSlot(testDate.plusDays(1), it, it), vm.repository.bookings) == RoomStatus.FREE
            }
        }
        val period = (1..12).first {
            StatusResolver.status(room, TimeSlot(testDate.plusDays(1), it, it), vm.repository.bookings) == RoomStatus.FREE
        }
        val slot = TimeSlot(testDate.plusDays(1), period, period)
        vm.setDetailRoom(room.id)
        vm.setRoomSlot(room.id, slot)
        assertEquals((1..12).map {
            StatusResolver.status(room, TimeSlot(slot.date, it, it), vm.repository.bookings)
        }, vm.state.value.detailPeriods)
        assertEquals(RoomStatus.FREE, vm.state.value.detailStatus)
        vm.toggleRoom(room.id)
        assertEquals(listOf(room.id), vm.state.value.selectedIds)
        assertEquals(RoomStatus.FREE, vm.state.value.selectedStatuses[room.id])
        assertEquals(RoomStatus.BOOKED, vm.state.value.statusMap[room.id])
    }

    @Test fun orphanPinsDropWhileSelectedOrDetailPinsStayAndEqualGlobalUnpins() {
        val saved = SavedStateHandle()
        val vm = MapViewModel(quietRepository(), clock("2026-11-25T06:45:00Z"), saved)
        val pin = TimeSlot(testDate.plusDays(1), 3, 5)
        vm.setDetailRoom("E401")
        vm.setRoomSlot("E401", pin)
        vm.setDetailRoom("I62")
        assertTrue(vm.state.value.roomSlots.isEmpty())
        vm.setRoomSlot("I62", pin)
        vm.toggleRoom("I62")
        vm.setDetailRoom("E401")
        assertEquals(mapOf("I62" to pin), vm.state.value.roomSlots)
        vm.removeSelected("I62")
        assertTrue(vm.state.value.roomSlots.isEmpty())
        vm.setRoomSlot("E401", pin)
        vm.toggleRoom("E401")
        vm.setRoomSlot("E401", vm.state.value.slot)
        assertTrue(vm.state.value.roomSlots.isEmpty())
        assertEquals(listOf("E401"), vm.state.value.selectedIds)
        assertTrue(saved.get<ArrayList<String>>(MapViewModel.ROOM_SLOTS)!!.isEmpty())
    }

    @Test fun invalidDatesAndUnknownRoomsAreIgnoredAndLastDayIsAllowed() {
        val vm = MapViewModel(quietRepository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        vm.setDetailRoom("E401")
        val before = vm.state.value
        vm.setRoomSlot("E401", TimeSlot(testDate.minusDays(1), 1, 1))
        vm.setRoomSlot("E401", TimeSlot(testDate.plusDays(14), 1, 1))
        vm.setRoomSlot("unknown", TimeSlot(testDate, 1, 1))
        assertSame(before, vm.state.value)
        val last = TimeSlot(testDate.plusDays(13), 12, 12)
        vm.setRoomSlot("E401", last)
        assertEquals(last, vm.state.value.slotOf("E401"))
    }

    @Test fun pinsSurviveSaveRestoreAndBusyPinnedSelectionIsKept() {
        val handle = SavedStateHandle()
        val time = clock("2026-11-25T06:45:00Z")
        val first = MapViewModel(quietRepository(), time, handle)
        first.toggleRoom("E401")
        val pin = TimeSlot(testDate.plusDays(1), 2, 4)
        first.setRoomSlot("E401", pin)
        val encoded = "E401|${pin.date}|2|4"
        assertEquals(listOf(encoded), handle.get<ArrayList<String>>(MapViewModel.ROOM_SLOTS))
        val copy = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
        assertEquals(first.state.value, MapViewModel(quietRepository(), time, copy).state.value)
        handle[MapViewModel.ROOM_SLOTS] = arrayListOf(encoded, "garbage", "unknown|${pin.date}|1|1",
            "I62|bad-date|1|1", "I62|${pin.date}|0|13", "I62|${pin.date}|4|2", "I62|${pin.date}|1|1|extra")
        handle[MapViewModel.SELECTED] = arrayListOf("E401", "I62", "unknown")
        val repo = quietRepository()
        repo.addMyBookings(listOf("E401", "I62"), first.state.value.slot, "Global conflict")
        repo.addMyBookings(listOf("E401"), pin, "Own conflict")
        val restored = MapViewModel(repo, time, handle)
        assertEquals(mapOf("E401" to pin), restored.state.value.roomSlots)
        assertEquals(listOf("E401"), restored.state.value.selectedIds)
        assertEquals(RoomStatus.MINE, restored.state.value.selectedStatuses["E401"])
        val before = restored.state.value
        assertEquals(Effect.BookingBlocked(listOf("E401")), effectFrom(restored, restored::bookSelected))
        assertSame(before, restored.state.value)
    }

    @Test fun restoredPastPinIsKeptSoBookingRejectsItAfterDayChanges() {
        val saved = SavedStateHandle(mapOf(MapViewModel.SELECTED to arrayListOf("E401"),
            MapViewModel.ROOM_SLOTS to arrayListOf("E401|${testDate.minusDays(1)}|1|1")))
        val vm = MapViewModel(quietRepository(), clock("2026-11-25T06:45:00Z"), saved)
        assertEquals(listOf("E401"), vm.state.value.selectedIds)
        assertEquals(testDate.minusDays(1), vm.state.value.slotOf("E401").date)
        val before = vm.state.value
        assertEquals(Effect.PastSlotRejected, effectFrom(vm, vm::bookSelected))
        assertSame(before, vm.state.value)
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
        assertEquals(Effect.BookingCompleted(ids.map { it to before.slot }), effect)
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
