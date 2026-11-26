package com.example.hcmusroommap.ui

import com.example.hcmusroommap.domain.FilterCriteria
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.RoomType
import org.junit.Assert.assertEquals
import org.junit.Test

class FilterBadgeTest {
    @Test fun emptyAndQueryOnlyFiltersHaveNoBadge() {
        assertEquals(0, activeFilterCount(FilterCriteria()))
        assertEquals(0, activeFilterCount(FilterCriteria(query = "A101")))
    }

    @Test fun countsEverySelectedValueAcrossAllCriteriaWithoutCountingQuery() {
        val filter = FilterCriteria(
            buildingIds = setOf("A", "B"),
            types = RoomType.entries.take(2).toSet(),
            statuses = RoomStatus.entries.take(3).toSet(),
            query = "library",
        )
        assertEquals(7, activeFilterCount(filter))
        assertEquals(5, activeFilterCount(filter.copy(buildingIds = emptySet())))
        assertEquals(0, activeFilterCount(FilterCriteria(query = filter.query)))
    }
}
