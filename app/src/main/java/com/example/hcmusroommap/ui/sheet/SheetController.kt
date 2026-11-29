package com.example.hcmusroommap.ui.sheet

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.hcmusroommap.R
import com.example.hcmusroommap.databinding.ActivityMainBinding
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.state.MapState
import com.example.hcmusroommap.state.MapViewModel
import com.example.hcmusroommap.state.SheetSummary
import com.example.hcmusroommap.ui.MapLabels
import com.example.hcmusroommap.ui.controls.FabBounds
import com.example.hcmusroommap.ui.controls.ResetButtonController
import com.google.android.material.bottomsheet.BottomSheetBehavior
import java.time.format.DateTimeFormatter

class SheetController(
    private val activity: AppCompatActivity,
    private val binding: ActivityMainBinding,
    private val viewModel: MapViewModel,
    private val labels: MapLabels,
    private val sizeLegend: (Int, Int, Int, Int, Int) -> Unit,
    private val resetButton: ResetButtonController,
    private val onPanelExpandedChanged: (Boolean) -> Unit,
) {
    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM")
    private var sheet: BottomSheetBehavior<FrameLayout>? = null
    private lateinit var selectedAdapter: SelectedRoomAdapter
    private var previousState: MapState? = null
    private var sheetHeaderBound = false
    private var mapInsetTop = -1
    private var mapInsetBottom = -1
    private var navigationInset = 0

    val isExpanded: Boolean get() = sheet?.state == BottomSheetBehavior.STATE_EXPANDED

    init { setupSheet() }

    fun applyNavigationInset(bottom: Int) {
        navigationInset = bottom
        // The behavior can replace padding on its own view; this inner container owns it.
        binding.sheetContent.setPadding(0, 0, 0, navigationInset)
        sizeOverlays()
    }

    private fun setupSheet() {
        binding.bottomSheet?.let { bottomSheet ->
            val behavior = BottomSheetBehavior.from(bottomSheet)
            sheet = behavior
            behavior.isHideable = false
            behavior.isFitToContents = false
            behavior.isGestureInsetBottomIgnored = true
            behavior.skipCollapsed = false
            behavior.state = if (viewModel.state.value.sheetExpanded) BottomSheetBehavior.STATE_EXPANDED else BottomSheetBehavior.STATE_COLLAPSED
            behavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
                override fun onSlide(bottomSheet: View, slideOffset: Float) = Unit
                override fun onStateChanged(bottomSheet: View, newState: Int) {
                    // Both gestures can choose HALF_EXPANDED; it shares the expanded position.
                    if (newState == BottomSheetBehavior.STATE_HALF_EXPANDED) {
                        behavior.state = BottomSheetBehavior.STATE_EXPANDED
                        return
                    }
                    if (newState == BottomSheetBehavior.STATE_COLLAPSED || newState == BottomSheetBehavior.STATE_EXPANDED)
                        viewModel.setSheetExpanded(newState == BottomSheetBehavior.STATE_EXPANDED)
                }
            })
        }
        binding.sheetHeader.setOnClickListener { viewModel.setSheetExpanded(!viewModel.state.value.sheetExpanded) }
        binding.bookSelected.setOnClickListener { viewModel.bookSelected() }
        selectedAdapter = SelectedRoomAdapter(locate = {
            viewModel.setDetailRoom(it)
            binding.campusMap.animateToRoom(it)
            binding.campusMap.flashRoom(it)
        }, remove = viewModel::removeSelected)
        binding.selectedRooms.layoutManager = LinearLayoutManager(activity)
        binding.selectedRooms.adapter = selectedAdapter
        binding.selectedRooms.itemAnimator = null
    }

    fun render(state: MapState) {
        val campus = viewModel.repository.campus
        val summary = SheetSummary.from(state, campus, labels)
        val headerChanged = !sheetHeaderBound || binding.sheetSummary.text != summary.text ||
            binding.sheetSlot.text != binding.slotText.text ||
            binding.sheetSlot.isVisible != summary.showSlot ||
            binding.bookSelected.isVisible != summary.canBook
        binding.sheetSummary.isVisible = true
        binding.sheetSummary.text = summary.text
        binding.sheetSlot.isVisible = summary.showSlot
        binding.sheetSlot.text = binding.slotText.text
        binding.bookSelected.isVisible = summary.canBook
        binding.sheetScroll.isVisible = binding.sidePanel == null || state.sheetExpanded
        onPanelExpandedChanged(state.sheetExpanded)
        if (previousState?.sheetExpanded != state.sheetExpanded) {
            sheet?.state = if (state.sheetExpanded) BottomSheetBehavior.STATE_EXPANDED else BottomSheetBehavior.STATE_COLLAPSED
            if (binding.sidePanel != null) {
                binding.sheetSummary.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0,
                    if (state.sheetExpanded) R.drawable.ic_collapse else R.drawable.ic_expand, 0)
            }
        }
        binding.selectedHeading.isVisible = state.selectedIds.isNotEmpty()
        selectedAdapter.submitList(state.selectedIds.distinct().map { id ->
            val room = campus.roomById(id)!!
            SelectedRoomRow(id, room.code, labels.room(room, campus.building(room.buildingId)!!.name,
                state.statusMap.getValue(id)), state.matchingIds?.contains(id) == false, labels.roomTitle(room))
        })
        binding.detailSection.isVisible = state.detailRoomId != null
        state.detailRoomId?.let { id ->
            binding.detailTitle.text = activity.getString(R.string.detail_title, labels.roomTitle(campus.roomById(id)!!), state.slot.date.format(dateFormat))
            binding.periodTimeline.bind(state.detailPeriods, state.slot)
            binding.historyRows.text = if (state.detailHistory.isEmpty()) activity.getString(R.string.empty_history)
                else state.detailHistory.joinToString("\n\n") {
                    activity.getString(R.string.history_row, it.date.format(dateFormat), labels.periodLabel(it.startPeriod, it.endPeriod),
                        it.purpose, activity.getString(if (it.owner == BookingOwner.ME) R.string.owner_me else R.string.owner_other))
                }
        }
        if (previousState?.focusedBuildingId != state.focusedBuildingId || previousState?.statusMap != state.statusMap) {
            binding.floorRows.removeAllViews()
            state.focusedBuildingId?.let { id ->
                val building = campus.building(id)!!
                for (floor in building.floors downTo 1) {
                    val rooms = building.rooms.filter { it.floor == floor }
                    val row = com.google.android.material.button.MaterialButton(activity).apply {
                        val density = activity.resources.displayMetrics.density
                        strokeWidth = (1f * density).toInt()
                        strokeColor = ColorStateList.valueOf(activity.getColor(R.color.brand_outline))
                        backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                        setTextColor(activity.getColor(R.color.map_text))
                        cornerRadius = (14f * density).toInt()
                        gravity = Gravity.START or Gravity.CENTER_VERTICAL
                        text = activity.getString(R.string.floor_summary, floor, rooms.count { state.statusMap[it.id] == RoomStatus.FREE }, rooms.size)
                        building.floorNames[floor]?.let { text = activity.getString(R.string.named_floor_summary, text, it) }
                        setOnClickListener { binding.campusMap.animateToFloor(id, floor) }
                    }
                    binding.floorRows.addView(row)
                }
            }
        }
        sheetHeaderBound = true
        if (headerChanged || previousState?.sheetExpanded != state.sheetExpanded) sizeOverlays()
        previousState = state
    }

    fun sizeOverlays() {
        if (!::selectedAdapter.isInitialized) return
        val root = binding.root
        val w = root.width - root.paddingLeft - root.paddingRight
        val h = root.height - root.paddingTop - root.paddingBottom
        val panel = binding.sidePanel
        if (w <= 0 || h <= 0 || (panel == null && binding.topStrip.height == 0)) return
        val density = activity.resources.displayMetrics.density
        val margin = (12 * density).toInt()
        val fabW = binding.resetView.measuredWidth
        val fabH = binding.resetView.measuredHeight
        val top = if (panel == null) binding.topStrip.bottom - root.paddingTop + margin else 0
        val panelWidth = if (panel == null) 0 else SheetMetrics.sideColumnWidth(w, density)
        if (panel == null) sizeLegend(w, h, top, panelWidth, margin)
        val chip = binding.backChip.layoutParams as androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams
        val chipTop = if (panel == null) top else margin
        if (chip.topMargin != chipTop) { chip.topMargin = chipTop; binding.backChip.layoutParams = chip }
        if (panel != null) {
            val bodyVisible = viewModel.state.value.sheetExpanded || binding.legendCard.isVisible
            binding.panelBody?.let { if (it.isVisible != bodyVisible) it.isVisible = bodyVisible }
            val panelParams = panel.layoutParams as androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams
            val panelHeight = if (bodyVisible) h else LinearLayout.LayoutParams.WRAP_CONTENT
            if (panelParams.width != panelWidth || panelParams.height != panelHeight || panelParams.topMargin != top) {
                panelParams.width = panelWidth; panelParams.height = panelHeight; panelParams.topMargin = top
                panel.layoutParams = panelParams
            }
            val contentHeight = if (bodyVisible) LinearLayout.LayoutParams.MATCH_PARENT else LinearLayout.LayoutParams.WRAP_CONTENT
            if (binding.sheetContent.layoutParams.height != contentHeight)
                binding.sheetContent.layoutParams = binding.sheetContent.layoutParams.apply { height = contentHeight }
            if (binding.sheetHeader.layoutParams.height != LinearLayout.LayoutParams.WRAP_CONTENT)
                binding.sheetHeader.layoutParams = binding.sheetHeader.layoutParams.apply { height = LinearLayout.LayoutParams.WRAP_CONTENT }
            val rtl = root.layoutDirection == View.LAYOUT_DIRECTION_RTL
            binding.campusMap.setInsets(if (rtl) panelWidth.toFloat() else 0f, top.toFloat(),
                if (rtl) 0f else panelWidth.toFloat(), navigationInset.toFloat())
            if (fabW > 0 && fabH > 0) resetButton.setBounds(FabBounds(
                (margin + if (rtl) panelWidth else 0).toFloat(),
                (top + margin).toFloat(),
                (w - margin - (if (rtl) 0 else panelWidth) - fabW).toFloat(),
                (h - margin - navigationInset - fabH).toFloat(),
            ))
            binding.emptyCard.translationX = (if (rtl) panelWidth else -panelWidth) / 2f
            binding.emptyCard.translationY = (top - navigationInset) / 2f
            return
        }
        val sheet = sheet ?: return
        val bottomSheet = binding.bottomSheet ?: return
        if (!sheetHeaderBound) return
        val sheetHeight = (h * 0.60f).toInt().coerceAtLeast(1)
        val header = binding.sheetHeader
        if (header.layoutParams.height != LinearLayout.LayoutParams.WRAP_CONTENT)
            header.layoutParams = header.layoutParams.apply { this.height = LinearLayout.LayoutParams.WRAP_CONTENT }
        header.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val peek = SheetMetrics.peek(header.measuredHeight, navigationInset, sheetHeight)
        if (sheet.maxHeight != sheetHeight) sheet.maxHeight = sheetHeight
        val expandedOffset = root.height - sheetHeight
        if (sheet.expandedOffset != expandedOffset) sheet.expandedOffset = expandedOffset
        // Any nested-scroll half stop coincides with the single expanded position.
        val halfExpandedRatio = sheetHeight.toFloat() / root.height
        if (sheet.halfExpandedRatio != halfExpandedRatio) sheet.halfExpandedRatio = halfExpandedRatio
        if (sheet.peekHeight != peek) sheet.peekHeight = peek
        if (bottomSheet.layoutParams.height != sheetHeight) {
            bottomSheet.layoutParams = bottomSheet.layoutParams.apply { this.height = sheetHeight }
        }
        if (mapInsetTop != top || mapInsetBottom != peek) {
            mapInsetTop = top; mapInsetBottom = peek
            binding.campusMap.setInsets(top.toFloat(), peek.toFloat())
        }
        if (fabW > 0 && fabH > 0) resetButton.setBounds(FabBounds(
            margin.toFloat(), top.toFloat(),
            (w - margin - fabW).toFloat(), (h - margin - peek - fabH).toFloat(),
        ))
        binding.emptyCard.translationY = (top - peek) / 2f
    }

}
