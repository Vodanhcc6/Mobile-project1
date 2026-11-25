package com.example.hcmusroommap.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.example.hcmusroommap.R
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.RoomType

/** Shared map/legend visual vocabulary. All graphics objects are created here once. */
class MapPaints(private val context: Context) {
    val density = context.resources.displayMetrics.density
    private fun fill(id: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(id) }
    val statuses = arrayOf(fill(R.color.map_free), fill(R.color.map_booked),
        fill(R.color.map_mine), fill(R.color.map_unavailable))
    val heat = arrayOf(fill(R.color.map_heat_low), fill(R.color.map_heat_medium),
        fill(R.color.map_heat_high), fill(R.color.map_heat_full))
    val decorations = arrayOf(fill(R.color.map_road), fill(R.color.map_gate), fill(R.color.map_yard),
        fill(R.color.map_parking), fill(R.color.map_canteen))
    val background = fill(R.color.map_background)
    val body = fill(R.color.map_body)
    val dim = fill(R.color.map_dim)
    val border = fill(R.color.map_border).apply { style = Paint.Style.STROKE; strokeWidth = 0.7f }
    val selected = fill(R.color.map_selected).apply { style = Paint.Style.STROKE }
    val text = fill(R.color.map_text).apply { textAlign = Paint.Align.CENTER }
    val headerText = fill(R.color.map_text)
    val badgeText = fill(R.color.map_text).apply { textAlign = Paint.Align.RIGHT }
    val symbol = fill(R.color.map_text).apply { textAlign = Paint.Align.CENTER; textSize = 10f }
    val glyph = fill(R.color.map_text).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    private val hatchPath = Path().apply { moveTo(-4f, 8f); lineTo(8f, -4f); moveTo(4f, 12f); lineTo(12f, 4f) }
    val hatch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val tile = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val stroke = fill(R.color.map_border).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
        Canvas(tile).drawPath(hatchPath, stroke)
        shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    fun drawCell(canvas: Canvas, rect: RectF, status: RoomStatus, type: RoomType) {
        val rounded = type == RoomType.LAB || type == RoomType.COMPUTER_LAB
        val radius = if (rounded) 4f else 0f
        canvas.drawRoundRect(rect, radius, radius, statuses[status.ordinal])
        canvas.drawRoundRect(rect, radius, radius, border)
        if (status == RoomStatus.UNAVAILABLE) canvas.drawRoundRect(rect, radius, radius, hatch)
        if (status == RoomStatus.BOOKED) canvas.drawCircle(rect.left + 4f, rect.top + 4f, 1.8f, symbol)
        if (status == RoomStatus.MINE) canvas.drawText("★", rect.left + 5f, rect.top + 9f, symbol)
    }

    fun drawSelection(canvas: Canvas, rect: RectF, scale: Float) {
        selected.strokeWidth = 3f * density / scale
        canvas.drawRect(rect, selected)
        val x = rect.right - 8f; val y = rect.top + 6f
        canvas.drawLine(x - 3f, y, x, y + 3f, selected)
        canvas.drawLine(x, y + 3f, x + 5f, y - 3f, selected)
    }

    fun drawType(canvas: Canvas, type: RoomType, x: Float, y: Float) {
        when (type) {
            RoomType.COMPUTER_LAB, RoomType.LAB -> {
                canvas.drawRect(x - 4f, y - 3f, x + 4f, y + 2f, glyph)
                canvas.drawLine(x, y + 2f, x, y + 4f, glyph)
                canvas.drawLine(x - 3f, y + 4f, x + 3f, y + 4f, glyph)
            }
            RoomType.LIBRARY -> {
                canvas.drawRect(x - 5f, y - 4f, x + 5f, y + 4f, glyph)
                canvas.drawLine(x, y - 4f, x, y + 4f, glyph)
            }
            RoomType.HALL -> {
                canvas.drawRect(x - 6f, y - 4f, x + 6f, y + 4f, glyph)
                canvas.drawLine(x - 6f, y - 1f, x + 6f, y - 1f, glyph)
            }
            RoomType.LECTURE -> Unit
        }
    }
}
