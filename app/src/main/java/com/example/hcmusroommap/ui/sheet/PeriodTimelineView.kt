package com.example.hcmusroommap.ui.sheet

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.example.hcmusroommap.R
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.ui.MapLabels
import com.example.hcmusroommap.ui.map.MapPaints
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Twelve cached cells, with the same colors and symbols as the map. */
class PeriodTimelineView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paints = MapPaints(context)
    private val grid = PeriodGrid()
    private val cells = Array(12) { RectF() }
    private val outlines = Array(2) { RectF() }
    private val numbers = Array(12) { (it + 1).toString() }
    private val statuses = Array(12) { RoomStatus.FREE }
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var start = 1
    private var end = 1
    private var boundStart = 1
    private var boundEnd = 1
    private var anchor = 0
    private var downX = 0f
    private var downY = 0f
    private var tracking = false
    private var dragging = false
    private var touchClick = false
    var onRangeSelected: ((Int, Int) -> Unit)? = null
    var onPickerRequested: (() -> Unit)? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        isClickable = true
        isFocusable = true
    }

    fun bind(values: List<RoomStatus>, slot: TimeSlot) {
        for (i in statuses.indices) statuses[i] = values.getOrElse(i) { RoomStatus.FREE }
        boundStart = slot.startPeriod; boundEnd = slot.endPeriod
        if (!dragging) { start = boundStart; end = boundEnd }
        updateOutline()
        val labels = MapLabels(context)
        contentDescription = context.getString(R.string.timeline_description, labels.periods(boundStart, boundEnd),
            statuses.indices.joinToString(", ") { "${numbers[it]}: ${labels.status(statuses[it])}" })
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
        setMeasuredDimension(w, resolveSize(grid.desiredHeight(w, paints.density), heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        grid.layout(w, h, paints.density)
        for (i in cells.indices) cells[i].set(grid.left(i), grid.top(i), grid.right(i), grid.bottom(i))
        paints.text.textSize = 11 * paints.density
        paints.selected.strokeWidth = 2 * paints.density
        updateOutline()
    }

    private fun updateOutline() {
        for (row in outlines.indices) {
            val first = max(start - 1, row * grid.columns)
            val last = min(end - 1, (row + 1) * grid.columns - 1)
            if (row >= grid.rows || first > last) outlines[row].setEmpty()
            else outlines[row].set(cells[first].left - paints.density, cells[first].top - 2 * paints.density,
                cells[last].right + paints.density, cells[last].bottom + 2 * paints.density)
        }
    }

    private fun preview(cell: Int) {
        start = min(anchor, cell) + 1
        end = max(anchor, cell) + 1
        updateOutline()
        invalidate()
    }

    private fun cancelGesture() {
        tracking = false
        dragging = false
        start = boundStart; end = boundEnd
        parent?.requestDisallowInterceptTouchEvent(false)
        updateOutline()
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; downY = event.y
                anchor = grid.cellAt(downX, downY)
                tracking = true
                dragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!tracking) return false
                if (!dragging) {
                    val dx = abs(event.x - downX)
                    val dy = abs(event.y - downY)
                    if (max(dx, dy) <= touchSlop) return true
                    if (dx <= dy) { cancelGesture(); return false }
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                preview(grid.cellAt(event.x, event.y))
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!tracking) return false
                if (dragging) preview(grid.cellAt(event.x, event.y))
                else { start = anchor + 1; end = start }
                tracking = false
                dragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
                updateOutline()
                invalidate()
                if (start != boundStart || end != boundEnd) onRangeSelected?.invoke(start, end)
                touchClick = true
                performClick()
                touchClick = false
                return true
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> { cancelGesture(); return true }
        }
        return false
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (!touchClick) onPickerRequested?.invoke()
        return true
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
        for (i in outlines.indices) if (!outlines[i].isEmpty) canvas.drawRect(outlines[i], paints.selected)
    }
}
