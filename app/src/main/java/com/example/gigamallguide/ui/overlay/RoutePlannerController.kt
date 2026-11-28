package com.example.gigamallguide.ui.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.gigamallguide.R
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.ui.map.BoothColors
import com.google.android.material.card.MaterialCardView
import java.util.Collections

// Manages the route planner bar above the floor dock (compact strip + drag-reorder list).
class RoutePlannerController(rootView: View) {

    private val context = rootView.context
    private val routePlannerCard: View = rootView.findViewById(R.id.routePlannerCard)
    private val routeCompactRow: View = rootView.findViewById(R.id.routeCompactRow)
    private val routeCompactContainer: LinearLayout = rootView.findViewById(R.id.routeCompactContainer)
    private val btnExpandRoute: ImageButton = rootView.findViewById(R.id.btnExpandRoute)
    private val routeExpandedPanel: View = rootView.findViewById(R.id.routeExpandedPanel)
    private val tvRouteTitle: TextView = rootView.findViewById(R.id.tvRouteTitle)
    private val btnCollapseRoute: ImageButton = rootView.findViewById(R.id.btnCollapseRoute)
    private val rvRouteStops: RecyclerView = rootView.findViewById(R.id.rvRouteStops)

    private lateinit var adapter: StopAdapter
    private lateinit var touchHelper: ItemTouchHelper
    private var onExpandChangedCallback: ((Boolean) -> Unit)? = null

    private var compactStopClickListener: ((Booth) -> Unit)? = null
    private var heightAnimator: ValueAnimator? = null
    private var lastVisible = false
    private var lastExpanded = false
    private var lastStopCount = 0
    private val animInterpolator = PathInterpolator(0.2f, 0f, 0f, 1f)

