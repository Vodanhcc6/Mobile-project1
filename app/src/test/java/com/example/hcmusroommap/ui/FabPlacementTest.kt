package com.example.hcmusroommap.ui

import com.example.hcmusroommap.ui.controls.FabBounds
import com.example.hcmusroommap.ui.controls.FabPlacement
import com.example.hcmusroommap.ui.controls.FabPosition
import org.junit.Assert.assertEquals
import org.junit.Test

class FabPlacementTest {
    private val bounds = FabBounds(12f, 80f, 300f, 600f)

    @Test fun defaultResolvesToBottomRight() {
        assertEquals(300f to 600f, FabPlacement.resolve(FabPlacement.DEFAULT, bounds))
    }

    @Test fun snapChoosesSideByFabCentreAndKeepsHeight() {
        assertEquals(FabPosition(0, 0.5f), FabPlacement.snap(155f, 340f, 56f, bounds))
        assertEquals(FabPosition(1, 0.5f), FabPlacement.snap(157f, 340f, 56f, bounds))
        assertEquals(FabPosition(1, 0.5f), FabPlacement.snap(156f, 340f, 56f, bounds))
        assertEquals(12f to 340f, FabPlacement.resolve(FabPosition(0, 0.5f), bounds))
    }

    @Test fun fractionAndCoordinatesAreClamped() {
        assertEquals(0f, FabPlacement.snap(12f, -10f, 56f, bounds).fraction, 0f)
        assertEquals(1f, FabPlacement.snap(300f, 900f, 56f, bounds).fraction, 0f)
        assertEquals(12f to 80f, FabPlacement.resolve(FabPosition(0, -1f), bounds))
        assertEquals(300f to 600f, FabPlacement.resolve(FabPosition(1, 2f), bounds))
        assertEquals(12f, FabPlacement.clampX(-10f, bounds), 0f)
        assertEquals(300f, FabPlacement.clampX(900f, bounds), 0f)
        assertEquals(80f, FabPlacement.clampY(-10f, bounds), 0f)
        assertEquals(600f, FabPlacement.clampY(900f, bounds), 0f)
    }

    @Test fun degenerateBoundsCollapseToTopLeftWithoutCrashing() {
        for (bottom in listOf(20f, 80f)) {
            val collapsed = FabBounds(12f, 80f, 8f, bottom)
            assertEquals(12f, FabPlacement.clampX(100f, collapsed), 0f)
            assertEquals(80f, FabPlacement.clampY(100f, collapsed), 0f)
            assertEquals(12f to 80f, FabPlacement.resolve(FabPlacement.DEFAULT, collapsed))
            assertEquals(0f, FabPlacement.snap(12f, 100f, 56f, collapsed).fraction, 0f)
        }
    }
}
