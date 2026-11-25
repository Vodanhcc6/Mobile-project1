package com.example.hcmusroommap.state

import androidx.lifecycle.SavedStateHandle
import com.example.hcmusroommap.campusJson
import com.example.hcmusroommap.data.BookingGenerator
import com.example.hcmusroommap.data.CampusRepository
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.geometry.CameraSnapshot
import com.example.hcmusroommap.testDate
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class MapViewModelTest {
    private fun clock(utc: String) = Clock.fixed(Instant.parse(utc), ZoneId.of("Asia/Ho_Chi_Minh"))
    private fun repository() = CampusRepository(campusJson(), BookingGenerator(), testDate)

    @Test fun defaultSlotUsesInjectedClockAndTomorrowAfterSchool() {
        val current = MapViewModel(repository(), clock("2026-11-25T06:45:00Z"), SavedStateHandle())
        assertEquals(TimeSlot(testDate, 8, 8), current.state.value.slot)
        val evening = MapViewModel(repository(), clock("2026-11-25T11:00:00Z"), SavedStateHandle())
        assertEquals(TimeSlot(testDate.plusDays(1), 1, 1), evening.state.value.slot)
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
