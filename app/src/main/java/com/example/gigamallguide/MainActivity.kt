package com.example.gigamallguide

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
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
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.shape.RelativeCornerSize
import com.google.android.material.shape.ShapeAppearanceModel

class MainActivity : AppCompatActivity() {

    private lateinit var rootLayout: View
    private lateinit var mallMapView: MallMapView
    private lateinit var topOverlayContainer: View
    private lateinit var canopyHeaderRow: View
    private lateinit var searchBarCard: View
    private lateinit var tvCurrentFloor: TextView
    private lateinit var tvCurrentFloorSubtitle: TextView

    private lateinit var legendCard: View
    private lateinit var legendHeader: View
    private lateinit var legendContent: View
    private lateinit var legendScrollView: View
    private lateinit var legendItemsContainer: LinearLayout
    private lateinit var ivLegendChevron: ImageView
    private var isLegendExpanded = false

    private lateinit var floorSwitcherCard: View
    private lateinit var floorDockScroll: HorizontalScrollView
    private lateinit var floorPillsContainer: LinearLayout
    private val floorPillViews = mutableListOf<TextView>()

    private lateinit var boothBottomSheet: View
    private lateinit var sheetHeader: View
    private lateinit var sheetScrollView: View
    private lateinit var cardBoothCode: MaterialCardView
    private lateinit var tvBoothCode: TextView
    private lateinit var tvBoothName: TextView
    private lateinit var tvBoothSummaryMeta: TextView
    private lateinit var cardStatusTile: MaterialCardView
    private lateinit var ivStatusTileIcon: ImageView
    private lateinit var tvBoothStatus: TextView
    private lateinit var tvExpandHint: TextView
    private lateinit var tvBoothLocation: TextView
    private lateinit var tvBoothHours: TextView
    private lateinit var tvBoothDescription: TextView
    private lateinit var chipGroupKeywords: ChipGroup
    private lateinit var btnFavoriteBooth: ImageButton
    private lateinit var btnCloseSheet: ImageButton
    private lateinit var bottomSheetBehavior: BottomSheetBehavior<View>
    private var isSheetTitleExpanded = false
    private var currentBoothId: String? = null
    private val favoriteBoothIds = mutableSetOf<String>()

    private val floors = MallFloor.entries
    private var currentFloorIndex = MallFloor.L1.ordinal

    private var systemTopInset = 0
    private var systemBottomInset = 0
    private var systemLeftInset = 0
    private var systemRightInset = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Use light status bar icons over the dark GigaMall gradient canopy.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContentView(R.layout.activity_main)

