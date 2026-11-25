package com.example.hcmusroommap.geometry

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class CameraTransformTest {
    private val bounds = WorldRect(-40f, 60f, 1840f, 1180f)
    private fun camera() = CameraTransform(bounds).apply { setViewport(1080f, 2200f) }

    @Test fun insetsCenterDefaultAndRoomTargetsInVisibleBand() {
        for ((width, height) in listOf(1080f to 2200f, 2200f to 1080f)) {
            val c = CameraTransform(bounds)
            c.setInsets(240f, 360f)
            c.setViewport(width, height)
            c.apply(c.defaultView())
            val center = c.worldToScreen(bounds.centerX, bounds.centerY)
            assertEquals(width / 2, center.x, 0.001f)
            assertEquals((240f + height - 360f) / 2, center.y, 0.001f)
            assertTrue(c.worldToScreen(bounds.left, bounds.top).y >= 240f - 0.01f)
            assertTrue(c.worldToScreen(bounds.right, bounds.bottom).y <= height - 360f + 0.01f)
            assertEquals(min(width / bounds.width, (height - 600f) / bounds.height), c.fitScale, 0.001f)
            val target = c.centerOn(500f, 500f, 3f)
            c.apply(target)
            assertEquals((240f + height - 360f) / 2, c.worldToScreen(500f, 500f).y, 0.001f)
        }
    }

    @Test fun insetChangesAndRotationPreserveVisibleWorldCenterAndRelativeZoom() {
        val c = camera()
        c.setInsets(240f, 360f)
        c.apply(c.centerOn(700f, 600f, c.fitScale * 3))
        val saved = c.snapshot()
        c.setViewport(2200f, 1080f)
        c.setInsets(200f, 300f)
        assertEquals(saved.centerWorldX, c.snapshot().centerWorldX, 0.001f)
        assertEquals(saved.centerWorldY, c.snapshot().centerWorldY, 0.001f)
        assertEquals(saved.relScale, c.snapshot().relScale, 0.001f)
        val restored = CameraTransform(bounds).apply {
            setViewport(2200f, 1080f); setInsets(200f, 300f); restore(saved)
        }
        assertEquals(c.snapshot(), restored.snapshot())
        c.panBy(-1e6f, -1e6f)
        // Insets change fitting, never the full-viewport pan bounds.
        assertEquals(c.margin, bounds.bottom * c.scale + c.offsetY, 0.001f)
    }

    @Test fun roundTripsWithReusableOutputsAtSeveralTransforms() {
        val c = camera()
        val out = FloatArray(2)
        for (s in listOf(c.minScale, 1f, 3f, 6f)) {
            c.set(s, -321f, 67f)
            for (p in listOf(Vec2(0f, 0f), Vec2(123.5f, 987f), Vec2(-12f, 1500f))) {
                c.worldToScreen(p.x, p.y, out)
                c.screenToWorld(out[0], out[1], out)
                assertEquals(p.x, out[0], 0.001f); assertEquals(p.y, out[1], 0.001f)
                val world = c.screenToWorld(p.x, p.y)
                val screen = c.worldToScreen(world.x, world.y)
                assertEquals(p.x, screen.x, 0.001f); assertEquals(p.y, screen.y, 0.001f)
            }
        }
    }

    @Test fun focalPointStaysFixedWithoutOffsetClamp() {
        val c = camera()
        for (factor in listOf(0.8f, 3f, 6f, 0.5f)) {
            val before = c.screenToWorld(480f, 1000f)
            c.zoomBy(factor, 480f, 1000f)
            val after = c.screenToWorld(480f, 1000f)
            assertEquals(before.x, after.x, 0.001f); assertEquals(before.y, after.y, 0.001f)
        }
    }

    @Test fun scaleAndOffsetsClampWithNonzeroContentOrigin() {
        val c = camera()
        c.zoomBy(0.00001f, 540f, 1100f)
        assertEquals(c.minScale, c.scale, 0f)
        c.zoomBy(100000f, 540f, 1100f)
        assertEquals(c.maxScale, c.scale, 0f)
        for ((w, h) in listOf(1080f to 2200f, 2200f to 1080f)) {
            c.setViewport(w, h)
            for (s in listOf(c.minScale, c.maxScale)) for (dx in listOf(-1e6f, 1e6f)) for (dy in listOf(-1e6f, 1e6f)) {
                c.set(s, 0f, 0f); c.panBy(dx, dy)
                val left = bounds.left * s + c.offsetX; val right = bounds.right * s + c.offsetX
                val top = bounds.top * s + c.offsetY; val bottom = bounds.bottom * s + c.offsetY
                assertTrue(min(w, right) - max(0f, left) >= c.margin - 0.01f)
                assertTrue(min(h, bottom) - max(0f, top) >= c.margin - 0.01f)
            }
        }
        val tiny = CameraTransform(WorldRect(0f, 0f, 10f, 10f)).apply { setViewport(1000f, 1000f) }
        assertEquals(100f, tiny.maxScale, 0f)
    }

    @Test fun fitTargetContainsRectWithoutMutatingCamera() {
        val c = camera()
        val before = c.snapshot()
        val rect = WorldRect(100f, 200f, 600f, 600f)
        val target = c.fitTo(rect, 24f)
        assertEquals(before, c.snapshot())
        c.apply(target)
        val a = c.worldToScreen(rect.left, rect.top); val b = c.worldToScreen(rect.right, rect.bottom)
        assertTrue(a.x >= 23.99f && a.y >= 23.99f)
        assertTrue(b.x <= c.width - 23.99f && b.y <= c.height - 23.99f)
    }

    @Test fun viewportChangePreservesSnapshotAndRestoreClamps() {
        val c = camera()
        c.zoomBy(3f, 540f, 1100f); c.panBy(40f, -70f)
        val before = c.snapshot()
        c.setViewport(2200f, 1080f)
        val after = c.snapshot()
        assertEquals(before.centerWorldX, after.centerWorldX, 0.001f)
        assertEquals(before.centerWorldY, after.centerWorldY, 0.001f)
        assertEquals(before.relScale, after.relScale, 0.001f)
        val recreated = CameraTransform(bounds).apply { setViewport(2200f, 1080f); restore(before) }
        assertEquals(after, recreated.snapshot())
        recreated.restore(before.copy(relScale = 1000f))
        assertEquals(recreated.maxScale, recreated.scale, 0f)
        c.apply(c.defaultView())
        assertEquals(bounds.centerX, c.snapshot().centerWorldX, 0.001f)
        assertEquals(bounds.centerY, c.snapshot().centerWorldY, 0.001f)
    }

    @Test fun centerOnReturnsCenteredTargetWithoutMutatingCamera() {
        val c = camera()
        c.panBy(70f, -50f)
        val before = c.snapshot()
        val target = c.centerOn(300f, 500f, c.fitScale * 3f)
        assertEquals(before, c.snapshot())
        assertEquals(c.fitScale * 3f, target.scale, 0f)
        c.apply(target)
        val screen = c.worldToScreen(300f, 500f)
        assertEquals(c.width / 2, screen.x, 0.001f)
        assertEquals(c.height / 2, screen.y, 0.001f)
    }

    @Test fun centerOnClampsScaleAndOffsetsWhenCenterCannotBeReached() {
        val c = camera()
        val low = c.centerOn(bounds.centerX, bounds.centerY, 0f)
        assertEquals(c.minScale, low.scale, 0f)
        val high = c.centerOn(bounds.centerX, bounds.centerY, 100f)
        assertEquals(c.maxScale, high.scale, 0f)
        for (position in listOf(-1e6f, 1e6f)) {
            val target = c.centerOn(position, position, 3f)
            c.apply(target)
            assertEquals(target.offsetX, c.offsetX, 0f)
            assertEquals(target.offsetY, c.offsetY, 0f)
            val visibleWidth = min(c.width, bounds.right * c.scale + c.offsetX) -
                max(0f, bounds.left * c.scale + c.offsetX)
            val visibleHeight = min(c.height, bounds.bottom * c.scale + c.offsetY) -
                max(0f, bounds.top * c.scale + c.offsetY)
            assertEquals(c.margin, visibleWidth, 0.001f)
            assertEquals(c.margin, visibleHeight, 0.001f)
            val screen = c.worldToScreen(position, position)
            assertNotEquals(c.width / 2, screen.x, 0.001f)
            assertNotEquals(c.height / 2, screen.y, 0.001f)
        }
    }
}
