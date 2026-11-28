package com.example.gigamallguide

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.MallFloor
import com.example.gigamallguide.ui.MallMapViewModel
import com.example.gigamallguide.ui.map.MallMapView
import com.example.gigamallguide.ui.overlay.BoothSheetController
import com.example.gigamallguide.ui.overlay.FilterDialogHelper
import com.example.gigamallguide.ui.overlay.FloorDockController
import com.example.gigamallguide.ui.overlay.LegendController
import com.example.gigamallguide.ui.overlay.RoutePlannerController
import com.example.gigamallguide.ui.overlay.SearchPanelController

class MainActivity : AppCompatActivity() {

    private val mapViewModel: MallMapViewModel by viewModels()

    private lateinit var rootLayout: View
    private lateinit var topOverlayContainer: ConstraintLayout
    private lateinit var canopyBackground: View
    private lateinit var brandLockup: View
    private lateinit var tvCurrentFloor: View
    private lateinit var tvCurrentFloorSubtitle: TextView
    private lateinit var searchBarCard: View
    private lateinit var activeFilterBar: View
    private lateinit var canopyBottomSpacer: View
    private lateinit var btnResetViewCard: View
    private lateinit var btnResetView: ImageButton
    private lateinit var mallMapView: MallMapView

    private lateinit var legendController: LegendController
    private lateinit var floorDockController: FloorDockController
    private lateinit var routePlannerController: RoutePlannerController
    private lateinit var boothSheetController: BoothSheetController
    private lateinit var searchPanelController: SearchPanelController

    private var systemTopInset = 0
    private var systemBottomInset = 0
    private var hasPositionedTopOverlays = false
    private val overlayMoveInterpolator = PathInterpolator(0.2f, 0f, 0f, 1f)

    private val isLandscape: Boolean
        get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Use light status bar icons over the dark GigaMall gradient canopy.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContentView(R.layout.activity_main)

        mapViewModel.ensureLoaded(this)

        rootLayout = findViewById(R.id.main)
        topOverlayContainer = findViewById(R.id.topOverlayContainer)
        canopyBackground = findViewById(R.id.canopyBackground)
        brandLockup = findViewById(R.id.brandLockup)
        tvCurrentFloor = findViewById(R.id.tvCurrentFloor)
        tvCurrentFloorSubtitle = findViewById(R.id.tvCurrentFloorSubtitle)
        searchBarCard = findViewById(R.id.searchBarCard)
        activeFilterBar = findViewById(R.id.activeFilterBar)
        canopyBottomSpacer = findViewById(R.id.canopyBottomSpacer)
        btnResetViewCard = findViewById(R.id.btnResetViewCard)
        btnResetView = findViewById(R.id.btnResetView)
        mallMapView = findViewById(R.id.mallMapView)

        legendController = LegendController(rootLayout)
        floorDockController = FloorDockController(rootLayout)
        routePlannerController = RoutePlannerController(rootLayout)
        boothSheetController = BoothSheetController(rootLayout)
        searchPanelController = SearchPanelController(rootLayout)

