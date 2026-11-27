package com.example.gigamallguide.ui.overlay

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.transition.ChangeBounds
import android.transition.Fade
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.gigamallguide.R
import com.example.gigamallguide.model.BoothCategory
import com.example.gigamallguide.ui.map.BoothColors
import com.google.android.material.card.MaterialCardView

// Manages the collapsible floating map legend card synced with BoothColors.
class LegendController(rootView: View) {

    private val context = rootView.context
    private val legendCard: View = rootView.findViewById(R.id.legendCard)
    private val legendHeader: View = rootView.findViewById(R.id.legendHeader)
    private val legendContent: View = rootView.findViewById(R.id.legendContent)
    private val legendScrollView: View = rootView.findViewById(R.id.legendScrollView)
    private val legendItemsContainer: LinearLayout = rootView.findViewById(R.id.legendItemsContainer)
    private val ivLegendChevron: ImageView = rootView.findViewById(R.id.ivLegendChevron)

    private var isExpanded = false
    private val animInterpolator = PathInterpolator(0.2f, 0f, 0f, 1f)

    fun setup(onToggleChanged: (Boolean) -> Unit) {
        populateItems()
        legendHeader.setOnClickListener {
            setExpanded(!isExpanded, animate = true)
            onToggleChanged(isExpanded)
        }
    }

    fun setExpanded(expanded: Boolean, animate: Boolean = true) {
        isExpanded = expanded
        val sceneRoot = legendCard.parent as? ViewGroup
        if (animate && legendCard.isLaidOut && sceneRoot != null) {
            TransitionManager.endTransitions(sceneRoot)
            val changeBounds = ChangeBounds().apply {
                addTarget(legendCard)
                (legendCard as? ViewGroup)?.getChildAt(0)?.let { addTarget(it) }
                addTarget(legendHeader)
                (legendHeader as? ViewGroup)?.let { header ->
                    for (i in 0 until header.childCount) addTarget(header.getChildAt(i))
                }
                addTarget(legendContent)
            }
            val fadeIn = Fade(Fade.IN).apply {
                startDelay = 50L
                duration = 190L
                addTarget(legendContent)
            }
            val fadeOut = Fade(Fade.OUT).apply {
                duration = 120L
                addTarget(legendContent)
            }
            val transition = TransitionSet().apply {
                ordering = TransitionSet.ORDERING_TOGETHER
                duration = 240L
                interpolator = animInterpolator
                addTransition(changeBounds)
                addTransition(fadeIn)
                addTransition(fadeOut)
            }
            TransitionManager.beginDelayedTransition(sceneRoot, transition)
        }

        if (expanded) {
            updateScrollHeightSynchronously()
        }
        legendContent.visibility = if (expanded) View.VISIBLE else View.GONE

        val targetRotation = if (expanded) 180f else 0f
        if (animate) {
            ivLegendChevron.animate()
                .rotation(targetRotation)
                .setDuration(240L)
                .setInterpolator(animInterpolator)
                .start()
        } else {
            ivLegendChevron.rotation = targetRotation
        }
    }

    private fun updateScrollHeightSynchronously() {
        val density = context.resources.displayMetrics.density
        val widthSpec = View.MeasureSpec.makeMeasureSpec(
            (188f * density).toInt(),
            View.MeasureSpec.EXACTLY
        )
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        legendItemsContainer.measure(widthSpec, heightSpec)
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val maxRatio = if (isLandscape) 0.55f else 0.42f
        val trimPx = (8f * density).toInt()
        val minH = (100f * density).toInt()
        val maxH = ((context.resources.displayMetrics.heightPixels * maxRatio).toInt() + trimPx)
            .coerceAtLeast(minH)
        val desiredH = legendItemsContainer.measuredHeight
        val lp = legendScrollView.layoutParams
        lp.height = if (desiredH > maxH) maxH else LinearLayout.LayoutParams.WRAP_CONTENT
        legendScrollView.layoutParams = lp
    }

    fun applyRightInset(rightMarginPx: Int) {
        val lp = legendCard.layoutParams as ViewGroup.MarginLayoutParams
        if (lp.marginEnd != rightMarginPx) {
            lp.marginEnd = rightMarginPx
            legendCard.layoutParams = lp
        }
    }

