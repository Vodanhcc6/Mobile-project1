package com.example.hcmusroommap.ui

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.hcmusroommap.R
import com.example.hcmusroommap.data.BookingGenerator
import com.example.hcmusroommap.data.CampusRepository
import com.example.hcmusroommap.databinding.ActivityMainBinding
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.domain.FilterCriteria
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.geometry.CameraSnapshot
import com.example.hcmusroommap.geometry.CampusGeometry
import com.example.hcmusroommap.state.Effect
import com.example.hcmusroommap.state.MapState
import com.example.hcmusroommap.state.MapViewModel
import com.example.hcmusroommap.state.SheetSummary
import com.example.hcmusroommap.ui.sheet.SelectedRoomAdapter
import com.example.hcmusroommap.ui.sheet.SelectedRoomRow
import com.example.hcmusroommap.ui.legend.LegendSwatchView
import com.example.hcmusroommap.ui.map.CampusMapView
import com.example.hcmusroommap.ui.map.MapPaints
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.chip.Chip
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.CompositeDateValidator
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity(), CampusMapView.Listener {
    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: MapViewModel
    private val clock = Clock.systemDefaultZone()
    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM")
    private lateinit var labels: MapLabels
    private var sheet: BottomSheetBehavior<FrameLayout>? = null
    private lateinit var selectedAdapter: SelectedRoomAdapter
    private var searchJob: Job? = null
    private var syncingSearch = false
    private var previousState: MapState? = null
    private var navigationInset = 0
    private var imeVisible = false
    private val searchBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = dismissSearch()
    }
    private val focusBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (viewModel.state.value.sheetExpanded || sheet?.state == BottomSheetBehavior.STATE_EXPANDED)
                viewModel.setSheetExpanded(false)
            else exitFocus()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val repository = CampusRepository(assets.open("campus.json").bufferedReader().use { it.readText() },
            BookingGenerator(), LocalDate.now(clock))
        viewModel = ViewModelProvider(this, MapViewModel.Factory(repository, clock))[MapViewModel::class.java]
        labels = MapLabels(this)
        binding.campusMap.listener = this
        binding.campusMap.setCampus(CampusGeometry(viewModel.repository.campus), viewModel.cameraSnapshot)
        binding.campusMap.setState(viewModel.state.value)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            // BottomSheetBehavior positions against the full parent bottom, ignoring parent padding.
            // Include navigation clearance inside the sheet and its peek instead.
            navigationInset = bars.bottom
            view.setPadding(bars.left, bars.top, bars.right, 0)
            // The behavior can replace padding on its own view; this inner container owns it.
            binding.sheetContent.setPadding(0, 0, 0, navigationInset)
            val nextImeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (imeVisible && !nextImeVisible) dismissSearch()
            imeVisible = nextImeVisible
            sizeOverlays()
            insets
        }
        onBackPressedDispatcher.addCallback(this, focusBack)
        onBackPressedDispatcher.addCallback(this, searchBack)
        binding.backChip.setOnClickListener { exitFocus() }
        binding.legendToggle.setOnClickListener {
            binding.legendCard.isVisible = !binding.legendCard.isVisible
            binding.legendToggle.isSelected = binding.legendCard.isVisible
        }
        buildLegend()
        setupControls()
        setupSheet()
        binding.root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> sizeOverlays() }
        binding.topStrip.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> sizeOverlays() }
        ViewCompat.requestApplyInsets(binding.root)
        @Suppress("UNCHECKED_CAST")
        (supportFragmentManager.findFragmentByTag("datePicker") as? MaterialDatePicker<Long>)?.let(::bindDatePicker)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect { render(it) } }
                launch { viewModel.effects.collect { showEffect(it) } }
            }
        }
    }

    private fun render(state: MapState) {
        binding.campusMap.setState(state)
        binding.slotText.text = labels.slot(state.slot, LocalDate.now(clock))
        focusBack.isEnabled = state.focusedBuildingId != null || state.sheetExpanded
        binding.backChip.isVisible = state.focusedBuildingId != null
        state.focusedBuildingId?.let {
            binding.backChip.text = getString(R.string.focus_back, viewModel.repository.campus.building(it)!!.name)
        }
        renderFilters(state)
        renderSheet(state)
        previousState = state
    }

    private fun setupControls() {
        binding.slotText.setOnClickListener { openDatePicker() }
        binding.currentSlot.setOnClickListener { viewModel.resetSlot() }
        binding.searchField.doAfterTextChanged {
            if (!syncingSearch) {
                searchJob?.cancel()
                val query = it.toString()
                searchJob = lifecycleScope.launch {
                    delay(200)
                    viewModel.setFilter(viewModel.state.value.filter.copy(query = query))
                }
            }
        }
        binding.searchField.setOnFocusChangeListener { _, focused -> searchBack.isEnabled = focused }
        binding.searchField.setOnEditorActionListener { _, _, _ ->
            dismissSearch()
            true
        }
        binding.buildingFilter.setOnClickListener {
            val buildings = viewModel.repository.campus.buildings
            multiChoice(R.string.filter_building, buildings.map { it.id }, buildings.map { it.name },
                viewModel.state.value.filter.buildingIds) {
                viewModel.setFilter(viewModel.state.value.filter.copy(buildingIds = it))
            }
        }
        binding.typeFilter.setOnClickListener {
            multiChoice(R.string.filter_type, RoomType.entries, RoomType.entries.map(labels::type),
                viewModel.state.value.filter.types) {
                viewModel.setFilter(viewModel.state.value.filter.copy(types = it))
            }
        }
        binding.statusFilter.setOnClickListener {
            multiChoice(R.string.filter_status, RoomStatus.entries, RoomStatus.entries.map(labels::status),
                viewModel.state.value.filter.statuses) {
                viewModel.setFilter(viewModel.state.value.filter.copy(statuses = it))
            }
        }
        binding.buildingFilter.setOnCloseIconClickListener { viewModel.setFilter(viewModel.state.value.filter.copy(buildingIds = emptySet())) }
        binding.typeFilter.setOnCloseIconClickListener { viewModel.setFilter(viewModel.state.value.filter.copy(types = emptySet())) }
        binding.statusFilter.setOnCloseIconClickListener { viewModel.setFilter(viewModel.state.value.filter.copy(statuses = emptySet())) }
        binding.clearFilters.setOnClickListener { clearFilters() }
        binding.emptyClear.setOnClickListener { clearFilters() }
    }

    private fun clearFilters() {
        dismissSearch()
        searchJob?.cancel()
        syncingSearch = true
        binding.searchField.setText("")
        syncingSearch = false
        viewModel.setFilter(FilterCriteria())
    }

    private fun dismissSearch() {
        if (binding.searchField.hasFocus()) {
            binding.searchField.clearFocus()
            binding.root.requestFocus()
        }
        WindowCompat.getInsetsController(window, binding.root).hide(WindowInsetsCompat.Type.ime())
    }

    private fun <T> multiChoice(title: Int, values: List<T>, names: List<String>, selected: Set<T>, apply: (Set<T>) -> Unit) {
        val checked = BooleanArray(values.size) { values[it] in selected }
        MaterialAlertDialogBuilder(this).setTitle(title)
            .setMultiChoiceItems(names.toTypedArray(), checked) { _, index, isChecked -> checked[index] = isChecked }
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.apply) { _, _ -> apply(values.filterIndexed { index, _ -> checked[index] }.toSet()) }
            .show()
    }

    private fun renderFilters(state: MapState) {
        val filter = state.filter
        if (previousState?.filter?.query != filter.query && binding.searchField.text.toString() != filter.query) {
            searchJob?.cancel()
            syncingSearch = true
            binding.searchField.setText(filter.query)
            binding.searchField.setSelection(filter.query.length)
            syncingSearch = false
        }
        fun chip(chip: Chip, title: Int, summary: Int, values: List<String>) {
            chip.setOnCheckedChangeListener(null)
            chip.isCheckable = true
            chip.isChecked = values.isNotEmpty()
            chip.isCloseIconVisible = values.isNotEmpty()
            chip.text = if (values.isEmpty()) getString(title) else getString(summary, values.joinToString(", "))
            chip.closeIconContentDescription = getString(R.string.clear_criterion, getString(title))
            // A chip opens a dialog; only confirmed criteria determine its checked state.
            chip.setOnCheckedChangeListener { button, _ ->
                if (button.isChecked != values.isNotEmpty()) button.isChecked = values.isNotEmpty()
            }
        }
        chip(binding.buildingFilter, R.string.filter_building, R.string.building_filter_summary, filter.buildingIds.toList())
        chip(binding.typeFilter, R.string.filter_type, R.string.type_filter_summary, filter.types.map(labels::type))
        chip(binding.statusFilter, R.string.filter_status, R.string.status_filter_summary, filter.statuses.map(labels::status))
        binding.clearFilters.isVisible = filter.isActive
        binding.emptyCard.isVisible = state.matchingIds?.isEmpty() == true
        val previous = previousState
        if (previous != null && (previous.filter != filter || previous.matchingIds != state.matchingIds)) {
            if (state.matchingIds?.size == 1) binding.campusMap.animateToRoom(state.matchingIds.single())
            else if (filter.buildingIds.size == 1 && filter.buildingIds != previous.filter.buildingIds)
                binding.campusMap.focusBuilding(filter.buildingIds.single())
        }
    }

    private fun openDatePicker() {
        if (supportFragmentManager.findFragmentByTag("datePicker") != null) return
        val today = LocalDate.now(clock)
        fun millis(date: LocalDate) = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val start = millis(today); val end = millis(today.plusDays(13))
        val selection = millis(viewModel.state.value.slot.date).coerceIn(start, end)
        val constraints = CalendarConstraints.Builder().setStart(start).setEnd(end).setOpenAt(selection)
            .setValidator(CompositeDateValidator.allOf(listOf(DateValidatorPointForward.from(start), DateValidatorPointBackward.before(end))))
            .build()
        val picker = MaterialDatePicker.Builder.datePicker().setTitleText(R.string.choose_date)
            .setSelection(selection).setCalendarConstraints(constraints).build()
        bindDatePicker(picker)
        picker.show(supportFragmentManager, "datePicker")
    }

    private fun bindDatePicker(picker: MaterialDatePicker<Long>) {
        picker.clearOnPositiveButtonClickListeners()
        picker.addOnPositiveButtonClickListener { millis ->
            val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            PeriodPickerDialog.create(viewModel.state.value.slot.copy(date = date)).show(supportFragmentManager, "periodPicker")
        }
    }

    fun applySlot(slot: TimeSlot) {
        val today = LocalDate.now(clock)
        // A dialog may remain open across midnight; recheck its date before applying.
        if (slot.date in today..today.plusDays(13)) viewModel.setSlot(slot)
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
        binding.selectedRooms.layoutManager = LinearLayoutManager(this)
        binding.selectedRooms.adapter = selectedAdapter
        binding.selectedRooms.itemAnimator = null
    }

    private fun renderSheet(state: MapState) {
        val campus = viewModel.repository.campus
        val summary = SheetSummary.from(state, campus, labels)
        val showSummary = binding.sidePanel == null || state.sheetExpanded
        binding.sheetSummary.isVisible = showSummary
        binding.sheetSummary.text = summary.text
        binding.sheetSlot.isVisible = showSummary && summary.showSlot
        binding.sheetSlot.text = binding.slotText.text
        binding.bookSelected.isVisible = showSummary && summary.canBook
        binding.sheetScroll.isVisible = showSummary
        if (previousState?.sheetExpanded != state.sheetExpanded) {
            sheet?.state = if (state.sheetExpanded) BottomSheetBehavior.STATE_EXPANDED else BottomSheetBehavior.STATE_COLLAPSED
            sizeOverlays()
        }
        binding.selectedHeading.isVisible = state.selectedIds.isNotEmpty()
        selectedAdapter.submitList(state.selectedIds.distinct().map { id ->
            val room = campus.roomById(id)!!
            SelectedRoomRow(id, room.code, labels.room(room, campus.building(room.buildingId)!!.name,
                state.statusMap.getValue(id)), state.matchingIds?.contains(id) == false)
        })
        binding.detailSection.isVisible = state.detailRoomId != null
        state.detailRoomId?.let { id ->
            binding.detailTitle.text = getString(R.string.detail_title, campus.roomById(id)!!.code, state.slot.date.format(dateFormat))
            binding.periodTimeline.bind(state.detailPeriods, state.slot)
            binding.historyRows.text = if (state.detailHistory.isEmpty()) getString(R.string.empty_history)
                else state.detailHistory.joinToString("\n\n") {
                    getString(R.string.history_row, it.date.format(dateFormat), labels.periodLabel(it.startPeriod, it.endPeriod),
                        it.purpose, getString(if (it.owner == BookingOwner.ME) R.string.owner_me else R.string.owner_other))
                }
        }
        if (previousState?.focusedBuildingId != state.focusedBuildingId || previousState?.statusMap != state.statusMap) {
            binding.floorRows.removeAllViews()
            state.focusedBuildingId?.let { id ->
                val building = campus.building(id)!!
                for (floor in building.floors downTo 1) {
                    val rooms = building.rooms.filter { it.floor == floor }
                    val row = com.google.android.material.button.MaterialButton(this).apply {
                        text = getString(R.string.floor_summary, floor, rooms.count { state.statusMap[it.id] == RoomStatus.FREE }, rooms.size)
                        setOnClickListener { binding.campusMap.animateToFloor(id, floor) }
                    }
                    binding.floorRows.addView(row)
                }
            }
        }
    }

    private fun buildLegend() {
        val paints = MapPaints(this)
        val density = resources.displayMetrics.density
        resources.getStringArray(R.array.legend_labels).forEachIndexed { index, label ->
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
            row.addView(LegendSwatchView(this, index, paints), LinearLayout.LayoutParams((40 * density).toInt(), (38 * density).toInt()))
            row.addView(TextView(this).apply { text = label; textSize = 12f },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            binding.legendRows.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun sizeOverlays() {
        if (!::selectedAdapter.isInitialized) return
        val root = binding.root
        val w = root.width - root.paddingLeft - root.paddingRight
        val h = root.height - root.paddingTop - root.paddingBottom
        if (w <= 0 || h <= 0 || binding.topStrip.height == 0) return
        val density = resources.displayMetrics.density
        val margin = (12 * density).toInt()
        val panel = binding.sidePanel
        val top = binding.topStrip.bottom - root.paddingTop + if (panel == null) margin else 0
        val panelWidth = if (panel == null) 0 else if (viewModel.state.value.sheetExpanded)
            (w * 0.36f).toInt().coerceIn((280 * density).toInt(), (420 * density).toInt())
            else (56 * density).toInt()
        val params = binding.legendCard.layoutParams as androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams
        // Stay to the right of the center in both orientations, with independently scrollable content.
        val width = (w * if (w > h) 0.30f else 0.45f).toInt()
        val height = (h * 0.48f).toInt().coerceAtMost((h - top - margin).coerceAtLeast(1))
        if (params.width != width || params.height != height || params.topMargin != top ||
            params.marginEnd != margin + panelWidth) {
            params.width = width; params.height = height; params.topMargin = top
            params.marginEnd = margin + panelWidth
            binding.legendCard.layoutParams = params
        }
        val chip = binding.backChip.layoutParams as androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams
        if (chip.topMargin != top) { chip.topMargin = top; binding.backChip.layoutParams = chip }
        if (panel != null) {
            val panelParams = panel.layoutParams as androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams
            val panelHeight = (h - top).coerceAtLeast(1)
            if (panelParams.width != panelWidth || panelParams.height != panelHeight || panelParams.topMargin != top) {
                panelParams.width = panelWidth; panelParams.height = panelHeight; panelParams.topMargin = top
                panel.layoutParams = panelParams
            }
            val expanded = viewModel.state.value.sheetExpanded
            val headerHeight = if (expanded) LinearLayout.LayoutParams.WRAP_CONTENT else LinearLayout.LayoutParams.MATCH_PARENT
            if (binding.sheetHeader.layoutParams.height != headerHeight)
                binding.sheetHeader.layoutParams = binding.sheetHeader.layoutParams.apply { this.height = headerHeight }
            val rtl = root.layoutDirection == View.LAYOUT_DIRECTION_RTL
            binding.campusMap.setInsets(if (rtl) panelWidth.toFloat() else 0f, top.toFloat(),
                if (rtl) 0f else panelWidth.toFloat(), navigationInset.toFloat())
            binding.emptyCard.translationX = (if (rtl) panelWidth else -panelWidth) / 2f
            binding.emptyCard.translationY = (top - navigationInset) / 2f
            return
        }
        val sheet = sheet ?: return
        val bottomSheet = binding.bottomSheet ?: return
        val sheetHeight = (h * 0.60f).toInt().coerceAtLeast(1)
        val peek = ((104 * density).toInt() + navigationInset).coerceAtMost(sheetHeight)
        sheet.maxHeight = sheetHeight
        sheet.expandedOffset = root.height - sheetHeight
        // Any nested-scroll half stop coincides with the single expanded position.
        sheet.halfExpandedRatio = sheetHeight.toFloat() / root.height
        sheet.peekHeight = peek
        if (bottomSheet.layoutParams.height != sheetHeight) {
            bottomSheet.layoutParams = bottomSheet.layoutParams.apply { this.height = sheetHeight }
        }
        val headerHeight = (peek - navigationInset).coerceAtLeast(1)
        if (binding.sheetHeader.layoutParams.height != headerHeight)
            binding.sheetHeader.layoutParams = binding.sheetHeader.layoutParams.apply { this.height = headerHeight }
        binding.campusMap.setInsets(top.toFloat(), peek.toFloat())
        binding.emptyCard.translationY = (top - peek) / 2f
    }

    private fun showEffect(effect: Effect) {
        val message = when (effect) {
            is Effect.SelectionPruned -> getString(R.string.selection_pruned, effect.codes.size, effect.codes.joinToString(", "))
            Effect.PastSlotRejected -> getString(R.string.booking_past)
            is Effect.BookingCompleted -> getString(R.string.booking_completed, effect.codes.size,
                effect.codes.joinToString(", "), labels.periodLabel(effect.slot.startPeriod, effect.slot.endPeriod))
            is Effect.ShowRoomInfo -> {
                val status = getString(when (effect.status) {
                    RoomStatus.FREE -> R.string.status_free
                    RoomStatus.BOOKED -> R.string.status_booked
                    RoomStatus.MINE -> R.string.status_mine
                    RoomStatus.UNAVAILABLE -> R.string.status_unavailable
                })
                val code = viewModel.repository.campus.roomById(effect.id)?.code ?: effect.id
                val slot = viewModel.state.value.slot
                val bookings = if (effect.status == RoomStatus.BOOKED || effect.status == RoomStatus.MINE)
                    viewModel.repository.bookingsFor(effect.id).filter {
                        slot.overlaps(it) && (effect.status != RoomStatus.MINE || it.owner == BookingOwner.ME)
                    } else emptyList()
                if (bookings.isEmpty()) getString(R.string.room_info, code, status)
                else getString(R.string.room_booking_info, code, status,
                    bookings.joinToString(", ") { labels.periodLabel(it.startPeriod, it.endPeriod) })
            }
        }
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).apply {
            binding.bottomSheet?.let { setAnchorView(it) }
        }.show()
    }

    override fun onMapTouch() = dismissSearch()
    override fun onRoomTap(id: String) = viewModel.toggleRoom(id)
    override fun onBuildingHeaderTap(id: String) {
        if (viewModel.state.value.focusedBuildingId == id) exitFocus()
        else { viewModel.focusBuilding(id); binding.campusMap.focusBuilding(id) }
    }
    override fun onEmptyTap() = Unit
    override fun onCameraSettled(snapshot: CameraSnapshot) = viewModel.saveCamera(snapshot)
    private fun exitFocus() { viewModel.exitFocus(); binding.campusMap.resetView() }
    override fun onSaveInstanceState(outState: Bundle) {
        // Commit any text still waiting for the debounce before saving a rotation/process snapshot.
        searchJob?.cancel()
        val query = binding.searchField.text.toString()
        if (query != viewModel.state.value.filter.query)
            viewModel.setFilter(viewModel.state.value.filter.copy(query = query))
        binding.campusMap.reportCamera()
        super.onSaveInstanceState(outState)
    }
}