    fun setup(
        onStopClicked: (Booth) -> Unit,
        onStopRemoved: (String) -> Unit,
        onStopMoved: (Int, Int) -> Unit,
        onExpandChanged: (Boolean) -> Unit
    ) {
        onExpandChangedCallback = onExpandChanged
        compactStopClickListener = onStopClicked

        var dragFromPos = RecyclerView.NO_POSITION
        val touchCallback = object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN,
            0
        ) {
            override fun isLongPressDragEnabled(): Boolean = false

            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
                    dragFromPos = viewHolder.bindingAdapterPosition
                    viewHolder.itemView.alpha = 0.92f
                }
            }

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                val from = viewHolder.bindingAdapterPosition
                val to = target.bindingAdapterPosition
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false
                adapter.swapItems(from, to)
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                viewHolder.itemView.alpha = 1f
                val dragToPos = viewHolder.bindingAdapterPosition
                if (dragFromPos != RecyclerView.NO_POSITION &&
                    dragToPos != RecyclerView.NO_POSITION &&
                    dragFromPos != dragToPos
                ) {
                    onStopMoved(dragFromPos, dragToPos)
                }
                dragFromPos = RecyclerView.NO_POSITION
                adapter.refreshOrderBadges()
            }
        }
        touchHelper = ItemTouchHelper(touchCallback)

        adapter = StopAdapter(
            onStopClicked = { booth ->
                onExpandChangedCallback?.invoke(false)
                onStopClicked(booth)
            },
            onRemoveClicked = { booth ->
                onStopRemoved(booth.id)
            },
            onStartDrag = { holder ->
                touchHelper.startDrag(holder)
            }
        )

        rvRouteStops.layoutManager = LinearLayoutManager(context)
        rvRouteStops.adapter = adapter
        touchHelper.attachToRecyclerView(rvRouteStops)

        btnExpandRoute.setOnClickListener {
            onExpandChangedCallback?.invoke(true)
        }
        btnCollapseRoute.setOnClickListener {
            onExpandChangedCallback?.invoke(false)
        }
    }

    fun render(stops: List<Booth>, selectedBoothId: String?, expanded: Boolean, animate: Boolean = true) {
        val parentView = routePlannerCard.parent as? View
        val measureWidth = routePlannerCard.width.takeIf { it > 0 } ?: (parentView?.width ?: 0)
        val willBeVisible = stops.isNotEmpty()
        val visibilityChanged = willBeVisible != lastVisible
        val expandChanged = willBeVisible && lastVisible && expanded != lastExpanded
        val stopCountChanged = willBeVisible && expanded && stops.size != lastStopCount
        val canAnimate = animate && (parentView?.isLaidOut == true) && measureWidth > 0 &&
            (visibilityChanged || expandChanged || stopCountChanged)

        cancelActiveAnimation()

        if (!willBeVisible) {
            val startHeight = if (routePlannerCard.visibility == View.VISIBLE) routePlannerCard.height else 0
            lastVisible = false
            lastExpanded = false
            lastStopCount = 0

            if (canAnimate && startHeight > 0) {
                animateCardHeight(
                    fromHeight = startHeight,
                    toHeight = 0,
                    fadeInView = null,
                    fadeOutCard = true
                ) {
                    routePlannerCard.visibility = View.GONE
                    routePlannerCard.alpha = 1f
                }
            } else {
                routePlannerCard.visibility = View.GONE
                routePlannerCard.alpha = 1f
                routePlannerCard.layoutParams = routePlannerCard.layoutParams.apply {
                    height = ViewGroup.LayoutParams.WRAP_CONTENT
                }
            }
            return
        }

        val startHeight = if (routePlannerCard.visibility == View.VISIBLE) routePlannerCard.height else 0
        val wasHidden = !lastVisible
        lastVisible = true
        lastExpanded = expanded
        lastStopCount = stops.size

        routePlannerCard.visibility = View.VISIBLE
        routePlannerCard.alpha = 1f
        routeCompactRow.alpha = 1f
        routeExpandedPanel.alpha = 1f
        routeCompactRow.visibility = if (expanded) View.GONE else View.VISIBLE
        routeExpandedPanel.visibility = if (expanded) View.VISIBLE else View.GONE

        var needsWrapRestore = false
        if (expanded) {
            tvRouteTitle.text = context.getString(R.string.label_route_title, stops.size)
            adapter.submitList(stops)
            val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val maxRatio = if (isLandscape) 0.42f else 0.34f
            val maxH = (context.resources.displayMetrics.heightPixels * maxRatio).toInt()
            val verticalPad = (8f * context.resources.displayMetrics.density).toInt()
            val desiredH = stops.size * estimateRowHeightPx() + verticalPad
            needsWrapRestore = desiredH <= maxH
            val rvLp = rvRouteStops.layoutParams
            rvLp.height = if (canAnimate) desiredH.coerceAtMost(maxH) else {
                if (desiredH > maxH) maxH else ViewGroup.LayoutParams.WRAP_CONTENT
            }
            rvRouteStops.layoutParams = rvLp
        } else {
            renderCompactStrip(stops, selectedBoothId)
        }

        if (canAnimate) {
            val targetView = if (expanded) routeExpandedPanel else routeCompactRow
            val endHeight = measureTargetHeight(targetView, measureWidth)
            val fadeInView = when {
                wasHidden -> routePlannerCard
                expandChanged -> targetView
                else -> null
            }
            animateCardHeight(
                fromHeight = startHeight,
                toHeight = endHeight,
                fadeInView = fadeInView,
                fadeOutCard = false
            ) {
                if (expanded && needsWrapRestore) {
                    val rvLp = rvRouteStops.layoutParams
                    rvLp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    rvRouteStops.layoutParams = rvLp
                }
            }
        } else {
            routePlannerCard.layoutParams = routePlannerCard.layoutParams.apply {
                height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
        }
    }

    private fun cancelActiveAnimation() {
        heightAnimator?.cancel()
        heightAnimator = null
    }

    private fun measureTargetHeight(view: View, exactWidth: Int): Int {
        val widthSpec = View.MeasureSpec.makeMeasureSpec(exactWidth, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        view.measure(widthSpec, heightSpec)
        return view.measuredHeight
    }

    private fun animateCardHeight(
        fromHeight: Int,
        toHeight: Int,
        fadeInView: View? = null,
        fadeOutCard: Boolean = false,
        onEnd: () -> Unit
    ) {
        cancelActiveAnimation()
        routePlannerCard.layoutParams = routePlannerCard.layoutParams.apply {
            height = fromHeight
        }
        if (fadeInView != null) {
            fadeInView.alpha = 0f
        }

        val animator = ValueAnimator.ofInt(fromHeight, toHeight).apply {
            duration = 240L
            interpolator = animInterpolator
            addUpdateListener { anim ->
                val value = anim.animatedValue as Int
                val lp = routePlannerCard.layoutParams
                lp.height = value
                routePlannerCard.layoutParams = lp
                fadeInView?.alpha = anim.animatedFraction
                if (fadeOutCard) {
                    routePlannerCard.alpha = 1f - anim.animatedFraction
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (heightAnimator === animation) {
                        heightAnimator = null
                    }
                    if (!cancelled) {
                        val lp = routePlannerCard.layoutParams
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        routePlannerCard.layoutParams = lp
                        fadeInView?.alpha = 1f
                        onEnd()
                    }
                }
            })
        }
        heightAnimator = animator
        animator.start()
    }

    private fun renderCompactStrip(stops: List<Booth>, selectedBoothId: String?) {
        routeCompactContainer.removeAllViews()
        val density = context.resources.displayMetrics.density
        val arrowColor = ContextCompat.getColor(context, R.color.brand_muted)
        val inkColor = ContextCompat.getColor(context, R.color.brand_ink)
        val pillH = (30f * density).toInt()
        val padH = (9f * density).toInt()
        val arrowSize = (13f * density).toInt()
        val arrowMargin = (4f * density).toInt()

        stops.forEachIndexed { index, booth ->
            val isSelected = booth.id == selectedBoothId
            val pill = TextView(context).apply {
                text = booth.code
                gravity = Gravity.CENTER
                includeFontPadding = false
                height = pillH
                setPadding(padH, 0, padH, 0)
                textSize = 11.5f
                setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                if (isSelected) {
                    setBackgroundResource(R.drawable.bg_floor_pill_active)
                    setTextColor(Color.WHITE)
                } else {
                    val palette = BoothColors.paletteOf(booth)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 999f * density
                        setColor(palette.fill)
                        setStroke((1.2f * density).toInt().coerceAtLeast(1), palette.stroke)
                    }
                    setTextColor(inkColor)
                }
                setOnClickListener {
                    compactStopClickListener?.invoke(booth)
                }
            }
            routeCompactContainer.addView(pill)

            if (index < stops.lastIndex) {
                val arrow = ImageView(context).apply {
                    setImageResource(R.drawable.ic_arrow_right)
                    setColorFilter(arrowColor)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    layoutParams = LinearLayout.LayoutParams(arrowSize, arrowSize).apply {
                        marginStart = arrowMargin
                        marginEnd = arrowMargin
                    }
                }
                routeCompactContainer.addView(arrow)
            }
        }
    }

    private fun estimateRowHeightPx(): Int = (52f * context.resources.displayMetrics.density).toInt()

    private inner class StopAdapter(
        private val onStopClicked: (Booth) -> Unit,
        private val onRemoveClicked: (Booth) -> Unit,
        private val onStartDrag: (StopAdapter.StopViewHolder) -> Unit
    ) : RecyclerView.Adapter<StopAdapter.StopViewHolder>() {

        private val items = mutableListOf<Booth>()

        fun submitList(newItems: List<Booth>) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        fun swapItems(from: Int, to: Int) {
            if (from < to) {
                for (i in from until to) Collections.swap(items, i, i + 1)
            } else {
                for (i in from downTo to + 1) Collections.swap(items, i, i - 1)
            }
            notifyItemMoved(from, to)
        }

        fun refreshOrderBadges() {
            notifyItemRangeChanged(0, items.size)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StopViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_route_stop, parent, false)
            return StopViewHolder(view)
        }

        override fun onBindViewHolder(holder: StopViewHolder, position: Int) {
            holder.bind(items[position], position + 1)
        }

        override fun getItemCount(): Int = items.size

        @SuppressLint("ClickableViewAccessibility")
        inner class StopViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val tvOrder: TextView = itemView.findViewById(R.id.tvStopOrder)
            private val cardCode: MaterialCardView = itemView.findViewById(R.id.cardStopCode)
            private val tvCode: TextView = itemView.findViewById(R.id.tvStopCode)
            private val infoArea: View = itemView.findViewById(R.id.stopInfoClickArea)
            private val tvName: TextView = itemView.findViewById(R.id.tvStopName)
            private val tvMeta: TextView = itemView.findViewById(R.id.tvStopMeta)
            private val btnDrag: ImageButton = itemView.findViewById(R.id.btnDragStop)
            private val btnRemove: ImageButton = itemView.findViewById(R.id.btnRemoveStop)

            init {
                btnDrag.setOnTouchListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                        onStartDrag(this)
                    }
                    false
                }
            }

            fun bind(booth: Booth, order: Int) {
                tvOrder.text = order.toString()
                val palette = BoothColors.paletteOf(booth)
                cardCode.setCardBackgroundColor(palette.fill)
                cardCode.strokeColor = palette.stroke
                tvCode.text = booth.code
                tvName.text = booth.name
                tvMeta.text = "${booth.floor.code} • ${booth.zone.title}"

                infoArea.setOnClickListener { onStopClicked(booth) }
                btnRemove.setOnClickListener { onRemoveClicked(booth) }
            }
        }
    }
}
