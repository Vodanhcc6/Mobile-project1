package com.example.hcmusroommap.ui

import com.example.hcmusroommap.ui.sheet.SheetMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetMetricsTest {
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
