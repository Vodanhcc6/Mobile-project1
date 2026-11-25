package com.example.hcmusroommap.geometry

/** A world rectangle with inclusive edges for containment and intersection. */
data class WorldRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom

    fun inflate(d: Float): WorldRect = WorldRect(left - d, top - d, right + d, bottom + d)

    fun intersects(other: WorldRect): Boolean =
        left <= other.right && right >= other.left && top <= other.bottom && bottom >= other.top
}