        applyOrientationTopBarLayout()
        setupEdgeToEdgeInsets()
        setupControllers()
        setupMapCanvas()
        restoreUiState()
    }

    private fun applyOrientationTopBarLayout() {
        if (!isLandscape) return

        val density = resources.displayMetrics.density
        val maxSubtitlePx = MallFloor.entries
            .maxOf { kotlin.math.ceil(tvCurrentFloorSubtitle.paint.measureText(FloorDockController.subtitleOf(it)).toDouble()).toInt() }
            .coerceAtMost((200f * density).toInt())
        tvCurrentFloorSubtitle.maxWidth = maxSubtitlePx
        tvCurrentFloorSubtitle.layoutParams = tvCurrentFloorSubtitle.layoutParams.apply {
            width = maxSubtitlePx
        }
        canopyBottomSpacer.visibility = View.VISIBLE
        brandLockup.setPadding(0, 0, 0, 0)

        val margin16 = (16f * density).toInt()
        val gap12 = (12f * density).toInt()
        val pad8 = (8f * density).toInt()
        val barH = (42f * density).toInt()

        val set = ConstraintSet()
        set.clone(topOverlayContainer)

        set.constrainWidth(R.id.brandLockup, ConstraintSet.WRAP_CONTENT)
        set.clear(R.id.brandLockup, ConstraintSet.END)
        set.connect(R.id.brandLockup, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START, margin16)
        set.connect(R.id.brandLockup, ConstraintSet.TOP, R.id.searchBarCard, ConstraintSet.TOP)
        set.connect(R.id.brandLockup, ConstraintSet.BOTTOM, R.id.searchBarCard, ConstraintSet.BOTTOM)
        set.setMargin(R.id.brandLockup, ConstraintSet.TOP, 0)
        set.setMargin(R.id.brandLockup, ConstraintSet.BOTTOM, 0)

        set.constrainWidth(R.id.tvCurrentFloor, ConstraintSet.WRAP_CONTENT)
        set.connect(R.id.tvCurrentFloor, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END, margin16)
        set.connect(R.id.tvCurrentFloor, ConstraintSet.TOP, R.id.searchBarCard, ConstraintSet.TOP)
        set.connect(R.id.tvCurrentFloor, ConstraintSet.BOTTOM, R.id.searchBarCard, ConstraintSet.BOTTOM)

        set.constrainWidth(R.id.searchBarCard, ConstraintSet.MATCH_CONSTRAINT)
        set.constrainHeight(R.id.searchBarCard, barH)
        set.clear(R.id.searchBarCard, ConstraintSet.BOTTOM)
        set.connect(R.id.searchBarCard, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP, pad8)
        set.connect(R.id.searchBarCard, ConstraintSet.START, R.id.brandLockup, ConstraintSet.END, gap12)
        set.connect(R.id.searchBarCard, ConstraintSet.END, R.id.tvCurrentFloor, ConstraintSet.START, gap12)
        set.setMargin(R.id.searchBarCard, ConstraintSet.BOTTOM, 0)

        set.connect(R.id.canopyBackground, ConstraintSet.BOTTOM, R.id.canopyBottomSpacer, ConstraintSet.BOTTOM, 0)

        set.connect(R.id.activeFilterBar, ConstraintSet.TOP, R.id.canopyBottomSpacer, ConstraintSet.BOTTOM, pad8)
        set.connect(R.id.activeFilterBar, ConstraintSet.START, R.id.searchBarCard, ConstraintSet.START, 0)
        set.connect(R.id.activeFilterBar, ConstraintSet.END, R.id.searchBarCard, ConstraintSet.END, 0)

        set.applyTo(topOverlayContainer)
    }

    private fun setupEdgeToEdgeInsets() {
        val density = resources.displayMetrics.density
        val pad16 = (16f * density).toInt()
        val pad10 = (10f * density).toInt()
        val pad12 = (12f * density).toInt()
        val pad8 = (8f * density).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            systemTopInset = bars.top
            systemBottomInset = bars.bottom

            if (isLandscape) {
                (brandLockup.layoutParams as ViewGroup.MarginLayoutParams).apply {
                    marginStart = pad16 + bars.left
                }
                (searchBarCard.layoutParams as ViewGroup.MarginLayoutParams).apply {
                    topMargin = pad8 + bars.top
                }
                (tvCurrentFloor.layoutParams as ViewGroup.MarginLayoutParams).apply {
                    marginEnd = pad16 + bars.right
                }
                brandLockup.requestLayout()
                searchBarCard.requestLayout()
                tvCurrentFloor.requestLayout()
            } else {
                brandLockup.setPadding(pad16 + bars.left, 0, pad10, 0)
                (brandLockup.layoutParams as ViewGroup.MarginLayoutParams).apply {
                    topMargin = pad10 + bars.top
                }
                (tvCurrentFloor.layoutParams as ViewGroup.MarginLayoutParams).apply {
                    marginEnd = pad16 + bars.right
                }
                brandLockup.requestLayout()
                tvCurrentFloor.requestLayout()
            }

            searchPanelController.applyInsets(pad16 + bars.left, pad16 + bars.right)
            (btnResetViewCard.layoutParams as ViewGroup.MarginLayoutParams).apply {
                marginStart = pad16 + bars.left
            }
            legendController.applyRightInset(pad16 + bars.right)
            val dockBottom = (if (isLandscape) pad12 else pad16) + bars.bottom
            floorDockController.applyInsets(pad16 + bars.left, pad16 + bars.right, dockBottom)
            boothSheetController.applyInsets(bars.left, bars.right, bars.bottom)

            syncOverlayPositions()
            insets
        }

        topOverlayContainer.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            syncOverlayTopMargins()
        }
        rootLayout.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            syncFloorDockPosition()
        }
    }

    private fun setupControllers() {
        btnResetView.setOnClickListener {
            searchPanelController.dismissFocus()
            mapViewModel.activeFloor = MallFloor.L1
            floorDockController.selectFloor(MallFloor.L1)
            mallMapView.resetView(targetFloor = MallFloor.L1, animated = true)
        }

        legendController.setup { expanded ->
            mapViewModel.isLegendExpanded = expanded
        }

        floorDockController.setup(MallFloor.entries) { floor ->
            searchPanelController.dismissFocus()
            if (floor != mapViewModel.activeFloor) {
                mapViewModel.activeFloor = floor
                floorDockController.selectFloor(floor)
                mallMapView.scrollToFloor(floor, animated = true)
            }
        }

        routePlannerController.setup(
            onStopClicked = { booth ->
                searchPanelController.dismissFocus()
                if (mapViewModel.isRoutePlannerExpanded) {
                    mapViewModel.isRoutePlannerExpanded = false
                }
                focusAndSelectBooth(booth)
            },
            onStopRemoved = { boothId ->
                mapViewModel.removeFromRoute(boothId)
                if (boothId == mapViewModel.selectedBoothId) {
                    boothSheetController.updateRouteState(false)
                }
                refreshRoutePlannerUi()
            },
            onStopMoved = { fromIndex, toIndex ->
                mapViewModel.moveRouteStop(fromIndex, toIndex)
                mallMapView.setRouteBoothIds(mapViewModel.routeBoothIds)
            },
            onExpandChanged = { expanded ->
                mapViewModel.isRoutePlannerExpanded = expanded
                refreshRoutePlannerUi()
            }
        )

        boothSheetController.setup(
            onHidden = {
                mapViewModel.selectedBoothId = null
                mapViewModel.isSheetExpanded = false
                mallMapView.setSelectedBoothId(null)
                refreshRoutePlannerUi()
            },
            onCloseClicked = {
                clearSelectedBooth()
            },
            onFavoriteClicked = {
                val boothId = mapViewModel.selectedBoothId ?: return@setup
                val isFav = mapViewModel.toggleFavorite(boothId)
                boothSheetController.updateFavoriteState(isFav)
                mallMapView.setFavoriteBoothIds(mapViewModel.favoriteBoothIds)
                if (mapViewModel.filterCriteria.favoritesOnly) {
                    refreshSearchAndFilterState(autoScrollToMatch = false)
                }
            },
            onRouteClicked = {
                val boothId = mapViewModel.selectedBoothId ?: return@setup
                val inRoute = mapViewModel.toggleRoute(boothId)
                boothSheetController.updateRouteState(inRoute)
                refreshRoutePlannerUi()
            },
            onExpandChanged = { expanded ->
                mapViewModel.isSheetExpanded = expanded
            },
            onSlide = {
                syncFloorDockPosition()
            }
        )

        searchPanelController.setup(
            onQueryChanged = { query ->
                mapViewModel.searchQuery = query
                refreshSearchAndFilterState(autoScrollToMatch = false)
            },
            onOpenFilter = {
                FilterDialogHelper.show(
                    context = this,
                    currentQuery = mapViewModel.searchQuery,
                    currentCriteria = mapViewModel.filterCriteria,
                    allBooths = mapViewModel.allBooths,
                    favoriteIds = mapViewModel.favoriteBoothIds
                ) { nextCriteria ->
                    mapViewModel.filterCriteria = nextCriteria
                    refreshSearchAndFilterState(autoScrollToMatch = true)
                }
            },
            onClearAll = {
                mapViewModel.clearSearchAndFilter()
                refreshSearchAndFilterState(autoScrollToMatch = false)
            },
            onResultClicked = { booth ->
                focusAndSelectBooth(booth)
            }
        )
    }

    private fun setupMapCanvas() {
        mallMapView.setFloors(mapViewModel.floorMaps, initialFloor = mapViewModel.activeFloor)

        mallMapView.onBoothSelected = { booth ->
            searchPanelController.dismissFocus()
            if (mapViewModel.isRoutePlannerExpanded) {
                mapViewModel.isRoutePlannerExpanded = false
            }
            if (booth == null) {
                mapViewModel.selectedBoothId = null
                mapViewModel.isSheetExpanded = false
                boothSheetController.hide()
            } else {
                mapViewModel.selectedBoothId = booth.id
                boothSheetController.showBooth(
                    booth = booth,
                    isFavorite = booth.id in mapViewModel.favoriteBoothIds,
                    inRoute = mapViewModel.isInRoute(booth.id),
                    expanded = mapViewModel.isSheetExpanded
                )
            }
            refreshRoutePlannerUi()
        }

        mallMapView.onActiveFloorChanged = { floor ->
            mapViewModel.activeFloor = floor
            floorDockController.selectFloor(floor)
        }
    }

    private fun restoreUiState() {
        floorDockController.selectFloor(mapViewModel.activeFloor)
        legendController.setExpanded(mapViewModel.isLegendExpanded, animate = false)
        mallMapView.setFavoriteBoothIds(mapViewModel.favoriteBoothIds)
        searchPanelController.setQuerySilently(mapViewModel.searchQuery)
        refreshSearchAndFilterState(autoScrollToMatch = false)

        val camX = mapViewModel.savedCameraWorldX
        val camY = mapViewModel.savedCameraWorldY
        val camScale = mapViewModel.savedCameraScale
        if (camX != null && camY != null && camScale != null) {
            mallMapView.restoreCameraState(camX, camY, camScale)
        }

        val restoredBooth = mapViewModel.findBoothById(mapViewModel.selectedBoothId)
        if (restoredBooth != null) {
            mallMapView.setSelectedBoothId(restoredBooth.id)
            boothSheetController.showBooth(
                booth = restoredBooth,
                isFavorite = restoredBooth.id in mapViewModel.favoriteBoothIds,
                inRoute = mapViewModel.isInRoute(restoredBooth.id),
                expanded = mapViewModel.isSheetExpanded
            )
        }
        refreshRoutePlannerUi(animate = false)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        mallMapView.captureCameraState()?.let { (wx, wy, scale) ->
            mapViewModel.savedCameraWorldX = wx
            mapViewModel.savedCameraWorldY = wy
            mapViewModel.savedCameraScale = scale
        }
        super.onSaveInstanceState(outState)
    }

    private fun refreshRoutePlannerUi(animate: Boolean = true) {
        mallMapView.setRouteBoothIds(mapViewModel.routeBoothIds)
        routePlannerController.render(
            stops = mapViewModel.getRouteBooths(),
            selectedBoothId = mapViewModel.selectedBoothId,
            expanded = mapViewModel.isRoutePlannerExpanded,
            animate = animate
        )
    }

    private fun refreshSearchAndFilterState(autoScrollToMatch: Boolean) {
        val matched = mapViewModel.computeMatchedBooths()
        val hasQueryOrFilter = mapViewModel.hasActiveQueryOrFilter()

        mallMapView.setFilteredBoothIds(
            if (hasQueryOrFilter) matched.map { it.id }.toSet() else null
        )

        val selectedId = mapViewModel.selectedBoothId
        if (hasQueryOrFilter && selectedId != null && matched.none { it.id == selectedId }) {
            clearSelectedBooth()
        }

        searchPanelController.renderState(
            query = mapViewModel.searchQuery,
            criteria = mapViewModel.filterCriteria,
            matched = matched,
            favoriteIds = mapViewModel.favoriteBoothIds
        )

        if (autoScrollToMatch && mapViewModel.filterCriteria.isActive && matched.isNotEmpty()) {
            if (matched.none { it.floor == mapViewModel.activeFloor }) {
                val targetFloor = matched.first().floor
                mapViewModel.activeFloor = targetFloor
                floorDockController.selectFloor(targetFloor)
                mallMapView.scrollToFloor(targetFloor, animated = true)
            }
        }
    }

    private fun focusAndSelectBooth(booth: Booth) {
        mapViewModel.activeFloor = booth.floor
        mapViewModel.selectedBoothId = booth.id
        floorDockController.selectFloor(booth.floor)
        mallMapView.focusOnBooth(booth, animated = true)
        boothSheetController.showBooth(
            booth = booth,
            isFavorite = booth.id in mapViewModel.favoriteBoothIds,
            inRoute = mapViewModel.isInRoute(booth.id),
            expanded = false
        )
        refreshRoutePlannerUi()
    }

    private fun clearSelectedBooth() {
        mapViewModel.selectedBoothId = null
        mapViewModel.isSheetExpanded = false
        mallMapView.setSelectedBoothId(null)
        boothSheetController.hide()
        refreshRoutePlannerUi()
    }

    private fun syncOverlayPositions() {
        syncOverlayTopMargins()
        syncFloorDockPosition()
    }

    private fun syncOverlayTopMargins() {
        val density = resources.displayMetrics.density
        val extraGap = (4f * density).toInt()
        val targetTop = if (isLandscape) {
            val fallbackTop = systemTopInset + (64f * density).toInt()
            (canopyBackground.bottom + extraGap).coerceAtLeast(fallbackTop)
        } else {
            when {
                activeFilterBar.visibility == View.VISIBLE && topOverlayContainer.height > 0 ->
                    topOverlayContainer.height + (2f * density).toInt()
                searchBarCard.bottom > 0 ->
                    searchBarCard.bottom + (8f * density).toInt()
                else ->
                    systemTopInset + (114f * density).toInt()
            }
        }
        val shouldAnimateMove = hasPositionedTopOverlays && btnResetViewCard.isLaidOut && !isLandscape
        (btnResetViewCard.layoutParams as ViewGroup.MarginLayoutParams).let { lp ->
            if (lp.topMargin != targetTop) {
                val oldTop = lp.topMargin
                lp.topMargin = targetTop
                btnResetViewCard.layoutParams = lp
                if (shouldAnimateMove) {
                    btnResetViewCard.animate().cancel()
                    btnResetViewCard.translationY += (oldTop - targetTop).toFloat()
                    btnResetViewCard.animate()
                        .translationY(0f)
                        .setDuration(220L)
                        .setInterpolator(overlayMoveInterpolator)
                        .start()
                }
            }
        }
        legendController.updateTopMargin(targetTop, animate = shouldAnimateMove)
        searchPanelController.updateDropdownTopMargin(targetTop)
        if (isLandscape && searchBarCard.width > 0) {
            searchPanelController.alignDropdownToSearchBar(searchBarCard.left, searchBarCard.width)
        }
        if (topOverlayContainer.height > 0) {
            hasPositionedTopOverlays = true
        }
    }

    private fun syncFloorDockPosition() {
        floorDockController.updatePositionForSheet(
            rootHeight = rootLayout.height,
            sheetTop = boothSheetController.sheetTop,
            peekHeight = boothSheetController.peekHeight,
            systemBottomInset = systemBottomInset
        )
    }

    override fun onDestroy() {
        searchPanelController.release()
        super.onDestroy()
    }
}
