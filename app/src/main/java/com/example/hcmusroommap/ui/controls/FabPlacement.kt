package com.example.hcmusroommap.ui.controls

/** Allowed range of the FAB's top-left corner. */
data class FabBounds(val left: Float, val top: Float, val right: Float, val bottom: Float)

data class FabPosition(val side: Int, val fraction: Float)

object FabPlacement {
    val DEFAULT = FabPosition(1, 1f)

    fun clampX(x: Float, b: FabBounds): Float = x.coerceIn(b.left, b.right.coerceAtLeast(b.left))
    fun clampY(y: Float, b: FabBounds): Float = y.coerceIn(b.top, b.bottom.coerceAtLeast(b.top))

    fun resolve(p: FabPosition, b: FabBounds): Pair<Float, Float> =
        (if (p.side == 0) b.left else b.right.coerceAtLeast(b.left)) to
            (b.top + p.fraction.coerceIn(0f, 1f) * (b.bottom - b.top).coerceAtLeast(0f))

    fun snap(x: Float, y: Float, fabWidth: Float, b: FabBounds): FabPosition {
        val side = if (x + fabWidth / 2f < (b.left + b.right + fabWidth) / 2f) 0 else 1
        val fraction = if (b.bottom <= b.top) 0f else ((y - b.top) / (b.bottom - b.top)).coerceIn(0f, 1f)
        return FabPosition(side, fraction)
    }
}
