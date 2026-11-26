package com.example.gigamallguide

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.gigamallguide.data.MockMallRepository
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.BoothStatus
import com.example.gigamallguide.model.MallFloor
import com.example.gigamallguide.ui.map.BoothColors
import com.example.gigamallguide.ui.map.MallMapView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.card.MaterialCardView

class MainActivity : AppCompatActivity() {

    private lateinit var rootLayout: View
    private lateinit var mallMapView: MallMapView
    private lateinit var tvCurrentFloor: TextView
    private lateinit var floorSwitcherCard: View
    private lateinit var spinnerFloor: Spinner
    private lateinit var btnFloorDown: ImageButton
    private lateinit var btnFloorUp: ImageButton

    private lateinit var boothBottomSheet: View
    private lateinit var sheetHeader: View
    private lateinit var cardBoothCode: MaterialCardView
    private lateinit var tvBoothCode: TextView
    private lateinit var tvBoothName: TextView
    private lateinit var tvBoothSummaryMeta: TextView
    private lateinit var tvBoothStatus: TextView
    private lateinit var tvExpandHint: TextView
    private lateinit var tvBoothLocation: TextView
    private lateinit var tvBoothHours: TextView
    private lateinit var tvBoothDescription: TextView
    private lateinit var tvKeywordsLabel: TextView
    private lateinit var tvBoothKeywords: TextView
    private lateinit var btnCloseSheet: ImageButton
    private lateinit var bottomSheetBehavior: BottomSheetBehavior<View>

    private val floors = MallFloor.entries
    private var currentFloorIndex = MallFloor.L1.ordinal

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        rootLayout = findViewById(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        bindViews()
        setupFloorSwitcher()
        setupBottomSheet()
        setupMapCallbacks()
        selectFloor(currentFloorIndex, animate = false)
    }

    private fun bindViews() {
        mallMapView = findViewById(R.id.mallMapView)
        tvCurrentFloor = findViewById(R.id.tvCurrentFloor)
        floorSwitcherCard = findViewById(R.id.floorSwitcherCard)
        spinnerFloor = findViewById(R.id.spinnerFloor)
        btnFloorDown = findViewById(R.id.btnFloorDown)
        btnFloorUp = findViewById(R.id.btnFloorUp)

        boothBottomSheet = findViewById(R.id.boothBottomSheet)
        sheetHeader = findViewById(R.id.sheetHeader)
        cardBoothCode = findViewById(R.id.cardBoothCode)
        tvBoothCode = findViewById(R.id.tvBoothCode)
        tvBoothName = findViewById(R.id.tvBoothName)
        tvBoothSummaryMeta = findViewById(R.id.tvBoothSummaryMeta)
        tvBoothStatus = findViewById(R.id.tvBoothStatus)
        tvExpandHint = findViewById(R.id.tvExpandHint)
        tvBoothLocation = findViewById(R.id.tvBoothLocation)
        tvBoothHours = findViewById(R.id.tvBoothHours)
        tvBoothDescription = findViewById(R.id.tvBoothDescription)
        tvKeywordsLabel = findViewById(R.id.tvKeywordsLabel)
        tvBoothKeywords = findViewById(R.id.tvBoothKeywords)
        btnCloseSheet = findViewById(R.id.btnCloseSheet)
    }

    private fun setupFloorSwitcher() {
        val floorLabels = floors.map { it.code }
        val adapter = ArrayAdapter(this, R.layout.item_floor_spinner, floorLabels)
        adapter.setDropDownViewResource(R.layout.item_floor_spinner)
        spinnerFloor.adapter = adapter
        spinnerFloor.setSelection(currentFloorIndex, false)

        spinnerFloor.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position != currentFloorIndex) {
                    selectFloor(position, animate = true)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        btnFloorDown.setOnClickListener {
            selectFloor(currentFloorIndex - 1, animate = true)
        }

        btnFloorUp.setOnClickListener {
            selectFloor(currentFloorIndex + 1, animate = true)
        }
    }

