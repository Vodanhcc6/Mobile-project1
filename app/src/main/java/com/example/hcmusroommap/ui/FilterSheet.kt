package com.example.hcmusroommap.ui

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.example.hcmusroommap.R
import com.example.hcmusroommap.domain.FilterCriteria
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.state.MapViewModel
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/** Applies each criterion to the latest state, preserving the query and selected rooms. */
class FilterSheet(
    context: Context,
    private val viewModel: MapViewModel,
    labels: MapLabels,
    clearFilters: () -> Unit,
) : BottomSheetDialog(context) {
    private val groups = mutableListOf<ChipGroup>()
    private var clearing = false
    private val content = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val padding = (16 * resources.displayMetrics.density).toInt()
        setPadding(padding, padding, padding, padding)
    }

    init {
        val buildings = viewModel.repository.campus.buildings
        addGroup(R.string.filter_building, buildings.map { it.id }, buildings.map { it.name },
            { it.buildingIds }, { filter, selected -> filter.copy(buildingIds = selected) })
        addGroup(R.string.filter_type, RoomType.entries, RoomType.entries.map(labels::type),
            { it.types }, { filter, selected -> filter.copy(types = selected) })
        addGroup(R.string.filter_status, RoomStatus.entries, RoomStatus.entries.map(labels::status),
            { it.statuses }, { filter, selected -> filter.copy(statuses = selected) })
        content.addView(MaterialButton(context).apply {
            setText(R.string.clear_filters)
            setOnClickListener {
                clearing = true
                try {
                    clearFilters()
                    groups.forEach { it.clearCheck() }
                } finally {
                    clearing = false
                }
            }
        })
        setContentView(ScrollView(context).apply { addView(content) })
    }

    private fun <T> addGroup(
        title: Int,
        values: List<T>,
        names: List<String>,
        selected: (FilterCriteria) -> Set<T>,
        update: (FilterCriteria, Set<T>) -> FilterCriteria,
    ) {
        val heading = TextView(context).apply {
            id = View.generateViewId()
            setText(title)
            textSize = 16f
            setPadding(0, (8 * resources.displayMetrics.density).toInt(), 0, 0)
            ViewCompat.setAccessibilityHeading(this, true)
        }
        content.addView(heading)
        val group = ChipGroup(context).apply {
            isSingleSelection = false
            isSelectionRequired = false
        }
        groups.add(group)
        values.forEachIndexed { index, value ->
            group.addView(Chip(context).apply {
                id = View.generateViewId()
                text = names[index]
                isCheckable = true
                setEnsureMinTouchTargetSize(true)
                isChecked = value in selected(viewModel.state.value.filter)
                setOnCheckedChangeListener { _, checked ->
                    if (!clearing) {
                        val filter = viewModel.state.value.filter
                        val current = selected(filter)
                        viewModel.setFilter(update(filter, if (checked) current + value else current - value))
                    }
                }
            })
        }
        content.addView(group)
    }
}