    fun updateTopMargin(topMarginPx: Int, animate: Boolean = false) {
        val lp = legendCard.layoutParams as ViewGroup.MarginLayoutParams
        if (lp.topMargin != topMarginPx) {
            val oldTop = lp.topMargin
            lp.topMargin = topMarginPx
            legendCard.layoutParams = lp
            if (animate && legendCard.isLaidOut) {
                legendCard.animate().cancel()
                legendCard.translationY += (oldTop - topMarginPx).toFloat()
                legendCard.animate()
                    .translationY(0f)
                    .setDuration(220L)
                    .setInterpolator(animInterpolator)
                    .start()
            }
        }
    }

    private fun populateItems() {
        legendItemsContainer.removeAllViews()
        val inflater = LayoutInflater.from(context)
        val density = context.resources.displayMetrics.density
        val magentaColor = ContextCompat.getColor(context, R.color.brand_magenta)
        val dividerColor = ContextCompat.getColor(context, R.color.brand_sheet_border)

        fun addSectionTitle(title: String) {
            val tv = TextView(context).apply {
                text = title
                setTextColor(magentaColor)
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (3f * density).toInt()
                }
            }
            legendItemsContainer.addView(tv)
        }

        fun addSwatchRow(
            label: String,
            fill: Int,
            stroke: Int,
            iconRes: Int? = null,
            iconTint: Int? = null,
            strokeWidthDp: Float = 1.4f
        ) {
            val row = inflater.inflate(R.layout.item_legend_entry, legendItemsContainer, false)
            val card = row.findViewById<MaterialCardView>(R.id.legendSwatchCard)
            val icon = row.findViewById<ImageView>(R.id.legendSwatchIcon)
            val text = row.findViewById<TextView>(R.id.legendItemLabel)

            card.setCardBackgroundColor(fill)
            card.strokeColor = stroke
            card.strokeWidth = (strokeWidthDp * density).toInt().coerceAtLeast(1)
            card.radius = 7f * density
            if (iconRes != null) {
                icon.setImageResource(iconRes)
                icon.imageTintList = iconTint?.let { ColorStateList.valueOf(it) }
                icon.visibility = View.VISIBLE
            }
            text.text = label
            legendItemsContainer.addView(row)
        }

        fun addDivider() {
            val divider = View(context).apply {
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
        }

        addSectionTitle(context.getString(R.string.label_legend_section_booths))
        for (category in BoothCategory.entries) {
            val palette = BoothColors.paletteOf(category)
            addSwatchRow(category.displayName, palette.fill, palette.stroke)
        }
        val cs = BoothColors.comingSoon
        addSwatchRow(context.getString(R.string.label_legend_coming_soon), cs.fill, cs.stroke)
        val mt = BoothColors.maintenance
        addSwatchRow(context.getString(R.string.label_legend_maintenance), mt.fill, mt.stroke)

        addDivider()

        addSectionTitle(context.getString(R.string.label_legend_section_states))
        addSwatchRow(
            context.getString(R.string.label_legend_selected),
            BoothColors.selectedFillColor,
            BoothColors.selectedBorderColor,
            strokeWidthDp = 2.2f
        )
        addSwatchRow(
            context.getString(R.string.label_legend_favorite),
            BoothColors.favoriteBadgeColor,
            Color.WHITE,
            R.drawable.ic_star_filled,
            iconTint = Color.WHITE
        )
        addSwatchRow(
            context.getString(R.string.label_legend_route),
            BoothColors.routeBadgeColor,
            Color.WHITE,
            R.drawable.ic_map_pin,
            iconTint = Color.WHITE
        )

        addDivider()

        addSectionTitle(context.getString(R.string.label_legend_section_facilities))
        addSwatchRow(
            context.getString(R.string.label_legend_elevator),
            BoothColors.elevatorBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_elevator
        )
        addSwatchRow(
            context.getString(R.string.label_legend_escalator),
            BoothColors.escalatorBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_escalator
        )
        addSwatchRow(
            context.getString(R.string.label_legend_toilet),
            BoothColors.toiletBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_toilet
        )
        addSwatchRow(
            context.getString(R.string.label_legend_exit),
            BoothColors.exitBadgeColor,
            Color.WHITE,
            R.drawable.ic_facility_exit
        )
    }
}
