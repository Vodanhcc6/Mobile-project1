package com.example.hcmusroommap.ui.legend

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.ui.map.MapPaints

/** The legend uses the same drawing functions and paints as the campus. */
class LegendSwatchView private constructor(
    context: Context,
    attrs: AttributeSet?,
    private val kind: Int,
    private val paints: MapPaints,
) : View(context, attrs) {
    @JvmOverloads
    constructor(context: Context, attrs: AttributeSet? = null) : this(context, attrs, 0, MapPaints(context))

    constructor(context: Context, kind: Int, paints: MapPaints) : this(context, null, kind, paints)

    private val rect = RectF(5f, 8f, 35f, 30f)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.scale(width / 40f, height / 38f)
        when {
            kind < 4 -> paints.drawCell(canvas, rect, RoomStatus.entries[kind], RoomType.LECTURE)
            kind == 4 -> {
                paints.drawSelection(canvas, rect, width / 40f, paints.cornerRadius(RoomType.LECTURE))
            }
            kind == 5 -> {
                canvas.saveLayerAlpha(rect, 51)
                paints.drawCell(canvas, rect, RoomStatus.FREE, RoomType.LECTURE)
                canvas.restore()
            }
            kind < 10 -> canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, paints.badgeFill[kind - 6])
            kind == 14 -> paints.drawStairs(canvas, rect.centerX(), rect.centerY())
            kind == 15 -> paints.drawTrees(canvas, rect)
            else -> {
                val type = when (kind) {
                    10 -> RoomType.COMPUTER_LAB
                    11 -> RoomType.LAB
                    12 -> RoomType.LIBRARY
                    else -> RoomType.HALL
                }
                paints.drawCell(canvas, rect, RoomStatus.FREE, type)
                paints.drawType(canvas, type, rect.centerX(), rect.centerY())
            }
        }
        canvas.restore()
    }
}
