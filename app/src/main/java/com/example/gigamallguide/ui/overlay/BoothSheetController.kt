package com.example.gigamallguide.ui.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import com.example.gigamallguide.R
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.BoothStatus
import com.example.gigamallguide.ui.map.BoothColors
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.shape.RelativeCornerSize
import com.google.android.material.shape.ShapeAppearanceModel

// Manages the expandable booth detail bottom sheet and favorite star toggle.
class BoothSheetController(rootView: View) {

    private val context = rootView.context
    private val boothBottomSheet: View = rootView.findViewById(R.id.boothBottomSheet)
    private val sheetHeader: View = rootView.findViewById(R.id.sheetHeader)
    private val sheetScrollView: View = rootView.findViewById(R.id.sheetScrollView)
    private val cardBoothCode: MaterialCardView = rootView.findViewById(R.id.cardBoothCode)
    private val tvBoothCode: TextView = rootView.findViewById(R.id.tvBoothCode)
    private val tvBoothName: TextView = rootView.findViewById(R.id.tvBoothName)
    private val tvBoothSummaryMeta: TextView = rootView.findViewById(R.id.tvBoothSummaryMeta)
    private val cardStatusTile: MaterialCardView = rootView.findViewById(R.id.cardStatusTile)
    private val ivStatusTileIcon: ImageView = rootView.findViewById(R.id.ivStatusTileIcon)
    private val tvBoothStatus: TextView = rootView.findViewById(R.id.tvBoothStatus)
    private val tvExpandHint: TextView = rootView.findViewById(R.id.tvExpandHint)
    private val tvBoothLocation: TextView = rootView.findViewById(R.id.tvBoothLocation)
    private val tvBoothHours: TextView = rootView.findViewById(R.id.tvBoothHours)
    private val tvBoothDescription: TextView = rootView.findViewById(R.id.tvBoothDescription)
    private val chipGroupKeywords: ChipGroup = rootView.findViewById(R.id.chipGroupKeywords)
    private val btnFavoriteBooth: ImageButton = rootView.findViewById(R.id.btnFavoriteBooth)
    private val btnCloseSheet: ImageButton = rootView.findViewById(R.id.btnCloseSheet)
    private val btnAddToRoute: View = rootView.findViewById(R.id.btnAddToRoute)
    private val ivRouteBtnIcon: ImageView = rootView.findViewById(R.id.ivRouteBtnIcon)
    private val tvRouteBtnLabel: TextView = rootView.findViewById(R.id.tvRouteBtnLabel)
    private val behavior: BottomSheetBehavior<View> = BottomSheetBehavior.from(boothBottomSheet)

    private var isTitleExpanded = false
    private val isLandscape: Boolean
        get() = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val peekHeight: Int get() = behavior.peekHeight
    val sheetTop: Int get() = boothBottomSheet.top

