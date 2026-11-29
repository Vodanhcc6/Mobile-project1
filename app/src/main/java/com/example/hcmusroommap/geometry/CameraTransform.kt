package com.example.hcmusroommap.geometry

import kotlin.math.max
import kotlin.math.min

data class CameraTarget(val scale: Float, val offsetX: Float, val offsetY: Float)
data class CameraSnapshot(val centerWorldX: Float, val centerWorldY: Float, val relScale: Float)

/** Offsets are screen pixels; content bounds need not start at the world origin. */
class CameraTransform(
    val contentBounds: WorldRect,
    val overviewBounds: WorldRect = contentBounds,
    val defaultPaddingPx: Float = 0f,
    val overscrollPx: Float = 0f,
) {
    init { require(overscrollPx >= 0f && overscrollPx.isFinite()) }

    var scale = 1f; private set
    var offsetX = 0f; private set
    var offsetY = 0f; private set
    var width = 0f; private set
    var height = 0f; private set
    private var topInset = 0f
    private var bottomInset = 0f
    private var leftInset = 0f
    private var rightInset = 0f
    private val visibleWidth: Float get() = max(1f, width - leftInset - rightInset)
    private val visibleCenterX: Float get() = leftInset + visibleWidth / 2
    private val visibleHeight: Float get() = max(1f, height - topInset - bottomInset)
    private val visibleCenterY: Float get() = topInset + visibleHeight / 2
    val fitScale: Float get() = if (width > 0 && height > 0)
        min(visibleWidth / overviewBounds.width, visibleHeight / overviewBounds.height) else 1f
    private val rawContainScale: Float get() = if (width > 0 && height > 0)
        min(max(1f, visibleWidth - 2 * defaultPaddingPx) / overviewBounds.width,
            max(1f, visibleHeight - 2 * defaultPaddingPx) / overviewBounds.height) else 1f
    val defaultScale: Float get() = rawContainScale.coerceIn(minScale, maxScale)
    val minScale: Float get() = if (width > 0 && height > 0)
        min(visibleWidth / contentBounds.width, visibleHeight / contentBounds.height) else 1f
    val maxScale: Float get() = max(6f, rawContainScale * 4f)

    fun screenToWorld(x: Float, y: Float, out: FloatArray) {
        out[0] = (x - offsetX) / scale; out[1] = (y - offsetY) / scale
    }
    fun worldToScreen(x: Float, y: Float, out: FloatArray) {
        out[0] = x * scale + offsetX; out[1] = y * scale + offsetY
    }
    fun screenToWorld(x: Float, y: Float) = Vec2((x - offsetX) / scale, (y - offsetY) / scale)
    fun worldToScreen(x: Float, y: Float) = Vec2(x * scale + offsetX, y * scale + offsetY)

    fun setViewport(w: Float, h: Float) {
        require(w >= 0 && h >= 0 && w.isFinite() && h.isFinite())
        if (w == 0f || h == 0f) return
        val previous = if (width > 0 && height > 0) snapshot() else null
        width = w; height = h
        if (previous == null) apply(defaultView()) else restore(previous)
    }

    fun panBy(dx: Float, dy: Float): Boolean = set(scale, offsetX + dx, offsetY + dy)

    /** Preserve the visible world center and relative zoom when overlays change size. */
    fun setInsets(top: Float, bottom: Float) = setInsets(0f, top, 0f, bottom)

    fun setInsets(left: Float, top: Float, right: Float, bottom: Float) {
        require(left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
            left >= 0 && top >= 0 && right >= 0 && bottom >= 0)
        if (left == leftInset && top == topInset && right == rightInset && bottom == bottomInset) return
        val previous = if (width > 0 && height > 0) snapshot() else null
        leftInset = left; topInset = top; rightInset = right; bottomInset = bottom
        if (previous != null) restore(previous)
    }

    fun zoomBy(factor: Float, fx: Float, fy: Float): Boolean {
        if (!factor.isFinite() || factor <= 0f) return false
        val next = (scale * factor).coerceIn(minScale, maxScale)
        val ratio = next / scale
        return set(next, fx - (fx - offsetX) * ratio, fy - (fy - offsetY) * ratio)
    }

    fun set(s: Float, x: Float, y: Float): Boolean {
        require(s.isFinite() && x.isFinite() && y.isFinite())
        val next = s.coerceIn(minScale, maxScale)
        val nx = clampX(x, next); val ny = clampY(y, next)
        val changed = next != scale || nx != offsetX || ny != offsetY
        scale = next; offsetX = nx; offsetY = ny
        return changed
    }
    fun apply(target: CameraTarget): Boolean = set(target.scale, target.offsetX, target.offsetY)

    fun fitTo(rect: WorldRect, paddingPx: Float = 0f): CameraTarget {
        require(rect.width > 0 && rect.height > 0 && paddingPx >= 0)
        val s = min(max(1f, visibleWidth - 2 * paddingPx) / rect.width,
            max(1f, visibleHeight - 2 * paddingPx) / rect.height).coerceIn(minScale, maxScale)
        return centerOn(rect.centerX, rect.centerY, s)
    }

    /** Returns a bounded target without changing this camera. */
    fun centerOn(worldX: Float, worldY: Float, scale: Float): CameraTarget {
        require(worldX.isFinite() && worldY.isFinite() && scale.isFinite())
        val s = scale.coerceIn(minScale, maxScale)
        return CameraTarget(s, clampX(visibleCenterX - worldX * s, s),
            clampY(visibleCenterY - worldY * s, s))
    }
    fun defaultView(): CameraTarget = centerOn(overviewBounds.centerX, overviewBounds.centerY, defaultScale)
    fun snapshot() = CameraSnapshot((visibleCenterX - offsetX) / scale,
        (visibleCenterY - offsetY) / scale, scale / defaultScale)
    fun restore(snapshot: CameraSnapshot) {
        val s = (snapshot.relScale * defaultScale).coerceIn(minScale, maxScale)
        set(s, visibleCenterX - snapshot.centerWorldX * s, visibleCenterY - snapshot.centerWorldY * s)
    }

    private fun clampX(x: Float, s: Float): Float =
        clampAxis(x, leftInset, visibleWidth, contentBounds.left, contentBounds.right, s)
    private fun clampY(y: Float, s: Float): Float =
        clampAxis(y, topInset, visibleHeight, contentBounds.top, contentBounds.bottom, s)
    private fun clampAxis(offset: Float, a: Float, length: Float, start: Float, end: Float, s: Float): Float {
        val size = (end - start) * s
        return if (size + 2 * overscrollPx <= length) a + (length - size) / 2 - start * s
        else offset.coerceIn(a + length - overscrollPx - end * s, a + overscrollPx - start * s)
    }
}
