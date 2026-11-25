package com.example.hcmusroommap.ui.sheet

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.example.hcmusroommap.R
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.ui.MapLabels
import com.example.hcmusroommap.ui.map.MapPaints

/** Twelve cached cells, with the same colors and symbols as the map. */
class PeriodTimelineView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paints = MapPaints(context)
    private val cells = Array(12) { RectF() }
    private val numbers = Array(12) { (it + 1).toString() }
    private val statuses = Array(12) { RoomStatus.FREE }
    private val outline = RectF()
    private var start = 1
    private var end = 1
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }
    fun bind(values: List<RoomStatus>, slot: TimeSlot) {
        for (i in statuses.indices) statuses[i] = values.getOrElse(i) { RoomStatus.FREE }
        start = slot.startPeriod; end = slot.endPeriod
        updateOutline()
        val labels = MapLabels(context)
        contentDescription = context.getString(R.string.timeline_description, labels.periods(start, end),
            statuses.indices.joinToString(", ") { "${numbers[it]}: ${labels.status(statuses[it])}" })
        invalidate()
    }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val cellWidth = (w - 8 * paints.density) / 12f
        for (i in cells.indices) cells[i].set(4 * paints.density + i * cellWidth, 8 * paints.density,
            4 * paints.density + (i + 1) * cellWidth - 2 * paints.density, h - 8 * paints.density)
        paints.text.textSize = 11 * paints.density
        paints.selected.strokeWidth = 2 * paints.density
        updateOutline()
    }
    private fun updateOutline() {
        outline.set(cells[start - 1].left - paints.density, cells[0].top - 2 * paints.density,
            cells[end - 1].right + paints.density, cells[0].bottom + 2 * paints.density)
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (i in cells.indices) {
            val rect = cells[i]
            canvas.drawRect(rect, paints.statuses[statuses[i].ordinal])
            canvas.drawRect(rect, paints.border)
            if (statuses[i] == RoomStatus.UNAVAILABLE) canvas.drawRect(rect, paints.hatch)
            if (statuses[i] == RoomStatus.BOOKED) canvas.drawCircle(rect.centerX(), rect.top + 5 * paints.density, 2 * paints.density, paints.symbol)
            if (statuses[i] == RoomStatus.MINE) canvas.drawText("★", rect.centerX(), rect.top + 10 * paints.density, paints.symbol)
            canvas.drawText(numbers[i], rect.centerX(), rect.centerY() + 5 * paints.density, paints.text)
        }
        canvas.drawRect(outline, paints.selected)
    }
}
