package com.example.hcmusroommap.ui

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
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
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.geometry.CameraSnapshot
import com.example.hcmusroommap.geometry.CampusGeometry
import com.example.hcmusroommap.state.Effect
import com.example.hcmusroommap.state.MapState
import com.example.hcmusroommap.state.MapViewModel
import com.example.hcmusroommap.ui.controls.ResetButtonController
import com.example.hcmusroommap.ui.legend.LegendController
import com.example.hcmusroommap.ui.map.CampusMapView
import com.example.hcmusroommap.ui.sheet.SheetController
import com.example.hcmusroommap.ui.topbar.TopBarController
import com.google.android.material.snackbar.Snackbar
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), CampusMapView.Listener {
    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: MapViewModel
    private val clock = Clock.systemDefaultZone()
    private lateinit var labels: MapLabels
    private lateinit var topBar: TopBarController
    private lateinit var sheetController: SheetController
    private lateinit var legend: LegendController
    private var imeVisible = false
    private val searchBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = topBar.dismissSearch()
    }
    private val focusBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (viewModel.state.value.sheetExpanded || sheetController.isExpanded)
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
        legend = LegendController(this, binding) {
            if (::sheetController.isInitialized) sheetController.sizeOverlays()
        }
        topBar = TopBarController(this, binding, viewModel, labels, clock) { searchBack.isEnabled = it }
        val resetButton = ResetButtonController(binding.resetView, viewModel.resetButtonPosition,
            viewModel::saveResetButtonPosition)
        sheetController = SheetController(this, binding, viewModel, labels, legend::sizeOverlays,
            resetButton, legend::renderPanel, today = { LocalDate.now(clock) })
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            // BottomSheetBehavior positions against the full parent bottom, ignoring parent padding.
            // Include navigation clearance inside the sheet and its peek instead.
            view.setPadding(bars.left, bars.top, bars.right, 0)
            sheetController.applyNavigationInset(bars.bottom)
            val nextImeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (imeVisible && !nextImeVisible) topBar.dismissSearch()
            imeVisible = nextImeVisible
            insets
        }
        onBackPressedDispatcher.addCallback(this, focusBack)
        onBackPressedDispatcher.addCallback(this, searchBack)
        binding.backChip.setOnClickListener { exitFocus() }
        binding.resetView.setOnClickListener {
            exitFocus()
            Snackbar.make(binding.root, R.string.reset_view_feedback, Snackbar.LENGTH_SHORT)
                .apply { if (resetButton.resolvedFraction >= 0.5f) setAnchorView(binding.resetView) }.show()
        }
        binding.root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> sheetController.sizeOverlays() }
        binding.topStrip.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> sheetController.sizeOverlays() }
        binding.resetView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> sheetController.sizeOverlays() }
        ViewCompat.requestApplyInsets(binding.root)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect { render(it) } }
                launch { viewModel.effects.collect { showEffect(it) } }
            }
        }
    }

    private fun render(state: MapState) {
        binding.campusMap.setState(state)
        focusBack.isEnabled = state.focusedBuildingId != null || state.sheetExpanded
        binding.backChip.isVisible = state.focusedBuildingId != null
        state.focusedBuildingId?.let {
            binding.backChip.text = getString(R.string.focus_back, viewModel.repository.campus.building(it)!!.name)
        }
        topBar.render(state)
        sheetController.render(state)
    }

    private fun showEffect(effect: Effect) {
        val message = when (effect) {
            is Effect.SelectionPruned -> getString(R.string.selection_pruned, effect.codes.size, effect.codes.joinToString(", "))
            Effect.PastSlotRejected -> getString(R.string.booking_past)
            is Effect.BookingBlocked -> getString(R.string.booking_blocked, effect.codes.joinToString(", "))
            is Effect.BookingCompleted -> getString(R.string.booking_completed, effect.bookings.size,
                effect.bookings.joinToString(", ") { (code, slot) ->
                    "$code (${labels.slot(slot, LocalDate.now(clock))})"
                })
            is Effect.ShowRoomInfo -> {
                val status = getString(when (effect.status) {
                    RoomStatus.FREE -> R.string.status_free
                    RoomStatus.BOOKED -> R.string.status_booked
                    RoomStatus.MINE -> R.string.status_mine
                    RoomStatus.UNAVAILABLE -> R.string.status_unavailable
                })
                val code = viewModel.repository.campus.roomById(effect.id)?.code ?: effect.id
                val slot = viewModel.state.value.slotOf(effect.id)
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
            if (effect is Effect.BookingCompleted) setTextMaxLines(6)
            binding.bottomSheet?.let { setAnchorView(it) }
        }.show()
    }

    override fun onMapTouch() = topBar.dismissSearch()
    override fun onRoomTap(id: String) = viewModel.toggleRoom(id)
    override fun onBuildingHeaderTap(id: String) {
        if (viewModel.state.value.focusedBuildingId == id) exitFocus()
        else { viewModel.focusBuilding(id); binding.campusMap.focusBuilding(id) }
    }
    override fun onEmptyTap() = Unit
    override fun onCameraSettled(snapshot: CameraSnapshot) = viewModel.saveCamera(snapshot)
    private fun exitFocus() {
        viewModel.exitFocus()
        // Let the focus summary update its measured peek/insets before choosing the default view.
        binding.root.doOnPreDraw { binding.campusMap.resetView() }
    }
    fun applySlot(slot: TimeSlot) = topBar.applySlot(slot)
    fun applyRoomSlot(roomId: String, slot: TimeSlot) = viewModel.setRoomSlot(roomId, slot)

    override fun onDestroy() {
        topBar.dispose()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        // Commit any text still waiting for the debounce before saving a rotation/process snapshot.
        topBar.flushSearch()
        binding.campusMap.reportCamera()
        super.onSaveInstanceState(outState)
    }
}
