package com.example.gigamallguide

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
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
    private lateinit var topOverlayContainer: View
    private lateinit var canopyHeaderRow: View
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Use light status bar icons over the dark GigaMall gradient canopy.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContentView(R.layout.activity_main)

        mapViewModel.ensureLoaded(this)

        rootLayout = findViewById(R.id.main)
        topOverlayContainer = findViewById(R.id.topOverlayContainer)
        canopyHeaderRow = findViewById(R.id.canopyHeaderRow)
        btnResetViewCard = findViewById(R.id.btnResetViewCard)
        btnResetView = findViewById(R.id.btnResetView)
        mallMapView = findViewById(R.id.mallMapView)

        legendController = LegendController(rootLayout)
        floorDockController = FloorDockController(rootLayout)
        routePlannerController = RoutePlannerController(rootLayout)
        boothSheetController = BoothSheetController(rootLayout)
        searchPanelController = SearchPanelController(rootLayout)

        setupEdgeToEdgeInsets()
        setupControllers()
        setupMapCanvas()
        restoreUiState()
    }

    private fun setupEdgeToEdgeInsets() {
        val density = resources.displayMetrics.density
        val pad16 = (16f * density).toInt()
        val pad10 = (10f * density).toInt()
        val pad12 = (12f * density).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            systemTopInset = bars.top
            systemBottomInset = bars.bottom

            canopyHeaderRow.setPadding(pad16 + bars.left, pad10 + bars.top, pad16 + bars.right, pad12)
            searchPanelController.applyInsets(pad16 + bars.left, pad16 + bars.right)
            (btnResetViewCard.layoutParams as ViewGroup.MarginLayoutParams).apply {
                marginStart = pad16 + bars.left
            }
            legendController.applyRightInset(pad16 + bars.right)
            floorDockController.applyInsets(pad16 + bars.left, pad16 + bars.right, pad16 + bars.bottom)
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
        searchPanelController.setQuerySilently(mapViewModel.searchQuery)
        refreshSearchAndFilterState(autoScrollToMatch = false)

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

    private fun refreshRoutePlannerUi(animate: Boolean = true) {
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
        val fallbackTop = systemTopInset + (120f * density).toInt()
        val targetTop = (topOverlayContainer.height + extraGap).coerceAtLeast(fallbackTop)
        (btnResetViewCard.layoutParams as ViewGroup.MarginLayoutParams).let { lp ->
            if (lp.topMargin != targetTop) {
                lp.topMargin = targetTop
                btnResetViewCard.layoutParams = lp
            }
        }
        legendController.updateTopMargin(targetTop)
        searchPanelController.updateDropdownTopMargin(targetTop)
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