    fun setup(
        onHidden: () -> Unit,
        onCloseClicked: () -> Unit,
        onFavoriteClicked: () -> Unit,
        onRouteClicked: () -> Unit,
        onExpandChanged: (Boolean) -> Unit,
        onSlide: () -> Unit
    ) {
        val dm = context.resources.displayMetrics
        behavior.isHideable = true
        behavior.state = BottomSheetBehavior.STATE_HIDDEN
        behavior.maxHeight = if (isLandscape) {
            (dm.heightPixels * 0.78f).toInt()
        } else {
            (dm.heightPixels * 0.62f).toInt()
        }

        if (isLandscape) {
            val targetWidth = minOf(dm.heightPixels, (dm.widthPixels * 0.48f).toInt())
            (boothBottomSheet.layoutParams as? CoordinatorLayout.LayoutParams)?.let { lp ->
                lp.width = targetWidth
                lp.gravity = Gravity.START
                boothBottomSheet.layoutParams = lp
            }
        }

        sheetHeader.setOnClickListener {
            behavior.state = if (behavior.state == BottomSheetBehavior.STATE_EXPANDED) {
                BottomSheetBehavior.STATE_COLLAPSED
            } else {
                BottomSheetBehavior.STATE_EXPANDED
            }
        }

        btnFavoriteBooth.setOnClickListener { onFavoriteClicked() }
        btnCloseSheet.setOnClickListener { onCloseClicked() }
        btnAddToRoute.setOnClickListener { onRouteClicked() }

        behavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
            override fun onStateChanged(bottomSheet: View, newState: Int) {
                when (newState) {
                    BottomSheetBehavior.STATE_HIDDEN -> {
                        updateHeaderExpansion(false)
                        onExpandChanged(false)
                        onHidden()
                    }
                    BottomSheetBehavior.STATE_EXPANDED -> {
                        updateHeaderExpansion(true)
                        onExpandChanged(true)
                    }
                    BottomSheetBehavior.STATE_COLLAPSED -> {
                        updateHeaderExpansion(false)
                        onExpandChanged(false)
                    }
                }
                onSlide()
            }

            override fun onSlide(bottomSheet: View, slideOffset: Float) {
                if (slideOffset >= 0.35f) {
                    updateHeaderExpansion(true)
                } else if (slideOffset <= 0.15f) {
                    updateHeaderExpansion(false)
                }
                onSlide()
            }
        })
    }

    fun showBooth(
        booth: Booth,
        isFavorite: Boolean,
        inRoute: Boolean = false,
        expanded: Boolean = false
    ) {
        updateFavoriteState(isFavorite)
        updateRouteState(inRoute)
        val palette = BoothColors.paletteOf(booth)
        cardBoothCode.setCardBackgroundColor(palette.fill)
        cardBoothCode.strokeColor = palette.stroke
        tvBoothCode.text = booth.code
        tvBoothName.text = booth.name
        tvBoothSummaryMeta.text = "${booth.category.displayName} / ${booth.zone.title}"

        tvBoothLocation.text = "${booth.floor.code}, ${booth.zone.title}"
        tvBoothHours.text = booth.openingHours
        tvBoothDescription.text = booth.description

        val (tileBg, tileAccent) = statusColorsOf(context, booth.status)
        cardStatusTile.setCardBackgroundColor(tileBg)
        ivStatusTileIcon.imageTintList = ColorStateList.valueOf(tileAccent)
        tvBoothStatus.text = booth.status.displayName
        tvBoothStatus.setTextColor(tileAccent)

        bindKeywordChips(booth.keywords)

        val targetState = if (expanded) BottomSheetBehavior.STATE_EXPANDED else BottomSheetBehavior.STATE_COLLAPSED
        if (behavior.state != targetState) {
            behavior.state = targetState
        }
        updateHeaderExpansion(expanded)
    }

    fun updateFavoriteState(isFavorite: Boolean) {
        btnFavoriteBooth.setBackgroundResource(
            if (isFavorite) R.drawable.bg_star_active else R.drawable.bg_filter_pill
        )
        btnFavoriteBooth.setImageResource(
            if (isFavorite) R.drawable.ic_star_filled else R.drawable.ic_star
        )
        btnFavoriteBooth.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                context,
                if (isFavorite) R.color.tile_amber_icon else R.color.brand_plum_mid
            )
        )
        btnFavoriteBooth.isSelected = isFavorite
    }

    fun updateRouteState(inRoute: Boolean) {
        btnAddToRoute.setBackgroundResource(
            if (inRoute) R.drawable.bg_filter_reset_btn else R.drawable.bg_btn_route
        )
        val contentColor = ContextCompat.getColor(
            context,
            if (inRoute) R.color.brand_plum_mid else R.color.white
        )
        ivRouteBtnIcon.imageTintList = ColorStateList.valueOf(contentColor)
        tvRouteBtnLabel.setTextColor(contentColor)
        tvRouteBtnLabel.text = context.getString(
            if (inRoute) R.string.action_remove_from_route else R.string.action_add_to_route
        )
    }

    fun hide() {
        if (behavior.state != BottomSheetBehavior.STATE_HIDDEN) {
            behavior.state = BottomSheetBehavior.STATE_HIDDEN
        }
    }

    fun applyInsets(leftInset: Int, rightInset: Int, bottomInset: Int) {
        val density = context.resources.displayMetrics.density
        val pad18 = (18f * density).toInt()
        val pad10 = (10f * density).toInt()
        val pad12 = (12f * density).toInt()
        val pad2 = (2f * density).toInt()
        val pad22 = (22f * density).toInt()
        val basePeekHeight = ((if (isLandscape) 104f else 114f) * density).toInt()

        if (isLandscape) {
            (boothBottomSheet.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.marginStart = leftInset
                boothBottomSheet.layoutParams = lp
            }
            sheetHeader.setPadding(pad18, pad10, pad18, pad12)
            sheetScrollView.setPadding(pad18, pad2, pad18, pad22 + bottomInset)
        } else {
            sheetHeader.setPadding(pad18 + leftInset, pad10, pad18 + rightInset, pad12)
            sheetScrollView.setPadding(pad18 + leftInset, pad2, pad18 + rightInset, pad22 + bottomInset)
        }
        behavior.peekHeight = basePeekHeight + bottomInset
    }

    private fun updateHeaderExpansion(expanded: Boolean) {
        if (isTitleExpanded == expanded) return
        isTitleExpanded = expanded
        tvBoothName.maxLines = if (expanded) Int.MAX_VALUE else 1
        tvBoothName.ellipsize = if (expanded) null else TextUtils.TruncateAt.END
        tvExpandHint.visibility = if (expanded) View.GONE else View.VISIBLE
    }

    private fun bindKeywordChips(keywords: List<String>) {
        chipGroupKeywords.removeAllViews()
        if (keywords.isEmpty()) {
            chipGroupKeywords.visibility = View.GONE
            return
        }

        val density = context.resources.displayMetrics.density
        val strokeColor = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.brand_chip_stroke))
        val bgColor = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.white))
        val textColor = ContextCompat.getColor(context, R.color.brand_violet)

        chipGroupKeywords.visibility = View.VISIBLE
        keywords.take(6).forEach { keyword ->
            val chip = Chip(context).apply {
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

    companion object {
        fun statusColorsOf(context: Context, status: BoothStatus): Pair<Int, Int> = when (status) {
            BoothStatus.OPEN -> Pair(
                ContextCompat.getColor(context, R.color.tile_green_bg),
                ContextCompat.getColor(context, R.color.tile_green_icon)
            )
            BoothStatus.COMING_SOON -> Pair(
                ContextCompat.getColor(context, R.color.tile_amber_bg),
                ContextCompat.getColor(context, R.color.tile_amber_icon)
            )
            BoothStatus.MAINTENANCE -> Pair(
                ContextCompat.getColor(context, R.color.tile_red_bg),
                ContextCompat.getColor(context, R.color.tile_red_icon)
            )
        }
    }
}
