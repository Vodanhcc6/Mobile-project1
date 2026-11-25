package com.example.hcmusroommap.geometry

import org.junit.Assert.*
import org.junit.Test

/** Verifies world-coordinate bounds without Android graphics stubs. */
class WorldRectTest {
    @Test fun dimensionsCentersAndInclusiveContainment() {
        val rect = WorldRect(10f, 20f, 30f, 60f)
        assertEquals(20f, rect.width, 0f)
        assertEquals(40f, rect.height, 0f)
        assertEquals(20f, rect.centerX, 0f)
        assertEquals(40f, rect.centerY, 0f)
        assertTrue(rect.contains(10f, 20f))
        assertTrue(rect.contains(30f, 60f))
        assertFalse(rect.contains(31f, 40f))
        assertEquals(WorldRect(8f, 18f, 32f, 62f), rect.inflate(2f))
    }

    @Test fun intersectionIncludesTouchingEdgesButExcludesSeparatedRectangles() {
        val rect = WorldRect(10f, 20f, 30f, 60f)
        assertTrue(rect.intersects(WorldRect(15f, 25f, 20f, 30f)))
        assertTrue(rect.intersects(WorldRect(30f, 60f, 40f, 70f)))
        assertFalse(rect.intersects(WorldRect(31f, 20f, 40f, 60f)))
        assertFalse(rect.intersects(WorldRect(10f, 61f, 30f, 70f)))
    }
}
