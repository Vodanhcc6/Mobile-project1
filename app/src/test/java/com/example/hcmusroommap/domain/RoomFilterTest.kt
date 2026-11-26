package com.example.hcmusroommap.domain

import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.testDate
import org.junit.Assert.*
import org.junit.Test

/** U10: independent criteria, OR within sets, AND across criteria, and code search. */
class RoomFilterTest {
    private val campus = realCampus()
    private val statuses = StatusResolver.statusMap(campus, TimeSlot(testDate, 1, 3), emptyList()) +
        mapOf("I61" to RoomStatus.BOOKED, "I62" to RoomStatus.MINE)

    @Test fun emptyAndWhitespaceCriteriaMatchAll218Rooms() {
        assertEquals(218, matching(FilterCriteria()).size)
        assertEquals(218, matching(FilterCriteria(query = "  ")).size)
        assertFalse(FilterCriteria().isActive)
        assertFalse(FilterCriteria(query = "  ").isActive)
    }

    @Test fun eachCriterionMatchesAndSetsUseOr() {
        assertEquals(90, matching(FilterCriteria(buildingIds = setOf("I", "E"))).size)
        assertEquals(setOf("I61", "I62", "I63", "I64", "I65", "I66", "I55", "C23A"),
            matching(FilterCriteria(types = setOf(RoomType.COMPUTER_LAB))))
        assertEquals(17, matching(FilterCriteria(types = setOf(RoomType.LIBRARY, RoomType.HALL))).size)
        assertEquals(setOf("I61", "I62"), matching(FilterCriteria(statuses = setOf(RoomStatus.BOOKED, RoomStatus.MINE))))
        assertEquals(setOf("I74", "F210", "E305", "B52"), matching(FilterCriteria(statuses = setOf(RoomStatus.UNAVAILABLE))))
        assertEquals(212, matching(FilterCriteria(statuses = setOf(RoomStatus.FREE))).size)
        assertTrue(FilterCriteria(buildingIds = setOf("I")).isActive)
        assertTrue(FilterCriteria(types = setOf(RoomType.LAB)).isActive)
        assertTrue(FilterCriteria(statuses = setOf(RoomStatus.MINE)).isActive)
        assertTrue(FilterCriteria(query = "i6").isActive)
    }

    @Test fun queryIsTrimmedCaseInsensitiveAndMatchesSubstrings() {
        assertEquals((1..6).map { "I6$it" }.toSet(), matching(FilterCriteria(query = " i6 ")))
        assertEquals(setOf("C23A"), matching(FilterCriteria(query = "23a")))
        assertTrue(RoomFilter.matches(campus.roomById("E302")!!, RoomStatus.FREE, FilterCriteria(query = "302")))
    }

    @Test fun combinedCriteriaUseAndAndImpossibleCombinationIsEmpty() {
        val criteria = FilterCriteria(buildingIds = setOf("I"), types = setOf(RoomType.COMPUTER_LAB),
            statuses = setOf(RoomStatus.FREE), query = "i6")
        assertEquals(setOf("I63", "I64", "I65", "I66"), matching(criteria))
        assertTrue(matching(FilterCriteria(buildingIds = setOf("E"), types = setOf(RoomType.LIBRARY))).isEmpty())
        assertTrue(matching(FilterCriteria(query = "Z99")).isEmpty())
        assertTrue(matching(criteria.copy(statuses = setOf(RoomStatus.UNAVAILABLE))).isEmpty())
    }

    @Test fun namesAreTrimmedCaseInsensitiveAndStillRespectOtherCriteria() {
        assertEquals(setOf("I54"), matching(FilterCriteria(query = "  văn PHÒNG khoa CNTT  ")))
        assertEquals(setOf("I81"), matching(FilterCriteria(query = "robotics")))
        assertEquals(setOf("I84"), matching(FilterCriteria(query = "hệ thống thông tin")))
        assertEquals(setOf("I11", "I12", "I13"), matching(FilterCriteria(query = "Hội trường I")))
        assertTrue(matching(FilterCriteria(buildingIds = setOf("E"), query = "robotics")).isEmpty())
        assertTrue(matching(FilterCriteria(types = setOf(RoomType.LECTURE), query = "robotics")).isEmpty())
        assertEquals(setOf("I16"), matching(FilterCriteria(query = "I16")))
    }

    @Test fun singleHallIdsAndNamesMatchOnceAndStudyAreaIsNotSearchable() {
        for (id in listOf("GD1", "GD2")) {
            assertEquals(setOf(id), matching(FilterCriteria(query = id)))
            assertEquals(setOf(id), matching(FilterCriteria(query = campus.building(id)!!.name)))
            assertEquals(setOf(id), matching(FilterCriteria(buildingIds = setOf(id), types = setOf(RoomType.HALL))))
        }
        assertTrue(matching(FilterCriteria(query = "Khu tự học")).isEmpty())
        assertEquals((1..6).flatMap { listOf("I9$it", "I10$it") }.toSet(),
            matching(FilterCriteria(types = setOf(RoomType.LIBRARY))))
    }

    private fun matching(criteria: FilterCriteria): Set<String> = RoomFilter.matchingIds(campus, statuses, criteria)
}
