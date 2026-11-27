package com.example.hcmusroommap.ui.controls

import android.annotation.SuppressLint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.interpolator.view.animation.FastOutSlowInInterpolator

@SuppressLint("ClickableViewAccessibility")
class ResetButtonController(
    private val fab: View,
    initial: FabPosition,
    private val onMoved: (FabPosition) -> Unit,
) {
    private var position = initial
    private var bounds: FabBounds? = null
    private val touchSlop = ViewConfiguration.get(fab.context).scaledTouchSlop.toFloat()
    private val interpolator = FastOutSlowInInterpolator()
    private var downX = 0f
    private var downY = 0f
    private var startX = 0f
    private var startY = 0f
    private var dragging = false

    // Bounds share sizeOverlays' origin inside the root padding. START is on the
    // right in RTL, so account for the fixed layout origin when translating.
    private val originX: Float get() = (fab.left - ((fab.parent as? View)?.paddingLeft ?: 0)).toFloat()
    private val originY: Float get() = (fab.top - ((fab.parent as? View)?.paddingTop ?: 0)).toFloat()

    val resolvedFraction: Float get() {
        val b = bounds ?: return position.fraction.coerceIn(0f, 1f)
        return if (b.bottom <= b.top) 0f
            else ((fab.translationY + originY - b.top) / (b.bottom - b.top)).coerceIn(0f, 1f)
    }

    init {
        fab.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (!dragging) place(animate = false)
        }
        fab.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    fab.animate().cancel()
                    fab.scaleX = 1f
                    fab.scaleY = 1f
                    dragging = false
                    downX = event.rawX
                    downY = event.rawY
                    startX = fab.translationX + originX
                    startY = fab.translationY + originY
                    fab.isPressed = true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    val b = bounds
                    if (b != null) {
                        if (!dragging && dx * dx + dy * dy > touchSlop * touchSlop) {
                            dragging = true
                            fab.isPressed = false
                            fab.parent?.requestDisallowInterceptTouchEvent(true)
                            fab.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            fab.animate().scaleX(1.1f).scaleY(1.1f).setDuration(100).start()
                        }
                        if (dragging) {
                            fab.translationX = FabPlacement.clampX(startX + dx, b) - originX
                            fab.translationY = FabPlacement.clampY(startY + dy, b) - originY
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    fab.isPressed = false
                    if (dragging) {
                        bounds?.let {
                            position = FabPlacement.snap(fab.translationX + originX,
                                fab.translationY + originY, fab.width.toFloat(), it)
                        }
                        dragging = false
                        place(animate = true)
                        onMoved(position)
                    } else {
                        fab.performClick()
                    }
                    fab.parent?.requestDisallowInterceptTouchEvent(false)
                }
                MotionEvent.ACTION_CANCEL -> {
                    fab.isPressed = false
                    dragging = false
                    place(animate = true)
                    fab.parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            true
        }
    }

    fun setBounds(b: FabBounds) {
        if (bounds == b) return
        bounds = b
        if (dragging) {
            fab.translationX = FabPlacement.clampX(fab.translationX + originX, b) - originX
            fab.translationY = FabPlacement.clampY(fab.translationY + originY, b) - originY
        } else {
            place(animate = false)
        }
    }

    private fun place(animate: Boolean) {
        val b = bounds ?: return
        val (x, y) = FabPlacement.resolve(position, b)
        fab.animate().cancel()
        if (animate) {
            fab.animate().translationX(x - originX).translationY(y - originY)
                .scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(interpolator).start()
        } else {
            fab.translationX = x - originX
            fab.translationY = y - originY
            fab.scaleX = 1f
            fab.scaleY = 1f
        }
    }
}
