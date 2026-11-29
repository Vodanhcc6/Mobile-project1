package com.example.hcmusroommap.ui

import android.app.Dialog
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import com.example.hcmusroommap.R
import com.example.hcmusroommap.domain.model.TimeSlot
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.RangeSlider
import java.time.LocalDate

class PeriodPickerDialog : DialogFragment() {
    private var start = 1
    private var end = 1
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        start = savedInstanceState?.getInt("start") ?: requireArguments().getInt("start")
        end = savedInstanceState?.getInt("end") ?: requireArguments().getInt("end")
        val context = requireContext()
        val labels = MapLabels(context)
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (24 * resources.displayMetrics.density).toInt()
            setPadding(padding, padding, padding, padding)
        }
        val label = TextView(context).apply { text = labels.periods(start, end) }
        val slider = RangeSlider(context).apply {
            valueFrom = 1f; valueTo = 12f; stepSize = 1f
            values = listOf(start.toFloat(), end.toFloat())
            addOnChangeListener { view, _, _ ->
                start = view.values.first().toInt(); end = view.values.last().toInt()
                label.text = labels.periods(start, end)
            }
        }
        content.addView(label); content.addView(slider)
        return MaterialAlertDialogBuilder(context).setTitle(R.string.choose_periods).setView(content)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.apply) { _, _ ->
                val activity = requireActivity() as MainActivity
                val slot = TimeSlot(LocalDate.parse(requireArguments().getString("date")), start, end)
                val roomId = requireArguments().getString("roomId")
                if (roomId == null) activity.applySlot(slot) else activity.applyRoomSlot(roomId, slot)
            }.create()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("start", start); outState.putInt("end", end)
        super.onSaveInstanceState(outState)
    }
    companion object {
        fun create(slot: TimeSlot, roomId: String? = null) = PeriodPickerDialog().apply {
            arguments = Bundle().apply {
                putString("date", slot.date.toString()); putInt("start", slot.startPeriod); putInt("end", slot.endPeriod)
                putString("roomId", roomId)
            }
        }
    }
}
