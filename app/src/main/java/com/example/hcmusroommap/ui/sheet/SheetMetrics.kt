package com.example.hcmusroommap.ui.sheet

object SheetMetrics {
    fun sideColumnWidth(rootWidth: Int, density: Float): Int =
        (rootWidth * 0.30f).toInt().coerceIn((232 * density).toInt(), (320 * density).toInt())

    fun peek(headerHeight: Int, navInset: Int, maxSheetHeight: Int): Int =
        (headerHeight + navInset).coerceAtMost(maxSheetHeight).coerceAtLeast(1)
}
