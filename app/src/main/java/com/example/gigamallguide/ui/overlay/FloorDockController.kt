package com.example.gigamallguide.ui.overlay

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import com.example.gigamallguide.R
import com.example.gigamallguide.model.MallFloor

// Manages the canopy floor badge and bottom horizontal floor pill switcher.
class FloorDockController(rootView: View) {

    private val context = rootView.context
    private val tvCurrentFloor: TextView = rootView.findViewById(R.id.tvCurrentFloor)
    private val tvCurrentFloorSubtitle: TextView = rootView.findViewById(R.id.tvCurrentFloorSubtitle)
    private val bottomDocksContainer: View = rootView.findViewById(R.id.bottomDocksContainer)
    private val floorDockScroll: HorizontalScrollView = rootView.findViewById(R.id.floorDockScroll)
    private val floorPillsContainer: LinearLayout = rootView.findViewById(R.id.floorPillsContainer)

    private val floorPillViews = mutableListOf<TextView>()
    private var floors: List<MallFloor> = emptyList()
    private val isLandscape: Boolean
        get() = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    fun setup(floorList: List<MallFloor>, onFloorSelected: (MallFloor) -> Unit) {
        floors = floorList
        if (isLandscape) {
            val targetWidth = (context.resources.displayMetrics.widthPixels * 0.48f).toInt()
            (bottomDocksContainer.layoutParams as? CoordinatorLayout.LayoutParams)?.let { lp ->
                lp.width = targetWidth
                lp.gravity = Gravity.BOTTOM or Gravity.END
                bottomDocksContainer.layoutParams = lp
            }
        }
        val density = context.resources.displayMetrics.density
        val minW = (38f * density).toInt()
        val pillH = (34f * density).toInt()
        val padH = (10f * density).toInt()
        val gap = (2f * density).toInt()

        floorPillsContainer.removeAllViews()
        floorPillViews.clear()

        floors.forEach { floor ->
            val pill = TextView(context).apply {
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
                setOnClickListener { onFloorSelected(floor) }
            }
            floorPillsContainer.addView(pill)
            floorPillViews.add(pill)
        }
    }

    fun selectFloor(floor: MallFloor) {
        tvCurrentFloor.text = floor.code
        tvCurrentFloorSubtitle.text = subtitleOf(floor)

        val activeIndex = floors.indexOf(floor)
        val inactiveTextColor = ContextCompat.getColor(context, R.color.brand_muted)

        floorPillViews.forEachIndexed { index, pill ->
            val isActive = index == activeIndex
            pill.setBackgroundResource(
                if (isActive) R.drawable.bg_floor_pill_active else R.drawable.bg_floor_pill_inactive
            )
            pill.setTextColor(if (isActive) Color.WHITE else inactiveTextColor)
        }

        floorDockScroll.post {
            val activePill = floorPillViews.getOrNull(activeIndex) ?: return@post
            val scrollX = (activePill.left - (floorDockScroll.width - activePill.width) / 2)
                .coerceAtLeast(0)
            floorDockScroll.smoothScrollTo(scrollX, 0)
        }
    }

    fun applyInsets(marginHorizontalLeft: Int, marginHorizontalRight: Int, marginBottom: Int) {
        val lp = bottomDocksContainer.layoutParams as ViewGroup.MarginLayoutParams
        lp.marginStart = if (isLandscape) 0 else marginHorizontalLeft
        lp.marginEnd = marginHorizontalRight
        lp.bottomMargin = marginBottom
        bottomDocksContainer.requestLayout()
    }

    // Lift the bottom docks cleanly above the peeking bottom sheet in portrait (stay docked right in landscape).
    fun updatePositionForSheet(rootHeight: Int, sheetTop: Int, peekHeight: Int, systemBottomInset: Int) {
        if (rootHeight == 0) return
        if (isLandscape) {
            bottomDocksContainer.translationY = 0f
            bottomDocksContainer.alpha = 1f
            bottomDocksContainer.visibility = View.VISIBLE
            return
        }
        val density = context.resources.displayMetrics.density
        val baseMarginBottom = (16f * density).toInt() + systemBottomInset
        val sheetGap = (12f * density).toInt()
        val visibleSheetHeight = (rootHeight - sheetTop).coerceAtLeast(0)
        val safePeek = peekHeight.coerceAtLeast(1)

        val liftOffset = (visibleSheetHeight - baseMarginBottom + sheetGap)
            .coerceIn(0, safePeek + sheetGap)
        bottomDocksContainer.translationY = -liftOffset.toFloat()

        val expandRatio = if (visibleSheetHeight > safePeek) {
            ((visibleSheetHeight - safePeek) / (safePeek * 0.6f)).coerceIn(0f, 1f)
        } else {
            0f
        }
        bottomDocksContainer.alpha = 1f - expandRatio
        bottomDocksContainer.visibility = if (expandRatio >= 0.98f) View.INVISIBLE else View.VISIBLE
    }

    companion object {
        fun subtitleOf(floor: MallFloor): String = when (floor) {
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
}
