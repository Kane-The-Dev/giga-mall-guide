package com.example.gigamallguide

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.gigamallguide.data.MockMallRepository
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.BoothCategory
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

    private lateinit var legendHeader: View
    private lateinit var legendContent: View
    private lateinit var legendScrollView: View
    private lateinit var legendItemsContainer: LinearLayout
    private lateinit var ivLegendChevron: ImageView
    private var isLegendExpanded = false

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
        setupLegend()
        setupFloorSwitcher()
        setupBottomSheet()
        setupMap()
    }

    private fun bindViews() {
        mallMapView = findViewById(R.id.mallMapView)
        tvCurrentFloor = findViewById(R.id.tvCurrentFloor)
        floorSwitcherCard = findViewById(R.id.floorSwitcherCard)
        spinnerFloor = findViewById(R.id.spinnerFloor)
        btnFloorDown = findViewById(R.id.btnFloorDown)
        btnFloorUp = findViewById(R.id.btnFloorUp)

        legendHeader = findViewById(R.id.legendHeader)
        legendContent = findViewById(R.id.legendContent)
        legendScrollView = findViewById(R.id.legendScrollView)
        legendItemsContainer = findViewById(R.id.legendItemsContainer)
        ivLegendChevron = findViewById(R.id.ivLegendChevron)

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

    // Populate floating legend dynamically from BoothColors so map and legend stay in sync.
    private fun setupLegend() {
        val inflater = LayoutInflater.from(this)
        val density = resources.displayMetrics.density

        fun addSwatchRow(label: String, fill: Int, stroke: Int, iconRes: Int? = null, isCircle: Boolean = false) {
            val row = inflater.inflate(R.layout.item_legend_entry, legendItemsContainer, false)
            val card = row.findViewById<MaterialCardView>(R.id.legendSwatchCard)
            val icon = row.findViewById<ImageView>(R.id.legendSwatchIcon)
            val text = row.findViewById<TextView>(R.id.legendItemLabel)

            card.setCardBackgroundColor(fill)
            card.strokeColor = stroke
            card.radius = if (isCircle) 7.5f * density else 4f * density
            if (iconRes != null) {
                icon.setImageResource(iconRes)
                icon.visibility = View.VISIBLE
            }
            text.text = label
            legendItemsContainer.addView(row)
        }

        for (category in BoothCategory.entries) {
            val palette = BoothColors.paletteOf(category)
            addSwatchRow(category.displayName, palette.fill, palette.stroke)
        }
        val cs = BoothColors.comingSoon
        addSwatchRow(getString(R.string.label_legend_coming_soon), cs.fill, cs.stroke)

        val divider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                (152f * density).toInt(),
                (1f * density).toInt().coerceAtLeast(1)
            ).apply {
                topMargin = (5f * density).toInt()
                bottomMargin = (5f * density).toInt()
            }
            setBackgroundColor(Color.parseColor("#E2E8F0"))
        }
        legendItemsContainer.addView(divider)

        addSwatchRow(
            getString(R.string.label_legend_elevator),
            BoothColors.elevatorBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_elevator,
            isCircle = true
        )
        addSwatchRow(
            getString(R.string.label_legend_escalator),
            BoothColors.escalatorBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_escalator,
            isCircle = true
        )
        addSwatchRow(
            getString(R.string.label_legend_toilet),
            BoothColors.toiletBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_toilet,
            isCircle = true
        )
        addSwatchRow(
            getString(R.string.label_legend_exit),
            BoothColors.exitBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_exit,
            isCircle = true
        )

        legendHeader.setOnClickListener {
            isLegendExpanded = !isLegendExpanded
            legendContent.visibility = if (isLegendExpanded) View.VISIBLE else View.GONE
            ivLegendChevron.animate().rotation(if (isLegendExpanded) 180f else 0f).setDuration(180L).start()
            if (isLegendExpanded) {
                legendScrollView.post {
                    val maxH = (resources.displayMetrics.heightPixels * 0.36f).toInt()
                    val desiredH = legendItemsContainer.height
                    val lp = legendScrollView.layoutParams
                    lp.height = if (desiredH > maxH) maxH else LinearLayout.LayoutParams.WRAP_CONTENT
                    legendScrollView.layoutParams = lp
                }
            }
        }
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
                    selectFloorFromControls(position)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        btnFloorDown.setOnClickListener {
            selectFloorFromControls(currentFloorIndex - 1)
        }

        btnFloorUp.setOnClickListener {
            selectFloorFromControls(currentFloorIndex + 1)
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

    private fun setupMap() {
        val defaultFloor = floors[currentFloorIndex]
        mallMapView.setFloors(MockMallRepository.getAllFloorMaps(this), initialFloor = defaultFloor)
        syncFloorUi(defaultFloor)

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

        mallMapView.onActiveFloorChanged = { floor ->
            syncFloorUi(floor)
        }
    }

    private fun bindBoothInfo(booth: Booth) {
        val palette = BoothColors.paletteOf(booth)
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

    // Trigger smooth vertical camera scroll when the user switches floor via buttons or Spinner.
    private fun selectFloorFromControls(newIndex: Int) {
        val targetIndex = newIndex.coerceIn(0, floors.lastIndex)
        if (targetIndex == currentFloorIndex) return

        val targetFloor = floors[targetIndex]
        syncFloorUi(targetFloor)
        mallMapView.scrollToFloor(targetFloor, animated = true)
    }

    private fun syncFloorUi(floor: MallFloor) {
        currentFloorIndex = floor.ordinal
        tvCurrentFloor.text = floor.code
        if (spinnerFloor.selectedItemPosition != currentFloorIndex) {
            spinnerFloor.setSelection(currentFloorIndex, false)
        }
        updateArrowButtons()
    }

    private fun updateArrowButtons() {
        val canGoDown = currentFloorIndex > 0
        val canGoUp = currentFloorIndex < floors.lastIndex

        btnFloorDown.isEnabled = canGoDown
        btnFloorDown.alpha = if (canGoDown) 1f else 0.35f

        btnFloorUp.isEnabled = canGoUp
        btnFloorUp.alpha = if (canGoUp) 1f else 0.35f
    }
}
