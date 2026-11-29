package com.example.hcmusroommap.ui

import com.example.hcmusroommap.ui.sheet.SheetMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetMetricsTest {
    @Test fun sideColumnStaysWithinDpBoundsAndLeavesAtLeastFiftyFivePercentForTheMap() {
        for (widthDp in listOf(320, 480, 568, 834, 960, 1280)) {
            for (density in listOf(1f, 1.1f, 2f, 3.25f)) {
                val width = (widthDp * density).toInt()
                val panelWidth = SheetMetrics.sideColumnWidth(width, density)
                val case = "width=${widthDp}dp density=$density panel=$panelWidth"
                assertTrue(case, panelWidth >= (232 * density).toInt())
                assertTrue(case, panelWidth <= (320 * density).toInt())
                if (widthDp >= 568) assertTrue(case, width - panelWidth >= 0.55f * width)
            }
        }
    }

    @Test fun sideColumnUsesThirtyPercentBetweenItsDpBounds() {
        for (density in listOf(1f, 2f, 3.25f)) {
            assertEquals((232 * density).toInt(), SheetMetrics.sideColumnWidth((568 * density).toInt(), density))
            assertEquals(((834 * density).toInt() * 0.30f).toInt(), SheetMetrics.sideColumnWidth((834 * density).toInt(), density))
            assertEquals((320 * density).toInt(), SheetMetrics.sideColumnWidth((1280 * density).toInt(), density))
        }
    }

    @Test fun headerAndNavigationClearanceStayVisibleWhenTheyFit() {
        for (header in listOf(72, 104, 148, 196)) {
            for (nav in listOf(0, 24, 48)) {
                val peek = SheetMetrics.peek(header, nav, 400)
                assertTrue(peek >= header + nav)
                assertEquals(header + nav, peek)
            }
        }
    }

    @Test fun peekIsClampedToAvailableSheetHeight() {
        assertEquals(180, SheetMetrics.peek(160, 48, 180))
        assertEquals(180, SheetMetrics.peek(240, 0, 180))
        assertEquals(180, SheetMetrics.peek(132, 48, 180))
    }

    @Test fun peekRemainsPositiveForEmptyMetrics() {
        assertEquals(1, SheetMetrics.peek(0, 0, 0))
    }
}
