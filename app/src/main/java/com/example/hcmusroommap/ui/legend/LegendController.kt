package com.example.hcmusroommap.ui.legend

import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.example.hcmusroommap.R
import com.example.hcmusroommap.databinding.ActivityMainBinding
import com.example.hcmusroommap.ui.map.MapPaints

class LegendController(
    private val activity: AppCompatActivity,
    private val binding: ActivityMainBinding,
    private val onVisibilityChanged: () -> Unit = {},
) {
    private var panelExpanded: Boolean? = null

    init {
        binding.legendToggle.setOnClickListener {
            setLegendVisible(!binding.legendCard.isVisible)
        }
        if (binding.sidePanel != null) {
            binding.legendToggle.isVisible = true
            setLegendVisible(false)
        }
        buildLegend()
    }

    fun renderPanel(expanded: Boolean) {
        if (binding.sidePanel == null || panelExpanded == expanded) return
        panelExpanded = expanded
        binding.legendToggle.isVisible = true
        setLegendVisible(false)
    }

    private fun setLegendVisible(visible: Boolean) {
        val changed = binding.legendCard.isVisible != visible
        if (changed) binding.legendCard.isVisible = visible
        binding.legendToggle.isSelected = visible
        if (changed) onVisibilityChanged()
    }

    private fun buildLegend() {
        val paints = MapPaints(activity)
        val density = activity.resources.displayMetrics.density
        activity.resources.getStringArray(R.array.legend_labels).forEachIndexed { index, label ->
            val row = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
            row.addView(LegendSwatchView(activity, index, paints), LinearLayout.LayoutParams((40 * density).toInt(), (38 * density).toInt()))
            row.addView(TextView(activity).apply { text = label; textSize = 12f; setTextColor(activity.getColor(R.color.map_text)) },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            binding.legendRows.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    fun sizeOverlays(w: Int, h: Int, top: Int, panelWidth: Int, margin: Int) {
        if (binding.sidePanel != null) return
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
    }
}
