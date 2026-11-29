package com.example.hcmusroommap.ui.sheet

import kotlin.math.floor
import kotlin.math.roundToInt

/** Mutable geometry shared by drawing and hit testing; all coordinates are pixels. */
class PeriodGrid {
    var rows: Int = 1
        private set
    var columns: Int = 12
        private set
    private var insetX = 0f
    private var insetY = 0f
    private var gap = 0f
    private var cellWidth = 0f
    private var cellHeight = 0f

    fun layout(width: Int, height: Int, density: Float) = layout(width.toFloat(), height.toFloat(), density)
    fun layout(width: Float, height: Float, density: Float) {
        columns = columnCount(width, density)
        rows = 12 / columns
        insetX = 4f * density
        insetY = 8f * density
        gap = 2f * density
        cellWidth = ((width - 2f * insetX - (columns - 1) * gap) / columns).coerceAtLeast(0f)
        cellHeight = ((height - 2f * insetY - (rows - 1) * gap) / rows).coerceAtLeast(0f)
    }

    fun left(i: Int) = insetX + (i % columns) * (cellWidth + gap)
    fun top(i: Int) = insetY + (i / columns) * (cellHeight + gap)
    fun right(i: Int) = left(i) + cellWidth
    fun bottom(i: Int) = top(i) + cellHeight

    fun cellAt(x: Float, y: Float): Int {
        val col = floor((x - insetX + gap / 2f) / (cellWidth + gap)).toInt().coerceIn(0, columns - 1)
        val row = floor((y - insetY + gap / 2f) / (cellHeight + gap)).toInt().coerceIn(0, rows - 1)
        return (row * columns + col).coerceIn(0, 11)
    }

    fun desiredHeight(width: Float, density: Float) = (if (columnCount(width, density) == 12) 64f else 112f) * density
    fun desiredHeight(width: Int, density: Float) = desiredHeight(width.toFloat(), density).roundToInt()
    private fun columnCount(width: Float, density: Float) = if ((width - 8f * density) / 12f < 24f * density) 6 else 12
}
