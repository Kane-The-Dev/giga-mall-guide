package com.example.gigamallguide.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.gigamallguide.data.MockMallRepository
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.FloorMap
import com.example.gigamallguide.model.MallFilterCriteria
import com.example.gigamallguide.model.MallFloor
import com.example.gigamallguide.model.MallSearchEngine

// Holds map, filter, selection, and favorite state across configuration changes.
class MallMapViewModel : ViewModel() {

    var floorMaps: List<FloorMap> = emptyList()
        private set
    var allBooths: List<Booth> = emptyList()
        private set

    var activeFloor: MallFloor = MallFloor.L1
    var selectedBoothId: String? = null
    var searchQuery: String = ""
    var filterCriteria: MallFilterCriteria = MallFilterCriteria()
    val favoriteBoothIds: MutableSet<String> = mutableSetOf()
    var isLegendExpanded: Boolean = false
    var isSheetExpanded: Boolean = false

    fun ensureLoaded(context: Context) {
        if (floorMaps.isNotEmpty()) return
        val loaded = MockMallRepository.getAllFloorMaps(context.applicationContext)
        floorMaps = loaded
        allBooths = loaded.flatMap { it.booths }
    }

    fun findBoothById(id: String?): Booth? {
        if (id == null) return null
        return allBooths.firstOrNull { it.id == id }
    }

    fun hasActiveQueryOrFilter(): Boolean =
        filterCriteria.isActive || searchQuery.isNotBlank()

    fun computeMatchedBooths(): List<Booth> =
        MallSearchEngine.filterAndRank(allBooths, searchQuery, filterCriteria, favoriteBoothIds)

    fun toggleFavorite(boothId: String): Boolean {
        return if (favoriteBoothIds.contains(boothId)) {
            favoriteBoothIds.remove(boothId)
            false
        } else {
            favoriteBoothIds.add(boothId)
            true
        }
    }

    fun clearSearchAndFilter() {
        searchQuery = ""
        filterCriteria = MallFilterCriteria()
    }
}
