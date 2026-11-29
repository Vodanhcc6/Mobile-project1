package com.example.hcmusroommap.ui

import com.example.hcmusroommap.ui.sheet.PeriodGrid
import org.junit.Assert.*
import org.junit.Test

class PeriodGridTest {
    @Test fun rowsBoundsGapsAndHitTestingAcrossWidthsAndDensities() {
        val grid = PeriodGrid()
        for (density in listOf(1f, 2f, 3.25f)) {
            for (dpWidth in listOf(200f, 232f, 360f, 600f)) {
                val width = dpWidth * density
                val rows = if (dpWidth < 296f) 2 else 1
                val height = (if (rows == 1) 64f else 112f) * density
                assertEquals(height, grid.desiredHeight(width, density), 0.001f)
                grid.layout(width, height, density)
                assertEquals(rows, grid.rows)
                assertEquals(12 / rows, grid.columns)
                for (i in 0..11) {
                    assertEquals(i, grid.cellAt((grid.left(i) + grid.right(i)) / 2,
                        (grid.top(i) + grid.bottom(i)) / 2))
                    assertTrue(grid.left(i) >= 4f * density - 0.001f)
                    assertTrue(grid.right(i) <= width - 4f * density + 0.001f)
                    assertTrue(grid.top(i) >= 8f * density - 0.001f)
                    assertTrue(grid.bottom(i) <= height - 8f * density + 0.001f)
                    assertTrue(grid.bottom(i) > grid.top(i))
                    if (dpWidth == 200f) assertTrue(grid.right(i) - grid.left(i) >= 24f * density)
                    if (i % grid.columns != 0) assertEquals(2f * density, grid.left(i) - grid.right(i - 1), 0.001f)
                    if (i >= grid.columns) assertEquals(2f * density, grid.top(i) - grid.bottom(i - grid.columns), 0.001f)
                    for (j in 0 until i) assertTrue(grid.right(j) <= grid.left(i) || grid.right(i) <= grid.left(j) ||
                        grid.bottom(j) <= grid.top(i) || grid.bottom(i) <= grid.top(j))
                }
                assertEquals(0, grid.cellAt(-width, -height))
                assertEquals(11, grid.cellAt(width * 2, height * 2))
                assertEquals(grid.columns - 1, grid.cellAt(width * 2, -height))
                assertEquals(12 - grid.columns, grid.cellAt(-width, height * 2))
            }
        }
    }

    @Test fun exactThresholdAndIntPixelOverloads() {
        val grid = PeriodGrid()
        for (density in listOf(1f, 2f, 3.25f)) {
            grid.layout(296f * density, 64f * density, density)
            assertEquals(12, grid.columns)
            grid.layout(295f * density, 112f * density, density)
            assertEquals(6, grid.columns)
        }
        grid.layout(200, 112, 1f)
        assertEquals(2, grid.rows)
        assertEquals(112, grid.desiredHeight(200, 1f))
        assertEquals(64, grid.desiredHeight(360, 1f))
        // Gaps choose the closest cell, including the gap between rows.
        assertEquals(0, grid.cellAt(grid.right(0) + 0.25f, grid.top(0)))
        assertEquals(1, grid.cellAt(grid.left(1) - 0.25f, grid.top(1)))
        assertEquals(6, grid.cellAt(grid.left(6), grid.top(6) - 0.25f))
    }
}
