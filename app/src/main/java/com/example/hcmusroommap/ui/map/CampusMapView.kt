package com.example.hcmusroommap.ui.map

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Picture
import android.graphics.RectF
import android.util.AttributeSet
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import androidx.core.graphics.withTranslation
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.hcmusroommap.BuildConfig
import com.example.hcmusroommap.R
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.domain.model.AisleKind
import com.example.hcmusroommap.domain.model.DecorationKind
import com.example.hcmusroommap.geometry.*
import com.example.hcmusroommap.state.MapState

/** A single rendering surface; gesture frames never leave this View as application state. */
class CampusMapView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    interface Listener {
        fun onMapTouch()
        fun onRoomTap(id: String)
        fun onBuildingHeaderTap(id: String)
        fun onEmptyTap()
        fun onCameraSettled(snapshot: CameraSnapshot)
    }
    var listener: Listener? = null
    private val paints = MapPaints(context)
    private val headerLayout = BuildingHeaderLayout()
    // Named differently from Canvas.density, which would win inside withTranslation blocks.
    private val screenDensity = paints.density
    private val stairsLabel = context.getString(R.string.stairs_label)
    private var geometry: CampusGeometry? = null
    private var camera: CameraTransform? = null
    private var state: MapState? = null
    private var pendingSnapshot: CameraSnapshot? = null
    private val hitTester = HitTester()
    private var buildings = emptyArray<BuildingDrawing>()
    private var decorations = emptyArray<DecorationDrawing>()
    private var world = RectF()
    private var backgroundPicture = Picture()
    private val viewportStart = FloatArray(2)
    private val viewportEnd = FloatArray(2)
    private var animator: ValueAnimator? = null
    private var flashAnimator: ValueAnimator? = null
    private var flashingRoomId: String? = null
    private var flashVisible = true
    private var topInset = 0f
    private var bottomInset = 0f
    private var leftInset = 0f
    private var rightInset = 0f
    private var multiTouch = false
    private var dragged = false
    private var tapDetected = false
    private var downX = 0f
    private var downY = 0f
    private var lastScaleEnd = Long.MIN_VALUE
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var focalX = 0f
    private var focalY = 0f
    var drawCount = 0L; private set
    // Updated only in debug builds; read directly by diagnostics without per-frame logging.

    private class RoomDrawing(val id: String, val code: String, val capacity: String,
        val type: RoomType, val rect: RectF, val drawRect: RectF, val radius: Float,
        val singleRoom: Boolean, val name: String) {
        var status = RoomStatus.FREE
        var selected = false
        var filtered = false
        var codeTextSize = 10f
        var capacityTextSize = 5.5f
        var nameTextSize = 11f
    }
    private class BuildingDrawing(val id: String, val name: String, val rect: RectF,
        val header: RectF, val floorRects: Array<RectF>, val floors: Array<String>, val rooms: Array<RoomDrawing>,
        val vertical: Boolean, val stairSegments: Array<RectF>, val stairAisle: RectF?) {
        var badge = ""
        var heat = 0
        var dimmed = false
        var nameWidthPx = 0f
        var shortNameWidthPx = 0f
        var badgeWidthPx = 0f
    }
    private class DecorationDrawing(val rect: RectF, val label: String, val kind: Int, val labelWidth: Float) {
        val rotated = rect.height() > rect.width()
        val labelX = if (kind == DecorationKind.GATE.ordinal) 470f else rect.centerX()
    }

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            multiTouch = true
            focalX = detector.focusX; focalY = detector.focusY
            return true
        }
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val c = camera ?: return false
            val panned = c.panBy(detector.focusX - focalX, detector.focusY - focalY)
            val zoomed = c.zoomBy(detector.scaleFactor, detector.focusX, detector.focusY)
            focalX = detector.focusX; focalY = detector.focusY
            if (panned || zoomed) invalidate()
            return true
        }
        override fun onScaleEnd(detector: ScaleGestureDetector) { lastScaleEnd = android.os.SystemClock.uptimeMillis() }
    })
    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
            // GestureDetector rebases its focal point on POINTER_UP, so the remaining finger can pan.
            if (!scaleDetector.isInProgress && e2.pointerCount == 1 && camera?.panBy(-distanceX, -distanceY) == true) invalidate()
            return true
        }
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            if (multiTouch || dragged || (lastScaleEnd != Long.MIN_VALUE && e.eventTime - lastScaleEnd < 180)) return true
            tapDetected = true
            return true
        }
    })

    init {
        isClickable = true
        contentDescription = context.getString(R.string.map_description)
        // Every up event must toggle independently, including the second tap of a double tap.
        gestureDetector.setOnDoubleTapListener(null)
        gestureDetector.setIsLongpressEnabled(false)
        scaleDetector.isQuickScaleEnabled = false
        setBackgroundColor(context.getColor(R.color.map_background))
    }

    fun setCampus(value: CampusGeometry, snapshot: CameraSnapshot? = null) {
        geometry = value
        camera = CameraTransform(value.contentBounds, value.overviewBounds, defaultPaddingPx = 4f * screenDensity,
            overscrollPx = 16f * screenDensity)
        camera?.setInsets(leftInset, topInset, rightInset, bottomInset)
        pendingSnapshot = snapshot
        world = RectF(0f, 0f, value.campus.worldWidth, value.campus.worldHeight)
        buildings = value.grids.map { grid ->
            BuildingDrawing(grid.building.id, grid.building.name, grid.rect.toRectF(), grid.header.toRectF(),
                grid.labels.map { it.toRectF() }.toTypedArray(),
                Array(grid.labels.size) { context.getString(R.string.floor_label, grid.floorAt(it)) },
                grid.roomIds.mapIndexed { index, id ->
                    val room = value.campus.roomById(id)!!
                    val rect = grid.cells[index].toRectF()
                    val drawRect = RectF(rect).apply { inset(1.2f, 1.2f) }
                    val radius = if (grid.building.singleRoom) 8f else paints.cornerRadius(room.type)
                    RoomDrawing(id, room.code, context.getString(R.string.room_capacity, room.capacity), room.type,
                        rect, drawRect, radius, grid.building.singleRoom, room.name.orEmpty())
                }.toTypedArray(), grid.vertical,
                if (grid.building.aisle.kind == AisleKind.STAIRS) grid.aisles.map { it.toRectF() }.toTypedArray() else emptyArray(),
                if (grid.building.aisle.kind == AisleKind.STAIRS) grid.aisleRect?.toRectF() else null)
        }.toTypedArray()
        paints.headerText.textSize = 11f * screenDensity
        for (b in buildings) {
            b.nameWidthPx = paints.headerText.measureText(b.name)
            b.shortNameWidthPx = paints.headerText.measureText(b.id)
            for (room in b.rooms) {
                // Cache sizes in world units: text scales with each cell, including at the first LOD.
                val codeSize = if (room.singleRoom) 18f else 10f
                paints.text.textSize = codeSize
                room.codeTextSize = codeSize * minOf(1f, (room.rect.width() - 6f) / paints.text.measureText(room.code))
                if (room.singleRoom && room.name.isNotEmpty()) {
                    paints.text.textSize = 11f
                    room.nameTextSize = 11f * minOf(1f, (room.rect.width() - 12f) / paints.text.measureText(room.name))
                }
                paints.text.textSize = 5.5f
                room.capacityTextSize = 5.5f * minOf(1f, (room.rect.width() - 17f) / paints.text.measureText(room.capacity))
            }
        }
        paints.text.textSize = 9f
        decorations = value.campus.decorations.map {
            DecorationDrawing(it.rect.toRectF(), it.label.orEmpty(), it.kind.ordinal, paints.text.measureText(it.label.orEmpty()))
        }.toTypedArray()
        rebuildBackground()
        if (width > 0 && height > 0) resizeCamera(width, height)
        val previous = state
        state = null
        if (previous != null) setState(previous)
    }

    fun setState(value: MapState) {
        if (value == state) return
        val occupancyChanged = value.occupancy != state?.occupancy
        state = value
        for (b in buildings) {
            if (occupancyChanged) {
                val occupancy = value.occupancy.getValue(b.id)
                b.badge = "${occupancy.used}/${occupancy.total}"
                paints.badgeText.textSize = 10f * screenDensity
                b.badgeWidthPx = paints.badgeText.measureText(b.badge)
                b.heat = occupancy.level.ordinal
            }
            b.dimmed = value.focusedBuildingId != null && value.focusedBuildingId != b.id
            for (room in b.rooms) {
                room.status = value.statusMap.getValue(room.id)
                room.selected = room.id in value.selectedIds
                room.filtered = value.matchingIds?.contains(room.id) == false
            }
        }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        cancelCameraAnimation()
        resizeCamera(w, h)
    }
    private fun resizeCamera(w: Int, h: Int) {
        val c = camera ?: return
        c.setViewport(w.toFloat(), h.toFloat())
        pendingSnapshot?.let { c.restore(it); pendingSnapshot = null }
    }

    /** Recorded in world units only when the campus geometry is replaced. */
    private fun rebuildBackground() {
        val picture = Picture()
        val canvas = picture.beginRecording(kotlin.math.ceil(world.width()).toInt().coerceAtLeast(1),
            kotlin.math.ceil(world.height()).toInt().coerceAtLeast(1))
        canvas.drawRect(world, paints.background)
        for (decoration in decorations) {
            if (decoration.kind == DecorationKind.TREES.ordinal) paints.drawTrees(canvas, decoration.rect)
            else canvas.drawRect(decoration.rect, paints.decorations[decoration.kind])
            val studyArea = decoration.kind == DecorationKind.STUDY_AREA.ordinal
            if (decoration.kind == DecorationKind.ROAD.ordinal) paints.drawRoadLine(canvas, decoration.rect)
            if (studyArea) canvas.drawRect(decoration.rect, paints.studyBorder)
        }
        for (b in buildings) {
            val r = b.rect
            canvas.drawRoundRect(r.left, r.top + 2f, r.right, r.bottom + 2f, 6f, 6f, paints.shadow)
            canvas.drawRoundRect(r, 6f, 6f, paints.body)
            paints.secondaryText.textSize = 9f
            for (i in b.floors.indices) {
                val label = b.floorRects[i]
                canvas.drawText(b.floors[i], label.centerX(), label.centerY() + 3f, paints.secondaryText)
            }
            val aisle = b.stairAisle
            if (aisle != null) {
                for (segment in b.stairSegments) {
                    paints.drawStairs(canvas,
                        if (b.vertical) segment.centerX() else segment.left + 9f,
                        if (b.vertical) segment.top + 9f else segment.centerY(), b.vertical)
                }
            }
        }
        picture.endRecording()
        backgroundPicture = picture
    }

    // KTX transform blocks inline into these helpers; they create no lambda objects per frame.
    private fun drawDecorationLabel(canvas: Canvas, decoration: DecorationDrawing, scale: Float) {
        val studyArea = decoration.kind == DecorationKind.STUDY_AREA.ordinal
        if (decoration.label.isNotEmpty()) {
            val rotated = if (studyArea) decoration.labelWidth * screenDensity / scale > decoration.rect.width() - 12f
                else decoration.rotated
            val length = if (rotated) decoration.rect.height() else decoration.rect.width()
            val thickness = if (rotated) decoration.rect.width() else decoration.rect.height()
            val labelPaint = if (decoration.kind == DecorationKind.GATE.ordinal) paints.gateText else paints.text
            labelPaint.textSize = 9f * minOf(screenDensity / scale,
                (length - 12f) / decoration.labelWidth, (thickness - 6f) / 9f)
            canvas.withTranslation(decoration.labelX, decoration.rect.centerY()) {
                if (rotated) canvas.rotate(if (studyArea) 90f else -90f)
                canvas.drawText(decoration.label, 0f, labelPaint.textSize * 0.35f, labelPaint)
            }
        }
    }

    private fun drawStairsLabel(canvas: Canvas, b: BuildingDrawing, scale: Float) {
        val aisle = b.stairAisle ?: return
        val aisleWidth = if (b.vertical) aisle.height() else aisle.width()
        if (aisleWidth * scale >= 18f * screenDensity) {
            paints.text.textSize = 10f
            canvas.withTranslation(if (b.vertical) aisle.centerX() else aisle.right - 9f,
                if (b.vertical) aisle.bottom - 9f else aisle.centerY()) {
                if (!b.vertical) canvas.rotate(90f)
                canvas.drawText(stairsLabel, 0f, 3f, paints.text)
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val c = camera ?: return
        if (BuildConfig.DEBUG) drawCount++
        c.screenToWorld(0f, 0f, viewportStart)
        c.screenToWorld(width.toFloat(), height.toFloat(), viewportEnd)
        drawMap(canvas, c)
    }

    private fun drawMap(canvas: Canvas, c: CameraTransform) {
        canvas.withTranslation(c.offsetX, c.offsetY) {
            canvas.scale(c.scale, c.scale)
            canvas.drawPicture(backgroundPicture)
            for (decoration in decorations) drawDecorationLabel(canvas, decoration, c.scale)
            for (b in buildings) {
                val r = b.rect
                if (r.right < viewportStart[0] || r.left > viewportEnd[0] ||
                    r.bottom < viewportStart[1] || r.top - 32f * screenDensity / c.scale > viewportEnd[1]) continue
                canvas.drawRoundRect(b.header, 6f, 6f, paints.heatTint[b.heat])
                headerLayout.compute(r.width() * c.scale, b.header.height() * c.scale,
                    b.nameWidthPx, b.shortNameWidthPx, b.badgeWidthPx, screenDensity)
                val inset = 3f * screenDensity / c.scale
                paints.headerText.textSize = headerLayout.nameSize / c.scale
                canvas.drawText(if (headerLayout.shortName) b.id else b.name, r.left + inset,
                    b.header.centerY() - (paints.headerText.ascent() + paints.headerText.descent()) / 2f,
                    paints.headerText)
                val badgeWidth = headerLayout.badgeWidth / c.scale
                val badgeHeight = headerLayout.badgeHeight / c.scale
                paints.badgeText.textSize = headerLayout.badgeTextSize / c.scale
                val badgeRight = r.right - inset
                val badgeBottom = if (headerLayout.badgeAbove) b.header.top - screenDensity / c.scale
                    else b.header.centerY() + badgeHeight / 2f
                canvas.drawRoundRect(badgeRight - badgeWidth, badgeBottom - badgeHeight, badgeRight, badgeBottom,
                    badgeHeight / 2f, badgeHeight / 2f, paints.badgeFill[b.heat])
                canvas.drawText(b.badge, badgeRight - badgeWidth / 2f,
                    badgeBottom - badgeHeight / 2f - (paints.badgeText.ascent() + paints.badgeText.descent()) / 2f,
                    paints.badgeText)
                drawStairsLabel(canvas, b, c.scale)
                for (room in b.rooms) {
                    val rect = room.rect
                    val drawRect = room.drawRect
                    val cellPixels = minOf(rect.width(), rect.height()) * c.scale
                    val strokeMargin = 3f * screenDensity / c.scale
                    if (room.filtered) canvas.saveLayerAlpha(drawRect.left - strokeMargin, drawRect.top - strokeMargin,
                        drawRect.right + strokeMargin, drawRect.bottom + strokeMargin, 51)
                    val selected = if (room.id == flashingRoomId) flashVisible else room.selected
                    if (selected) paints.drawSelection(canvas, drawRect, c.scale, room.radius)
                    else paints.drawCell(canvas, drawRect, room.status, room.type)
                    val textPaint = if (selected || room.status == RoomStatus.MINE) paints.textOnDark else paints.text
                    val showName = room.singleRoom && room.name.isNotEmpty() && cellPixels >= 42f * screenDensity
                    // Short-side equivalents of the original 26/60dp thresholds on a 40x28 cell.
                    if (cellPixels >= 18.2f * screenDensity) {
                        textPaint.textSize = room.codeTextSize
                        val baseline = if (room.singleRoom) drawRect.centerY() +
                            (if (showName) -5f else room.codeTextSize * 0.35f) else drawRect.top + 13f
                        canvas.drawText(room.code, drawRect.centerX(), baseline, textPaint)
                    }
                    if (showName) {
                        textPaint.textSize = room.nameTextSize
                        canvas.drawText(room.name, drawRect.centerX(), drawRect.centerY() + 12f, textPaint)
                    }
                    if (cellPixels >= 42f * screenDensity) {
                        if (!selected) paints.drawType(canvas, room.type, drawRect.left + 7f, drawRect.bottom - 7f)
                        textPaint.textSize = room.capacityTextSize
                        canvas.drawText(room.capacity, drawRect.centerX() + 5.5f, drawRect.bottom - 4f, textPaint)
                    }
                    if (room.filtered) canvas.restore()
                }
                if (b.dimmed) canvas.drawRect(r, paints.dim)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        tapDetected = false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            listener?.onMapTouch()
            cancelCameraAnimation()
            cancelFlash()
            multiTouch = false; dragged = false
            downX = event.x; downY = event.y
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        if (event.pointerCount > 1) multiTouch = true
        if (event.actionMasked == MotionEvent.ACTION_MOVE) {
            val dx = event.x - downX; val dy = event.y - downY
            if (dx * dx + dy * dy > touchSlop * touchSlop) dragged = true
        }
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        if (tapDetected) {
            // Dispatch the accessibility click exactly once, after the detector accepts a tap.
            performClick()
            val c = camera
            val g = geometry
            if (c != null && g != null) {
                when (val hit = hitTester.hit(event.x, event.y, c, g, 6 * screenDensity)) {
                    is HitResult.Room -> listener?.onRoomTap(hit.id)
                    is HitResult.BuildingHeader -> listener?.onBuildingHeaderTap(hit.id)
                    HitResult.None -> listener?.onEmptyTap()
                }
            }
        }
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            parent?.requestDisallowInterceptTouchEvent(false)
            reportCamera()
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }

    fun focusBuilding(id: String) {
        val g = geometry ?: return
        camera?.let { animateTo(it.fitTo(g.buildingRect(id), 24f * screenDensity)) }
    }
    fun animateToRoom(roomId: String) {
        val g = geometry ?: return
        val c = camera ?: return
        val room = g.roomRect(roomId)
        val targetScale = maxOf(c.scale, minOf(c.maxScale, c.defaultScale * 2.5f))
        animateTo(c.centerOn(room.centerX, room.centerY, targetScale))
    }
    fun resetView() { camera?.let { animateTo(it.defaultView()) } }
    fun setInsets(top: Float, bottom: Float) = setInsets(0f, top, 0f, bottom)

    fun setInsets(left: Float, top: Float, right: Float, bottom: Float) {
        if (leftInset == left && topInset == top && rightInset == right && bottomInset == bottom) return
        leftInset = left; topInset = top; rightInset = right; bottomInset = bottom
        val c = camera ?: return
        cancelCameraAnimation()
        c.setInsets(left, top, right, bottom)
        invalidate()
    }
    fun animateToFloor(buildingId: String, floor: Int) {
        val g = geometry ?: return
        camera?.let { animateTo(it.fitTo(g.floorRowRect(buildingId, floor), 24f * screenDensity)) }
    }
    fun flashRoom(id: String) {
        cancelFlash()
        flashingRoomId = id
        flashAnimator = ValueAnimator.ofInt(0, 3).apply {
            duration = 600
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                flashVisible = ((it.animatedFraction * 4).toInt() % 2) == 0
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    flashingRoomId = null; flashVisible = true; invalidate()
                }
            })
            start()
        }
    }
    private fun cancelFlash() {
        flashAnimator?.cancel(); flashAnimator = null
        flashingRoomId = null; flashVisible = true
    }
    fun animateTo(target: CameraTarget) {
        val c = camera ?: return
        cancelCameraAnimation()
        val startScale = c.scale; val startX = c.offsetX; val startY = c.offsetY
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 350
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener {
                val f = it.animatedFraction
                if (c.set(startScale + (target.scale - startScale) * f,
                    startX + (target.offsetX - startX) * f, startY + (target.offsetY - startY) * f)) invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animator === animation) {
                        animator = null
                        reportCamera()
                    }
                }
            })
            start()
        }
    }
    private fun cancelCameraAnimation() {
        val running = animator
        animator = null
        // A canceled camera must not emit a stale settled callback for the replaced animation.
        running?.cancel()
    }
    fun reportCamera() { camera?.let { if (it.width > 0) listener?.onCameraSettled(it.snapshot()) } }
    override fun onDetachedFromWindow() {
        cancelCameraAnimation()
        cancelFlash()
        reportCamera()
        if (BuildConfig.DEBUG) Log.d("CampusMapView", "Draws since creation: $drawCount")
        super.onDetachedFromWindow()
    }
    private fun WorldRect.toRectF() = RectF(left, top, right, bottom)
}