    private fun setupBottomSheet() {
        bottomSheetBehavior = BottomSheetBehavior.from(boothBottomSheet)
        bottomSheetBehavior.isHideable = true
        bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
        // Cap expanded height so part of the map always remains visible (portrait and landscape).
        bottomSheetBehavior.maxHeight = (resources.displayMetrics.heightPixels * 0.62f).toInt()

        sheetHeader.setOnClickListener {
            bottomSheetBehavior.state = if (bottomSheetBehavior.state == BottomSheetBehavior.STATE_EXPANDED) {
                BottomSheetBehavior.STATE_COLLAPSED
            } else {
                BottomSheetBehavior.STATE_EXPANDED
            }
        }

        btnCloseSheet.setOnClickListener {
            clearSelection()
        }

        bottomSheetBehavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
            override fun onStateChanged(bottomSheet: View, newState: Int) {
                if (newState == BottomSheetBehavior.STATE_HIDDEN) {
                    mallMapView.setSelectedBoothId(null)
                }
                tvExpandHint.visibility = if (newState == BottomSheetBehavior.STATE_EXPANDED) {
                    View.GONE
                } else {
                    View.VISIBLE
                }
                updateFloorSwitcherPosition()
            }

            override fun onSlide(bottomSheet: View, slideOffset: Float) {
                updateFloorSwitcherPosition()
            }
        })

        rootLayout.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateFloorSwitcherPosition()
        }
    }

    private fun setupMapCallbacks() {
        mallMapView.onBoothSelected = { booth ->
            if (booth == null) {
                bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
            } else {
                bindBoothInfo(booth)
                if (bottomSheetBehavior.state == BottomSheetBehavior.STATE_HIDDEN) {
                    bottomSheetBehavior.state = BottomSheetBehavior.STATE_COLLAPSED
                }
            }
        }
    }

    private fun bindBoothInfo(booth: Booth) {
        val palette = BoothColors.paletteOf(booth.category)
        cardBoothCode.setCardBackgroundColor(palette.fill)
        cardBoothCode.strokeColor = palette.stroke
        tvBoothCode.text = booth.code
        tvBoothName.text = booth.name
        tvBoothSummaryMeta.text = "${booth.category.displayName} • ${booth.floor.code}, ${booth.zone.title}"

        tvBoothStatus.text = booth.status.displayName
        tvBoothStatus.setTextColor(statusColorOf(booth.status))

        tvBoothLocation.text = "${booth.floor.title}, ${booth.zone.title}"
        tvBoothHours.text = booth.openingHours
        tvBoothDescription.text = booth.description

        val hasKeywords = booth.keywords.isNotEmpty()
        tvKeywordsLabel.visibility = if (hasKeywords) View.VISIBLE else View.GONE
        tvBoothKeywords.visibility = if (hasKeywords) View.VISIBLE else View.GONE
        if (hasKeywords) {
            tvBoothKeywords.text = booth.keywords.joinToString(", ")
        }
    }

    private fun statusColorOf(status: BoothStatus): Int = when (status) {
        BoothStatus.OPEN -> Color.parseColor("#16A34A")
        BoothStatus.COMING_SOON -> Color.parseColor("#D97706")
        BoothStatus.MAINTENANCE -> Color.parseColor("#DC2626")
    }

    private fun clearSelection() {
        mallMapView.setSelectedBoothId(null)
        bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
    }

    // Keep the floor switcher cleanly above the collapsed sheet and fade it when expanded.
    private fun updateFloorSwitcherPosition() {
        val visibleSheetHeight = (rootLayout.height - rootLayout.paddingBottom - boothBottomSheet.top)
            .coerceAtLeast(0)
        val maxLift = (bottomSheetBehavior.peekHeight - rootLayout.paddingBottom).coerceAtLeast(1)
        floorSwitcherCard.translationY = -visibleSheetHeight.coerceAtMost(maxLift).toFloat()

        val expandRatio = if (visibleSheetHeight > maxLift) {
            ((visibleSheetHeight - maxLift) / (maxLift * 0.6f)).coerceIn(0f, 1f)
        } else {
            0f
        }
        floorSwitcherCard.alpha = 1f - expandRatio
        floorSwitcherCard.visibility = if (expandRatio >= 0.99f) View.INVISIBLE else View.VISIBLE
    }

    private fun selectFloor(newIndex: Int, animate: Boolean) {
        val targetIndex = newIndex.coerceIn(0, floors.lastIndex)
        if (animate && targetIndex == currentFloorIndex) return

        currentFloorIndex = targetIndex
        if (spinnerFloor.selectedItemPosition != currentFloorIndex) {
            spinnerFloor.setSelection(currentFloorIndex)
        }

        clearSelection()
        updateArrowButtons()
        val floor = floors[currentFloorIndex]

        if (animate) {
            animateFloorTransition(floor)
        } else {
            tvCurrentFloor.text = floor.code
            mallMapView.setBooths(MockMallRepository.getPlaceholderBooths(floor))
        }
    }

    private fun updateArrowButtons() {
        val canGoDown = currentFloorIndex > 0
        val canGoUp = currentFloorIndex < floors.lastIndex

        btnFloorDown.isEnabled = canGoDown
        btnFloorDown.alpha = if (canGoDown) 1f else 0.35f

        btnFloorUp.isEnabled = canGoUp
        btnFloorUp.alpha = if (canGoUp) 1f else 0.35f
    }

    // Fade out the current floor, swap booths/label, then fade back in.
    private fun animateFloorTransition(floor: MallFloor) {
        mallMapView.animate().cancel()
        tvCurrentFloor.animate().cancel()

        tvCurrentFloor.animate()
            .alpha(0f)
            .setDuration(FADE_OUT_MS)
            .withEndAction {
                tvCurrentFloor.text = floor.code
                tvCurrentFloor.animate().alpha(1f).setDuration(FADE_IN_MS).start()
            }
            .start()

        mallMapView.animate()
            .alpha(0f)
            .setDuration(FADE_OUT_MS)
            .withEndAction {
                mallMapView.setBooths(MockMallRepository.getPlaceholderBooths(floor))
                mallMapView.animate().alpha(1f).setDuration(FADE_IN_MS).start()
            }
            .start()
    }

    companion object {
        private const val FADE_OUT_MS = 120L
        private const val FADE_IN_MS = 160L
    }
}
