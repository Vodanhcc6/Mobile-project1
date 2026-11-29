package com.example.hcmusroommap.geometry

import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.ui.sheet.SheetMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultViewDevicesTest {
    private val geometry = CampusGeometry(realCampus())
    private val densities = listOf(1f, 2f, 3.25f)

    @Test fun defaultViewContainsEveryBuildingAndLabelAcrossDevicesAndOrientations() {
        val devices = listOf(320 to 568, 360 to 640, 375 to 834, 412 to 915,
            673 to 841, 600 to 960, 800 to 1280)
        assertEquals(9, geometry.grids.size)
        for ((deviceWidth, deviceHeight) in devices) {
            for ((widthDp, heightDp) in listOf(deviceWidth to deviceHeight, deviceHeight to deviceWidth)) {
                for (density in densities) {
                    val landscape = widthDp > heightDp
                    val width = (widthDp * density).toInt()
                    val height = ((heightDp - if (landscape) 24 else 0) * density).toInt()
                    val top = if (landscape) 0f else 136 * density
                    val right = if (landscape) SheetMetrics.sideColumnWidth(width, density).toFloat() else 0f
                    val bottom = (if (landscape) 24 else 101) * density
                    val camera = camera(width, height, top, right, bottom, density)
                    val case = "${widthDp}x${heightDp}dp density=$density"
                    assertEquals(case, camera.defaultScale, camera.scale, 0.0001f)
                    for (grid in geometry.grids) {
                        val rect = grid.rect
                        val labelTopLeft = camera.worldToScreen(rect.left, rect.top - 36f)
                        val bottomRight = camera.worldToScreen(rect.right, rect.bottom)
                        val building = "$case building=${grid.building.id}"
                        assertTrue("$building left", labelTopLeft.x >= -0.5f)
                        assertTrue("$building top", labelTopLeft.y >= top - 0.5f)
                        assertTrue("$building right", bottomRight.x <= width - right + 0.5f)
                        assertTrue("$building bottom", bottomRight.y <= height - bottom + 0.5f)
                    }
                }
            }
        }
    }

    @Test fun rotated375x834UsesAtLeastTwelvePercentLargerDefaultScaleThanOldChrome() {
        for (density in densities) {
            val width = (834 * density).toInt()
            val height = ((375 - 24) * density).toInt()
            val bottom = 24 * density
            val current = camera(width, height, 0f,
                SheetMetrics.sideColumnWidth(width, density).toFloat(), bottom, density)
            val old = camera(width, height, 80 * density, 56 * density, bottom, density)
            assertTrue("density=$density current=${current.defaultScale} old=${old.defaultScale}",
                current.defaultScale >= 1.12f * old.defaultScale)
        }
    }

    private fun camera(width: Int, height: Int, top: Float, right: Float, bottom: Float, density: Float) =
        CameraTransform(geometry.contentBounds, geometry.overviewBounds,
            defaultPaddingPx = 4 * density, overscrollPx = 16 * density).apply {
            setInsets(0f, top, right, bottom)
            setViewport(width.toFloat(), height.toFloat())
        }
}
