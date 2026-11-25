package com.example.hcmusroommap.ui

import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.hcmusroommap.R
import com.example.hcmusroommap.data.BookingGenerator
import com.example.hcmusroommap.data.CampusRepository
import com.example.hcmusroommap.databinding.ActivityMainBinding
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.Periods
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.geometry.CameraSnapshot
import com.example.hcmusroommap.geometry.CampusGeometry
import com.example.hcmusroommap.state.Effect
import com.example.hcmusroommap.state.MapState
import com.example.hcmusroommap.state.MapViewModel
import com.example.hcmusroommap.ui.legend.LegendSwatchView
import com.example.hcmusroommap.ui.map.CampusMapView
import com.example.hcmusroommap.ui.map.MapPaints
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity(), CampusMapView.Listener {
    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: MapViewModel
    private val clock = Clock.systemDefaultZone()
    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM")
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
    private val focusBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = exitFocus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val repository = CampusRepository(assets.open("campus.json").bufferedReader().use { it.readText() },
            BookingGenerator(), LocalDate.now(clock))
        viewModel = ViewModelProvider(this, MapViewModel.Factory(repository, clock))[MapViewModel::class.java]
        binding.campusMap.listener = this
        binding.campusMap.setCampus(CampusGeometry(viewModel.repository.campus), viewModel.cameraSnapshot)
        binding.campusMap.setState(viewModel.state.value)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        onBackPressedDispatcher.addCallback(this, focusBack)
        binding.backChip.setOnClickListener { exitFocus() }
        binding.legendToggle.setOnClickListener {
            binding.legendCard.isVisible = !binding.legendCard.isVisible
            binding.legendToggle.isSelected = binding.legendCard.isVisible
        }
        buildLegend()
        binding.root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> sizeOverlays() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect { render(it) } }
                launch { viewModel.effects.collect { showEffect(it) } }
            }
        }
    }

    private fun render(state: MapState) {
        binding.campusMap.setState(state)
        val date = state.slot.date.format(dateFormat)
        val day = if (state.slot.date == LocalDate.now(clock)) getString(R.string.today_date, date) else date
        binding.slotText.text = getString(R.string.slot_label, day, periodLabel(state.slot.startPeriod, state.slot.endPeriod),
            Periods.table[state.slot.startPeriod - 1].start.format(timeFormat),
            Periods.table[state.slot.endPeriod - 1].end.format(timeFormat))
        focusBack.isEnabled = state.focusedBuildingId != null
        binding.backChip.isVisible = focusBack.isEnabled
        state.focusedBuildingId?.let {
            binding.backChip.text = getString(R.string.focus_back, viewModel.repository.campus.building(it)!!.name)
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
        val root = binding.root
        val w = root.width - root.paddingLeft - root.paddingRight
        val h = root.height - root.paddingTop - root.paddingBottom
        val margin = (12 * resources.displayMetrics.density).toInt()
        val top = binding.topStrip.bottom - root.paddingTop + margin
        val params = binding.legendCard.layoutParams as androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams
        // Stay to the right of the center in both orientations, with independently scrollable content.
        val width = (w * if (w > h) 0.30f else 0.45f).toInt()
        val height = (h * 0.48f).toInt().coerceAtMost((h - top - margin).coerceAtLeast(1))
        if (params.width != width || params.height != height || params.topMargin != top) {
            params.width = width; params.height = height; params.topMargin = top
            binding.legendCard.layoutParams = params
        }
        val chip = binding.backChip.layoutParams as androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams
        if (chip.topMargin != top) { chip.topMargin = top; binding.backChip.layoutParams = chip }
    }

    private fun showEffect(effect: Effect) {
        val message = when (effect) {
            is Effect.SelectionPruned -> getString(R.string.selection_pruned, effect.codes.joinToString(", "))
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
                    bookings.joinToString(", ") { periodLabel(it.startPeriod, it.endPeriod) })
            }
        }
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    private fun periodLabel(start: Int, end: Int): String = if (start == end) start.toString()
        else getString(R.string.period_range, start, end)
    override fun onRoomTap(id: String) = viewModel.toggleRoom(id)
    override fun onBuildingHeaderTap(id: String) {
        if (viewModel.state.value.focusedBuildingId == id) exitFocus()
        else { viewModel.focusBuilding(id); binding.campusMap.focusBuilding(id) }
    }
    override fun onEmptyTap() = Unit
    override fun onCameraSettled(snapshot: CameraSnapshot) = viewModel.saveCamera(snapshot)
    private fun exitFocus() { viewModel.exitFocus(); binding.campusMap.resetView() }
    override fun onSaveInstanceState(outState: Bundle) {
        binding.campusMap.reportCamera()
        super.onSaveInstanceState(outState)
    }
}