        bindViews()
        setupEdgeToEdgeInsets()
        setupLegend()
        setupFloorDock()
        setupBottomSheet()
        setupMap()
    }

    private fun bindViews() {
        rootLayout = findViewById(R.id.main)
        mallMapView = findViewById(R.id.mallMapView)
        topOverlayContainer = findViewById(R.id.topOverlayContainer)
        canopyHeaderRow = findViewById(R.id.canopyHeaderRow)
        searchBarCard = findViewById(R.id.searchBarCard)
        tvCurrentFloor = findViewById(R.id.tvCurrentFloor)
        tvCurrentFloorSubtitle = findViewById(R.id.tvCurrentFloorSubtitle)

        legendCard = findViewById(R.id.legendCard)
        legendHeader = findViewById(R.id.legendHeader)
        legendContent = findViewById(R.id.legendContent)
        legendScrollView = findViewById(R.id.legendScrollView)
        legendItemsContainer = findViewById(R.id.legendItemsContainer)
        ivLegendChevron = findViewById(R.id.ivLegendChevron)

        floorSwitcherCard = findViewById(R.id.floorSwitcherCard)
        floorDockScroll = findViewById(R.id.floorDockScroll)
        floorPillsContainer = findViewById(R.id.floorPillsContainer)

        boothBottomSheet = findViewById(R.id.boothBottomSheet)
        sheetHeader = findViewById(R.id.sheetHeader)
        sheetScrollView = findViewById(R.id.sheetScrollView)
        cardBoothCode = findViewById(R.id.cardBoothCode)
        tvBoothCode = findViewById(R.id.tvBoothCode)
        tvBoothName = findViewById(R.id.tvBoothName)
        tvBoothSummaryMeta = findViewById(R.id.tvBoothSummaryMeta)
        cardStatusTile = findViewById(R.id.cardStatusTile)
        ivStatusTileIcon = findViewById(R.id.ivStatusTileIcon)
        tvBoothStatus = findViewById(R.id.tvBoothStatus)
        tvExpandHint = findViewById(R.id.tvExpandHint)
        tvBoothLocation = findViewById(R.id.tvBoothLocation)
        tvBoothHours = findViewById(R.id.tvBoothHours)
        tvBoothDescription = findViewById(R.id.tvBoothDescription)
        chipGroupKeywords = findViewById(R.id.chipGroupKeywords)
        btnFavoriteBooth = findViewById(R.id.btnFavoriteBooth)
        btnCloseSheet = findViewById(R.id.btnCloseSheet)
    }

    // Apply system bar insets to floating overlays while keeping Map and Canopy edge-to-edge.
    private fun setupEdgeToEdgeInsets() {
        val density = resources.displayMetrics.density
        val pad16 = (16f * density).toInt()
        val pad18 = (18f * density).toInt()
        val pad10 = (10f * density).toInt()
        val pad12 = (12f * density).toInt()
        val pad22 = (22f * density).toInt()
        val basePeekHeight = (114f * density).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            systemTopInset = bars.top
            systemBottomInset = bars.bottom
            systemLeftInset = bars.left
            systemRightInset = bars.right

            canopyHeaderRow.setPadding(
                pad16 + systemLeftInset,
                pad10 + systemTopInset,
                pad16 + systemRightInset,
                pad12
            )

            (searchBarCard.layoutParams as ViewGroup.MarginLayoutParams).apply {
                marginStart = pad16 + systemLeftInset
                marginEnd = pad16 + systemRightInset
            }
            searchBarCard.requestLayout()

            (legendCard.layoutParams as ViewGroup.MarginLayoutParams).apply {
                marginEnd = pad16 + systemRightInset
            }

            (floorSwitcherCard.layoutParams as ViewGroup.MarginLayoutParams).apply {
                marginStart = pad16 + systemLeftInset
                marginEnd = pad16 + systemRightInset
                bottomMargin = pad16 + systemBottomInset
            }
            floorSwitcherCard.requestLayout()

            sheetHeader.setPadding(
                pad18 + systemLeftInset,
                pad10,
                pad18 + systemRightInset,
                pad12
            )
            sheetScrollView.setPadding(
                pad18 + systemLeftInset,
                (2f * density).toInt(),
                pad18 + systemRightInset,
                pad22 + systemBottomInset
            )

            bottomSheetBehavior.peekHeight = basePeekHeight + systemBottomInset
            syncLegendTopPosition()
            updateFloorSwitcherPosition()
            insets
        }

        topOverlayContainer.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            syncLegendTopPosition()
        }
    }

    private fun syncLegendTopPosition() {
        val density = resources.displayMetrics.density
        val extraGap = (4f * density).toInt()
        val lp = legendCard.layoutParams as ViewGroup.MarginLayoutParams
        val targetTop = (topOverlayContainer.height + extraGap).coerceAtLeast(padTopFallback(density))
        if (lp.topMargin != targetTop) {
            lp.topMargin = targetTop
            legendCard.layoutParams = lp
        }
    }

    private fun padTopFallback(density: Float): Int = systemTopInset + (120f * density).toInt()

    // Populate floating legend dynamically from BoothColors so map and legend stay in sync.
    private fun setupLegend() {
        val inflater = LayoutInflater.from(this)
        val density = resources.displayMetrics.density
        val magentaColor = ContextCompat.getColor(this, R.color.brand_magenta)
        val dividerColor = ContextCompat.getColor(this, R.color.brand_sheet_border)

        fun addSectionTitle(title: String, topMarginDp: Int) {
            val tv = TextView(this).apply {
                text = title
                setTextColor(magentaColor)
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (topMarginDp * density).toInt()
                    bottomMargin = (3f * density).toInt()
                }
            }
            legendItemsContainer.addView(tv)
        }

        fun addSwatchRow(label: String, fill: Int, stroke: Int, iconRes: Int? = null) {
            val row = inflater.inflate(R.layout.item_legend_entry, legendItemsContainer, false)
            val card = row.findViewById<MaterialCardView>(R.id.legendSwatchCard)
            val icon = row.findViewById<ImageView>(R.id.legendSwatchIcon)
            val text = row.findViewById<TextView>(R.id.legendItemLabel)

            card.setCardBackgroundColor(fill)
            card.strokeColor = stroke
            card.radius = 7f * density
            if (iconRes != null) {
                icon.setImageResource(iconRes)
                icon.visibility = View.VISIBLE
            }
            text.text = label
            legendItemsContainer.addView(row)
        }

        addSectionTitle(getString(R.string.label_legend_section_booths), 0)
        for (category in BoothCategory.entries) {
            val palette = BoothColors.paletteOf(category)
            addSwatchRow(category.displayName, palette.fill, palette.stroke)
        }
        val cs = BoothColors.comingSoon
        addSwatchRow(getString(R.string.label_legend_coming_soon), cs.fill, cs.stroke)

        val divider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                (164f * density).toInt(),
                (1f * density).toInt().coerceAtLeast(1)
            ).apply {
                topMargin = (6f * density).toInt()
                bottomMargin = (5f * density).toInt()
            }
            setBackgroundColor(dividerColor)
        }
        legendItemsContainer.addView(divider)

        addSectionTitle(getString(R.string.label_legend_section_facilities), 0)
        addSwatchRow(
            getString(R.string.label_legend_elevator),
            BoothColors.elevatorBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_elevator
        )
        addSwatchRow(
            getString(R.string.label_legend_escalator),
            BoothColors.escalatorBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_escalator
        )
        addSwatchRow(
            getString(R.string.label_legend_toilet),
            BoothColors.toiletBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_toilet
        )
        addSwatchRow(
            getString(R.string.label_legend_exit),
            BoothColors.exitBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_exit
        )

        legendHeader.setOnClickListener {
            isLegendExpanded = !isLegendExpanded
            legendContent.visibility = if (isLegendExpanded) View.VISIBLE else View.GONE
            ivLegendChevron.animate().rotation(if (isLegendExpanded) 180f else 0f).setDuration(180L).start()
            if (isLegendExpanded) {
                legendScrollView.post {
                    val maxH = (resources.displayMetrics.heightPixels * 0.42f).toInt()
                    val desiredH = legendItemsContainer.height
                    val lp = legendScrollView.layoutParams
                    lp.height = if (desiredH > maxH) maxH else LinearLayout.LayoutParams.WRAP_CONTENT
                    legendScrollView.layoutParams = lp
                }
            }
        }
    }

    // Build horizontal pill buttons for one-tap floor switching.
    private fun setupFloorDock() {
        val density = resources.displayMetrics.density
        val minW = (38f * density).toInt()
        val pillH = (34f * density).toInt()
        val padH = (10f * density).toInt()
        val gap = (2f * density).toInt()

        floorPillsContainer.removeAllViews()
        floorPillViews.clear()

        floors.forEachIndexed { index, floor ->
            val pill = TextView(this).apply {
                text = floor.code
                gravity = Gravity.CENTER
                includeFontPadding = false
                minWidth = minW
                height = pillH
                setPadding(padH, 0, padH, 0)
                textSize = 12f
                setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    pillH
                ).apply {
                    marginStart = gap
                    marginEnd = gap
                }
                setOnClickListener {
                    selectFloorFromControls(index)
                }
            }
            floorPillsContainer.addView(pill)
            floorPillViews.add(pill)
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

        btnFavoriteBooth.setOnClickListener {
            val id = currentBoothId ?: return@setOnClickListener
            val isFavorite = if (favoriteBoothIds.contains(id)) {
                favoriteBoothIds.remove(id)
                false
            } else {
                favoriteBoothIds.add(id)
                true
            }
            updateFavoriteToggleUi(isFavorite)
        }

        btnCloseSheet.setOnClickListener {
            clearSelection()
        }

        bottomSheetBehavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
            override fun onStateChanged(bottomSheet: View, newState: Int) {
                if (newState == BottomSheetBehavior.STATE_HIDDEN) {
                    mallMapView.setSelectedBoothId(null)
                }
                when (newState) {
                    BottomSheetBehavior.STATE_EXPANDED -> updateSheetHeaderExpansion(true)
                    BottomSheetBehavior.STATE_COLLAPSED, BottomSheetBehavior.STATE_HIDDEN ->
                        updateSheetHeaderExpansion(false)
                }
                updateFloorSwitcherPosition()
            }

            override fun onSlide(bottomSheet: View, slideOffset: Float) {
                if (slideOffset >= 0.35f) {
                    updateSheetHeaderExpansion(true)
                } else if (slideOffset <= 0.15f) {
                    updateSheetHeaderExpansion(false)
                }
                updateFloorSwitcherPosition()
            }
        })

        rootLayout.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateFloorSwitcherPosition()
        }
    }

    // Show full multi-line booth title only when the sheet is expanded.
    private fun updateSheetHeaderExpansion(expanded: Boolean) {
        if (isSheetTitleExpanded == expanded) return
        isSheetTitleExpanded = expanded
        tvBoothName.maxLines = if (expanded) Int.MAX_VALUE else 1
        tvBoothName.ellipsize = if (expanded) null else TextUtils.TruncateAt.END
        tvExpandHint.visibility = if (expanded) View.GONE else View.VISIBLE
    }

    // Update the star toggle appearance independently of map state.
    private fun updateFavoriteToggleUi(isFavorite: Boolean) {
        btnFavoriteBooth.setBackgroundResource(
            if (isFavorite) R.drawable.bg_star_active else R.drawable.bg_filter_pill
        )
        btnFavoriteBooth.setImageResource(
            if (isFavorite) R.drawable.ic_star_filled else R.drawable.ic_star
        )
        btnFavoriteBooth.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                this,
                if (isFavorite) R.color.tile_amber_icon else R.color.brand_plum_mid
            )
        )
        btnFavoriteBooth.isSelected = isFavorite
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
        currentBoothId = booth.id
        updateFavoriteToggleUi(booth.id in favoriteBoothIds)
        val palette = BoothColors.paletteOf(booth)
        cardBoothCode.setCardBackgroundColor(palette.fill)
        cardBoothCode.strokeColor = palette.stroke
        tvBoothCode.text = booth.code
        tvBoothName.text = booth.name
        tvBoothSummaryMeta.text = "${booth.category.displayName} / ${booth.zone.title}"

        tvBoothLocation.text = "${booth.floor.code}, ${booth.zone.title}"
        tvBoothHours.text = booth.openingHours
        tvBoothDescription.text = booth.description

        val (tileBg, tileAccent) = statusColorsOf(booth.status)
        cardStatusTile.setCardBackgroundColor(tileBg)
        ivStatusTileIcon.imageTintList = ColorStateList.valueOf(tileAccent)
        tvBoothStatus.text = booth.status.displayName
        tvBoothStatus.setTextColor(tileAccent)

        bindKeywordChips(booth.keywords)
        updateSheetHeaderExpansion(bottomSheetBehavior.state == BottomSheetBehavior.STATE_EXPANDED)
    }

    private fun bindKeywordChips(keywords: List<String>) {
        chipGroupKeywords.removeAllViews()
        if (keywords.isEmpty()) {
            chipGroupKeywords.visibility = View.GONE
            return
        }

        val density = resources.displayMetrics.density
        val strokeColor = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.brand_chip_stroke))
        val bgColor = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.white))
        val textColor = ContextCompat.getColor(this, R.color.brand_violet)

        chipGroupKeywords.visibility = View.VISIBLE
        keywords.take(6).forEach { keyword ->
            val chip = Chip(this).apply {
                text = keyword
                isClickable = false
                isCheckable = false
                setEnsureMinTouchTargetSize(false)
                chipBackgroundColor = bgColor
                chipStrokeColor = strokeColor
                chipStrokeWidth = 1f * density
                shapeAppearanceModel = ShapeAppearanceModel.builder()
                    .setAllCornerSizes(RelativeCornerSize(0.5f))
                    .build()
                chipMinHeight = 26f * density
                textStartPadding = 6f * density
                textEndPadding = 6f * density
                textSize = 11.5f
                setTextColor(textColor)
            }
            chipGroupKeywords.addView(chip)
        }
    }

    private fun statusColorsOf(status: BoothStatus): Pair<Int, Int> = when (status) {
        BoothStatus.OPEN -> Pair(
            ContextCompat.getColor(this, R.color.tile_green_bg),
            ContextCompat.getColor(this, R.color.tile_green_icon)
        )
        BoothStatus.COMING_SOON -> Pair(
            ContextCompat.getColor(this, R.color.tile_amber_bg),
            ContextCompat.getColor(this, R.color.tile_amber_icon)
        )
        BoothStatus.MAINTENANCE -> Pair(
            ContextCompat.getColor(this, R.color.tile_red_bg),
            ContextCompat.getColor(this, R.color.tile_red_icon)
        )
    }

    private fun clearSelection() {
        mallMapView.setSelectedBoothId(null)
        bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
    }

    // Keep the bottom floor pill dock neatly above the collapsed sheet and fade when expanded.
    private fun updateFloorSwitcherPosition() {
        if (rootLayout.height == 0) return
        val density = resources.displayMetrics.density
        val baseMarginBottom = (16f * density).toInt() + systemBottomInset
        val sheetGap = (12f * density).toInt()
        val visibleSheetHeight = (rootLayout.height - boothBottomSheet.top).coerceAtLeast(0)
        val peekHeight = bottomSheetBehavior.peekHeight.coerceAtLeast(1)

        val liftOffset = (visibleSheetHeight - baseMarginBottom + sheetGap)
            .coerceIn(0, peekHeight + sheetGap)
        floorSwitcherCard.translationY = -liftOffset.toFloat()

        val expandRatio = if (visibleSheetHeight > peekHeight) {
            ((visibleSheetHeight - peekHeight) / (peekHeight * 0.6f)).coerceIn(0f, 1f)
        } else {
            0f
        }
        floorSwitcherCard.alpha = 1f - expandRatio
        floorSwitcherCard.visibility = if (expandRatio >= 0.98f) View.INVISIBLE else View.VISIBLE
    }

    // Trigger smooth vertical camera scroll when the user taps a floor pill.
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
        tvCurrentFloorSubtitle.text = floorSubtitleOf(floor)

        val activeTextColor = Color.WHITE
        val inactiveTextColor = ContextCompat.getColor(this, R.color.brand_muted)

        floorPillViews.forEachIndexed { index, pill ->
            val isActive = index == currentFloorIndex
            pill.setBackgroundResource(
                if (isActive) R.drawable.bg_floor_pill_active else R.drawable.bg_floor_pill_inactive
            )
            pill.setTextColor(if (isActive) activeTextColor else inactiveTextColor)
        }

        floorDockScroll.post {
            val activePill = floorPillViews.getOrNull(currentFloorIndex) ?: return@post
            val scrollX = (activePill.left - (floorDockScroll.width - activePill.width) / 2)
                .coerceAtLeast(0)
            floorDockScroll.smoothScrollTo(scrollX, 0)
        }
    }

    private fun floorSubtitleOf(floor: MallFloor): String = when (floor) {
        MallFloor.B2 -> "Tầng hầm B2 / Bãi xe"
        MallFloor.B1 -> "Tầng hầm B1 / Ẩm thực & Điện máy"
        MallFloor.L1 -> "Tầng 1 / Thời trang & Sảnh"
        MallFloor.L2 -> "Tầng 2 / Siêu thị & Thời trang"
        MallFloor.L3 -> "Tầng 3 / Siêu thị & Gia dụng"
        MallFloor.L4 -> "Tầng 4 / Ẩm thực & Sức khỏe"
        MallFloor.L5 -> "Tầng 5 / Nhà hàng & Ẩm thực"
        MallFloor.L6 -> "Tầng 6 / Giải trí & Rạp phim"
        MallFloor.L7 -> "Tầng 7 / JP World & Sự kiện"
        MallFloor.L8 -> "Tầng 8 / Văn phòng & Sân thượng"
    }
}
