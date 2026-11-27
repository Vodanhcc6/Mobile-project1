package com.example.hcmusroommap.ui.topbar

import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.hcmusroommap.R
import com.example.hcmusroommap.databinding.ActivityMainBinding
import com.example.hcmusroommap.domain.FilterCriteria
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.state.MapState
import com.example.hcmusroommap.state.MapViewModel
import com.example.hcmusroommap.ui.FilterSheet
import com.example.hcmusroommap.ui.MapLabels
import com.example.hcmusroommap.ui.PeriodPickerDialog
import com.example.hcmusroommap.ui.activeFilterCount
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.CompositeDateValidator
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class TopBarController(
    private val activity: AppCompatActivity,
    private val binding: ActivityMainBinding,
    private val viewModel: MapViewModel,
    private val labels: MapLabels,
    private val clock: Clock,
    private val onSearchFocusChanged: (Boolean) -> Unit,
) {
    private var searchJob: Job? = null
    private var filterSheet: FilterSheet? = null
    private var syncingSearch = false
    private var previousState: MapState? = null

    init {
        setupControls()
        @Suppress("UNCHECKED_CAST")
        (activity.supportFragmentManager.findFragmentByTag("datePicker") as? MaterialDatePicker<Long>)?.let(::bindDatePicker)
    }

    private fun setupControls() {
        binding.slotText.setOnClickListener { openDatePicker() }
        binding.currentSlot.setOnClickListener { viewModel.resetSlot() }
        binding.searchField.doAfterTextChanged {
            if (!syncingSearch) {
                searchJob?.cancel()
                val query = it.toString()
                searchJob = activity.lifecycleScope.launch {
                    delay(200)
                    viewModel.setFilter(viewModel.state.value.filter.copy(query = query))
                }
            }
        }
        binding.searchField.setOnFocusChangeListener { _, focused -> onSearchFocusChanged(focused) }
        binding.searchField.setOnEditorActionListener { _, _, _ ->
            dismissSearch()
            true
        }
        binding.filterButton.setOnClickListener {
            dismissSearch()
            if (filterSheet?.isShowing != true) {
                filterSheet = FilterSheet(activity, viewModel, labels) { clearFilters(keepSearch = true) }
                filterSheet?.show()
            }
        }
        binding.emptyClear.setOnClickListener { clearFilters() }
    }

    private fun clearFilters(keepSearch: Boolean = false) {
        dismissSearch()
        searchJob?.cancel()
        val query = if (keepSearch) binding.searchField.text.toString() else ""
        if (!keepSearch) {
            syncingSearch = true
            binding.searchField.setText("")
            syncingSearch = false
        }
        viewModel.setFilter(FilterCriteria(query = query))
    }

    fun dismissSearch() {
        if (binding.searchField.hasFocus()) {
            binding.searchField.clearFocus()
            binding.root.requestFocus()
        }
        WindowCompat.getInsetsController(activity.window, binding.root).hide(WindowInsetsCompat.Type.ime())
    }

    fun render(state: MapState) {
        binding.slotText.text = labels.slot(state.slot, LocalDate.now(clock))
        val filter = state.filter
        if (previousState?.filter?.query != filter.query && binding.searchField.text.toString() != filter.query) {
            searchJob?.cancel()
            syncingSearch = true
            binding.searchField.setText(filter.query)
            binding.searchField.setSelection(filter.query.length)
            syncingSearch = false
        }
        val count = activeFilterCount(filter)
        binding.filterButton.text = if (count == 0) "" else activity.getString(R.string.filter_count, count)
        binding.filterButton.iconPadding = if (count == 0) 0 else (4 * activity.resources.displayMetrics.density).toInt()
        binding.filterButton.contentDescription = if (count == 0) activity.getString(R.string.filter_title)
            else activity.getString(R.string.filter_active_description, count)
        binding.emptyCard.isVisible = state.matchingIds?.isEmpty() == true
        val previous = previousState
        if (previous != null && (previous.filter != filter || previous.matchingIds != state.matchingIds)) {
            if (state.matchingIds?.size == 1) binding.campusMap.animateToRoom(state.matchingIds.single())
            else if (filter.buildingIds.size == 1 && filter.buildingIds != previous.filter.buildingIds)
                binding.campusMap.focusBuilding(filter.buildingIds.single())
        }
        previousState = state
    }

    private fun openDatePicker() {
        if (activity.supportFragmentManager.findFragmentByTag("datePicker") != null) return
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
        picker.show(activity.supportFragmentManager, "datePicker")
    }

    private fun bindDatePicker(picker: MaterialDatePicker<Long>) {
        picker.clearOnPositiveButtonClickListeners()
        picker.addOnPositiveButtonClickListener { millis ->
            val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            PeriodPickerDialog.create(viewModel.state.value.slot.copy(date = date)).show(activity.supportFragmentManager, "periodPicker")
        }
    }

    fun applySlot(slot: TimeSlot) {
        val today = LocalDate.now(clock)
        // A dialog may remain open across midnight; recheck its date before applying.
        if (slot.date in today..today.plusDays(13)) viewModel.setSlot(slot)
    }

    fun flushSearch() {
        searchJob?.cancel()
        val query = binding.searchField.text.toString()
        if (query != viewModel.state.value.filter.query)
            viewModel.setFilter(viewModel.state.value.filter.copy(query = query))
    }

    fun dispose() {
        searchJob?.cancel()
        filterSheet?.dismiss()
        filterSheet = null
    }
}
