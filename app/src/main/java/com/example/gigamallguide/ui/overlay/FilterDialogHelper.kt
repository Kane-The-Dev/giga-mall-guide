package com.example.gigamallguide.ui.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.gigamallguide.R
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.BoothCategory
import com.example.gigamallguide.model.BoothStatus
import com.example.gigamallguide.model.FloorZone
import com.example.gigamallguide.model.MallFilterCriteria
import com.example.gigamallguide.model.MallFloor
import com.example.gigamallguide.model.MallSearchEngine
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.shape.RelativeCornerSize
import com.google.android.material.shape.ShapeAppearanceModel

// Presents the multi-criteria filter sheet for category, floor, zone, status, and favorites.
object FilterDialogHelper {

    fun show(
        context: Context,
        currentQuery: String,
        currentCriteria: MallFilterCriteria,
        allBooths: List<Booth>,
        favoriteIds: Set<String>,
        onApply: (MallFilterCriteria) -> Unit
    ) {
        val dialog = BottomSheetDialog(context)
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_filter, null)
        dialog.setContentView(view)

        val btnClose = view.findViewById<ImageButton>(R.id.btnCloseFilter)
        val filterScroll = view.findViewById<View>(R.id.filterScrollView)
        val rowFav = view.findViewById<View>(R.id.rowFavoritesFilter)
        val tvFavSubtitle = view.findViewById<TextView>(R.id.tvFilterFavSubtitle)
        val switchFav = view.findViewById<MaterialSwitch>(R.id.switchFavoritesOnly)
        val cgCategory = view.findViewById<ChipGroup>(R.id.cgFilterCategory)
        val cgFloor = view.findViewById<ChipGroup>(R.id.cgFilterFloor)
        val cgZone = view.findViewById<ChipGroup>(R.id.cgFilterZone)
        val cgStatus = view.findViewById<ChipGroup>(R.id.cgFilterStatus)
        val filterFooter = view.findViewById<View>(R.id.filterFooter)
        val btnReset = view.findViewById<TextView>(R.id.btnResetFilter)
        val btnApply = view.findViewById<TextView>(R.id.btnApplyFilter)

        val draftCategories = currentCriteria.categories.toMutableSet()
        val draftFloors = currentCriteria.floors.toMutableSet()
        val draftZones = currentCriteria.zones.toMutableSet()
        val draftStatuses = currentCriteria.statuses.toMutableSet()
        var draftFavOnly = currentCriteria.favoritesOnly

        fun buildDraft() = MallFilterCriteria(
            categories = draftCategories.toSet(),
            floors = draftFloors.toSet(),
            zones = draftZones.toSet(),
            statuses = draftStatuses.toSet(),
            favoritesOnly = draftFavOnly
        )

        fun refreshPreviewCount() {
            val count = MallSearchEngine.filterAndRank(
                allBooths,
                currentQuery,
                buildDraft(),
                favoriteIds
            ).size
            btnApply.text = context.getString(R.string.action_apply_filter, count)
        }

        tvFavSubtitle.text = context.getString(R.string.label_favorites_only_hint, favoriteIds.size)
        switchFav.isChecked = draftFavOnly
        rowFav.setOnClickListener { switchFav.toggle() }
        switchFav.setOnCheckedChangeListener { _, checked ->
            draftFavOnly = checked
            refreshPreviewCount()
        }

        addFilterChips(context, cgCategory, BoothCategory.entries, draftCategories, { it.displayName }) {
            refreshPreviewCount()
        }
        addFilterChips(context, cgFloor, MallFloor.entries, draftFloors, { it.code }) {
            refreshPreviewCount()
        }
        addFilterChips(context, cgZone, FloorZone.entries, draftZones, { it.title }) {
            refreshPreviewCount()
        }
        addFilterChips(context, cgStatus, BoothStatus.entries, draftStatuses, { it.displayName }) {
            refreshPreviewCount()
        }

        refreshPreviewCount()

        btnClose.setOnClickListener { dialog.dismiss() }
        btnReset.setOnClickListener {
            draftCategories.clear()
            draftFloors.clear()
            draftZones.clear()
            draftStatuses.clear()
            draftFavOnly = false
            switchFav.isChecked = false
            listOf(cgCategory, cgFloor, cgZone, cgStatus).forEach { group ->
                for (i in 0 until group.childCount) {
                    (group.getChildAt(i) as? Chip)?.isChecked = false
                }
            }
            refreshPreviewCount()
        }
        btnApply.setOnClickListener {
            onApply(buildDraft())
            dialog.dismiss()
        }

        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.show()

        val sheet = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        if (sheet != null) {
            sheet.background = null
            sheet.elevation = 0f

            val density = context.resources.displayMetrics.density
            val pad20 = (20f * density).toInt()
            val pad12 = (12f * density).toInt()

            fun applySheetHeight(topInset: Int, bottomInset: Int) {
                val dm = context.resources.displayMetrics
                val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                val usableH = (dm.heightPixels - topInset - bottomInset).coerceAtLeast(1)
                val contentH = (usableH * if (isLandscape) 0.88f else 0.78f).toInt()
                val totalSheetH = contentH + bottomInset

                sheet.setPadding(0, 0, 0, 0)
                filterFooter.setPadding(pad20, pad12, pad20, pad12 + bottomInset)
                sheet.layoutParams = sheet.layoutParams.apply { height = totalSheetH }
                view.layoutParams = view.layoutParams.apply { height = ViewGroup.LayoutParams.MATCH_PARENT }

                dialog.behavior.maxHeight = totalSheetH
                dialog.behavior.peekHeight = totalSheetH
                dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            }

            applySheetHeight(0, 0)
            ViewCompat.setOnApplyWindowInsetsListener(sheet) { _, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                applySheetHeight(bars.top, bars.bottom)
                insets
            }
            ViewCompat.requestApplyInsets(sheet)
        }
    }

    private fun <T> addFilterChips(
        context: Context,
        group: ChipGroup,
        items: List<T>,
        selected: MutableSet<T>,
        labelOf: (T) -> String,
        onChanged: () -> Unit
    ) {
        val density = context.resources.displayMetrics.density
        val checkedBg = ContextCompat.getColor(context, R.color.brand_violet)
        val uncheckedBg = ContextCompat.getColor(context, R.color.white)
        val checkedStroke = ContextCompat.getColor(context, R.color.brand_violet)
        val uncheckedStroke = ContextCompat.getColor(context, R.color.brand_border_soft)
        val uncheckedText = ContextCompat.getColor(context, R.color.brand_ink)

        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val bgColors = ColorStateList(states, intArrayOf(checkedBg, uncheckedBg))
        val strokeColors = ColorStateList(states, intArrayOf(checkedStroke, uncheckedStroke))
        val textColors = ColorStateList(states, intArrayOf(Color.WHITE, uncheckedText))

        group.removeAllViews()
        items.forEach { item ->
            val chip = Chip(context).apply {
                text = labelOf(item)
                isCheckable = true
                isCheckedIconVisible = false
                isChecked = item in selected
                setEnsureMinTouchTargetSize(false)
                chipBackgroundColor = bgColors
                chipStrokeColor = strokeColors
                chipStrokeWidth = 1f * density
                shapeAppearanceModel = ShapeAppearanceModel.builder()
                    .setAllCornerSizes(RelativeCornerSize(0.5f))
                    .build()
                chipMinHeight = 32f * density
                textSize = 12f
                setTextColor(textColors)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(item) else selected.remove(item)
                    onChanged()
                }
            }
            group.addView(chip)
        }
    }
}
