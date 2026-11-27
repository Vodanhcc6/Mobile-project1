package com.example.hcmusroommap.ui.sheet

object SheetMetrics {
    fun peek(headerHeight: Int, navInset: Int, maxSheetHeight: Int): Int =
        (headerHeight + navInset).coerceAtMost(maxSheetHeight).coerceAtLeast(1)
}
