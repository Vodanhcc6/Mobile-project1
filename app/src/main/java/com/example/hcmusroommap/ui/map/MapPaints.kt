package com.example.hcmusroommap.ui.map

import android.content.Context
import android.graphics.BitmapShader
import android.graphics.DashPathEffect
import android.graphics.Typeface
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.example.hcmusroommap.R
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.domain.model.DecorationKind

/** Shared map/legend visual vocabulary. All graphics objects are created here once. */
class MapPaints(private val context: Context) {
    val density = context.resources.displayMetrics.density
    private fun fill(id: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(id) }
    val statuses = arrayOf(fill(R.color.map_free), fill(R.color.map_booked),
        fill(R.color.map_mine), fill(R.color.map_unavailable))
    val badgeFill = arrayOf(fill(R.color.map_heat_low), fill(R.color.map_heat_medium),
        fill(R.color.map_heat_high), fill(R.color.map_heat_full))
    val heatTint = Array(4) { Paint(badgeFill[it]).apply { alpha = 0x2E } }
    val decorations = arrayOf(fill(R.color.map_road), fill(R.color.map_gate), fill(R.color.map_yard),
        fill(R.color.map_parking), fill(R.color.map_canteen), fill(R.color.map_trees), fill(R.color.map_office),
        fill(R.color.map_study_area))
    val background = fill(R.color.map_background)
    val body = fill(R.color.map_body)
    val dim = fill(R.color.map_dim)
    val border = fill(R.color.map_border).apply { style = Paint.Style.STROKE; strokeWidth = 0.7f }
    val studyBorder = fill(R.color.map_study_border).apply { style = Paint.Style.STROKE; strokeWidth = 0.7f }
    private val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    val freeStroke = fill(R.color.map_free_stroke).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f }
    val bookedMark = fill(R.color.map_booked_mark)
    val selected = fill(R.color.map_selected).apply { style = Paint.Style.STROKE }
    val selectedFill = fill(R.color.map_selected)
    val selectedRing = fill(R.color.map_selected_dark).apply { style = Paint.Style.STROKE }
    val shadow = fill(R.color.map_shadow)
    private val roadDash = DashPathEffect(floatArrayOf(8f, 6f), 0f)
    val roadLine = fill(R.color.map_road_line).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.5f; pathEffect = roadDash
    }
    val treesLight = fill(R.color.map_trees_light)
    val text = fill(R.color.map_text).apply { textAlign = Paint.Align.CENTER; typeface = medium }
    val textOnDark = Paint(text).apply { color = context.getColor(R.color.map_text_on_dark) }
    val secondaryText = fill(R.color.map_text_secondary).apply {
        textAlign = Paint.Align.CENTER; typeface = medium; textSize = 9f
    }
    val headerText = fill(R.color.map_text).apply { typeface = bold }
    val gateText = fill(R.color.map_selected).apply { typeface = bold; textAlign = Paint.Align.CENTER }
    val badgeText = fill(R.color.map_text_on_dark).apply { typeface = bold; textAlign = Paint.Align.CENTER }
    val symbol = fill(R.color.map_text).apply { textAlign = Paint.Align.CENTER; textSize = 10f }
    private val symbolOnDark = Paint(textOnDark).apply { textSize = 10f }
    private val check = fill(R.color.map_text_on_dark).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f }
    val glyph = fill(R.color.map_text).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    private val stairsPath = Path().apply {
        moveTo(-6f, 6f); lineTo(-3f, 6f); lineTo(-3f, 3f); lineTo(0f, 3f)
        lineTo(0f, 0f); lineTo(3f, 0f); lineTo(3f, -3f); lineTo(6f, -3f); lineTo(6f, -6f)
    }
    private val hatchPath = Path().apply { moveTo(-4f, 8f); lineTo(8f, -4f); moveTo(4f, 12f); lineTo(12f, 4f) }
    private val hatchStroke = fill(R.color.map_hatch).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    private val hatchTile = createBitmap(8, 8).apply {
        Canvas(this).drawPath(hatchPath, hatchStroke)
    }
    val hatch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BitmapShader(hatchTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    fun drawStairs(canvas: Canvas, x: Float, y: Float, verticalBuilding: Boolean = false) {
        canvas.withTranslation(x, y) {
            if (verticalBuilding) canvas.rotate(90f)
            canvas.drawPath(stairsPath, border)
        }
    }

    fun drawTrees(canvas: Canvas, rect: RectF) {
        val vertical = rect.height() > rect.width()
        val length = if (vertical) rect.height() else rect.width()
        val radius = minOf(7f, minOf(rect.width(), rect.height()) / 3f)
        var along = radius + 4f
        while (along <= length - radius) {
            val x = if (vertical) rect.centerX() else rect.left + along
            val y = if (vertical) rect.top + along else rect.centerY()
            canvas.drawCircle(x, y, radius, decorations[DecorationKind.TREES.ordinal])
            canvas.drawCircle(x - radius * 0.25f, y - radius * 0.25f, radius * 0.55f, treesLight)
            along += 24f
        }
    }

    fun drawRoadLine(canvas: Canvas, rect: RectF) {
        if (rect.width() >= rect.height())
            canvas.drawLine(rect.left, rect.centerY(), rect.right, rect.centerY(), roadLine)
        else canvas.drawLine(rect.centerX(), rect.top, rect.centerX(), rect.bottom, roadLine)
    }

    fun cornerRadius(type: RoomType): Float = when (type) {
        RoomType.LECTURE -> 3.5f
        RoomType.LAB, RoomType.COMPUTER_LAB -> 6f
        RoomType.LIBRARY -> 4f
        RoomType.HALL -> 8f
    }

    fun drawCell(canvas: Canvas, rect: RectF, status: RoomStatus, type: RoomType) {
        val radius = cornerRadius(type)
        canvas.drawRoundRect(rect, radius, radius, statuses[status.ordinal])
        when (status) {
            RoomStatus.FREE -> canvas.drawRoundRect(rect, radius, radius, freeStroke)
            RoomStatus.BOOKED -> canvas.drawCircle(rect.left + 4f, rect.top + 4f, 1.8f, bookedMark)
            RoomStatus.MINE -> canvas.drawText("\u2605", rect.left + 5f, rect.top + 9f, symbolOnDark)
            RoomStatus.UNAVAILABLE -> {
                canvas.drawRoundRect(rect, radius, radius, hatch)
                canvas.drawRoundRect(rect, radius, radius, border)
            }
        }
    }

    fun drawSelection(canvas: Canvas, rect: RectF, scale: Float, radius: Float) {
        canvas.drawRoundRect(rect, radius, radius, selectedFill)
        selectedRing.strokeWidth = 2f * density / scale
        canvas.drawRoundRect(rect, radius, radius, selectedRing)
        val x = rect.right - 8f; val y = rect.top + 6f
        canvas.drawLine(x - 3f, y, x, y + 3f, check)
        canvas.drawLine(x, y + 3f, x + 5f, y - 3f, check)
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
