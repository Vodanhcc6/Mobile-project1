package com.example.hcmusroommap.ui

import com.example.hcmusroommap.ui.map.BuildingHeaderLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildingHeaderLayoutTest {
    private val density = 3.4f
    private val layout = BuildingHeaderLayout()

    private fun compute(box: Float, header: Float, name: Float, short: Float, badge: Float) {
        layout.compute(box, header, name, short, badge, density)
        assertTrue(layout.nameSize <= 0.8f * header + 0.01f)
        val chosenWidth = if (layout.shortName) short else name
        val drawnName = chosenWidth * layout.nameSize / (11f * density)
        assertTrue(drawnName <= box - 2f * 3f * density + 0.01f)
        if (layout.badgeAbove) {
            assertEquals(minOf(12f * density, 0.77f * header), layout.badgeHeight, 0.01f)
            assertTrue(layout.badgeHeight <= 36f * header / 44f + 0.01f)
        }
        assertEquals(10f * density * layout.badgeHeight / (14f * density), layout.badgeTextSize, 0.01f)
        assertEquals((badge + 10f * density) * layout.badgeHeight / (14f * density), layout.badgeWidth, 0.01f)
    }

    @Test fun cPortraitKeepsFullNameInsideHeaderAndMovesBadgeAbove() {
        compute(179f, 53f, 104f, 34f, 94f)
        assertFalse(layout.shortName)
        assertEquals(11f * density, layout.nameSize, 0.1f)
        assertTrue(layout.badgeAbove)
    }

    @Test fun cLandscapeLimitsNameByHeaderHeightAndMovesBadgeAbove() {
        compute(127f, 38f, 104f, 34f, 94f)
        assertFalse(layout.shortName)
        assertEquals(0.8f * 38f, layout.nameSize, 0.1f)
        assertTrue(layout.badgeAbove)
    }

    @Test fun gd2PortraitKeepsReadableFullName() {
        compute(237f, 53f, 270f, 88f, 55f)
        assertFalse(layout.shortName)
        assertTrue(layout.nameSize >= 8f * density)
    }

    @Test fun gd2LandscapeUsesReadableShortName() {
        compute(169f, 38f, 270f, 88f, 55f)
        assertTrue(layout.shortName)
        assertTrue(layout.nameSize >= 8f * density)
    }

    @Test fun fPortraitKeepsBadgeInlineWithinHeaderHeight() {
        compute(818f, 53f, 100f, 23f, 94f)
        assertFalse(layout.badgeAbove)
        assertTrue(layout.badgeHeight <= 0.9f * 53f)
    }

    @Test fun zoomedCKeepsOriginalInlineSizes() {
        compute(370f, 110f, 104f, 34f, 94f)
        assertFalse(layout.badgeAbove)
        assertEquals(11f * density, layout.nameSize, 0.1f)
        assertEquals(14f * density, layout.badgeHeight, 0.1f)
    }

    @Test fun reusedLayoutResetsShortNameAndBadgePlacement() {
        compute(179f, 53f, 104f, 34f, 94f)
        assertTrue(layout.badgeAbove)
        compute(169f, 38f, 270f, 88f, 55f)
        assertTrue(layout.shortName)
        assertFalse(layout.badgeAbove)
        compute(370f, 110f, 104f, 34f, 94f)
        assertFalse(layout.shortName)
        assertFalse(layout.badgeAbove)
        assertEquals(14f * density, layout.badgeHeight, 0.1f)
    }
}
