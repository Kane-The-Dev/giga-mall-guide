package com.example.gigamallguide.ui.map

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.FloorMap
import com.example.gigamallguide.model.MallFloor
import kotlin.math.abs

// Single-Canvas map view stacking all mall floors vertically with elastic pan and zoom.
class MallMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Precomputed layout and Path cache for one floor in the vertical stack.
    private class FloorRenderBlock(
        val floor: MallFloor,
        val headerLabel: String,
        val originX: Float,
        val originY: Float,
        val width: Float,
        val height: Float,
        val localRect: RectF,
        val booths: List<Booth>,
        val boothPaths: List<Path>
    ) {
        val centerY: Float get() = originY + height / 2f
    }

    private val viewport = MapViewport()
    private var floorBlocks: List<FloorRenderBlock> = emptyList()
    private var activeFloor: MallFloor = MallFloor.L1
    private var selectedBoothId: String? = null

    var onBoothSelected: ((Booth?) -> Unit)? = null
    var onActiveFloorChanged: ((MallFloor) -> Unit)? = null

    private val touchSlopSq = ViewConfiguration.get(context).scaledTouchSlop.let { it * it }
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var downTouchX = 0f
    private var downTouchY = 0f
    private var isTapCandidate = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private var lastFocusX = 0f
    private var lastFocusY = 0f
    private var isScaling = false

    private var cameraAnimator: ValueAnimator? = null
    private var isFloorScrollAnimating = false
    private var pendingScrollTargetY: Float? = null
    private val smoothInterpolator = DecelerateInterpolator(2f)

    private val scaleGestureDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                cancelCameraAnimation()
                isScaling = true
                lastFocusX = detector.focusX
                lastFocusY = detector.focusY
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val focusX = detector.focusX
                val focusY = detector.focusY

                // Pan with the midpoint while scaling around it.
                viewport.panBy(focusX - lastFocusX, focusY - lastFocusY)
                viewport.zoomBy(detector.scaleFactor, focusX, focusY)

                lastFocusX = focusX
                lastFocusY = focusY
                syncActiveFloorFromViewport()
                invalidate()
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        }
    )

    // Pre-allocated paints reused across frames.
    private val backgroundColor = Color.parseColor("#ECEFF4")

    private val floorFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val floorBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    private val floorHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textSize = 48f
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val boothFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val boothBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    private val selectedHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#382563EB")
        style = Paint.Style.STROKE
        strokeWidth = 22f
        strokeJoin = Paint.Join.ROUND
    }

    private val selectedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1D4ED8")
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeJoin = Paint.Join.ROUND
    }

    private val boothLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        textSize = 42f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    // Stack all floors vertically from highest (L7 at top) down to lowest (B1 at bottom).
    fun setFloors(floors: List<FloorMap>, initialFloor: MallFloor = MallFloor.L1) {
        if (floors.isEmpty()) return

        val orderedTopToBottom = floors.sortedByDescending { it.floor.ordinal }
        val maxWidth = orderedTopToBottom.maxOf { it.width }
        val refHeight = orderedTopToBottom.firstOrNull { it.floor == initialFloor }?.height
            ?: orderedTopToBottom.first().height

        var cursorY = FLOOR_HEADER_SPACE
        val blocks = ArrayList<FloorRenderBlock>(orderedTopToBottom.size)
        for (i in orderedTopToBottom.indices) {
            val floorMap = orderedTopToBottom[i]
            val originX = (maxWidth - floorMap.width) / 2f
            val paths = floorMap.booths.map { buildBoothPath(it) }
            blocks.add(
                FloorRenderBlock(
                    floor = floorMap.floor,
                    headerLabel = "${floorMap.floor.code} • ${floorMap.floor.title}",
                    originX = originX,
                    originY = cursorY,
                    width = floorMap.width,
                    height = floorMap.height,
                    localRect = RectF(0f, 0f, floorMap.width, floorMap.height),
                    booths = floorMap.booths,
                    boothPaths = paths
                )
            )
            cursorY += floorMap.height + FLOOR_GAP
        }

        floorBlocks = blocks
        activeFloor = initialFloor
        val totalHeight = (cursorY - FLOOR_GAP).coerceAtLeast(refHeight)
        val initialCenterY = findBlock(initialFloor)?.centerY ?: (totalHeight / 2f)

        viewport.setWorldBounds(
            width = maxWidth,
            height = totalHeight,
            singleFloorHeight = refHeight,
            initialFocusY = initialCenterY
        )
        invalidate()
    }

    // Slide vertically by the exact floor offset while keeping current zoom and X intact.
    fun scrollToFloor(targetFloor: MallFloor, animated: Boolean = true) {
        val targetBlock = findBlock(targetFloor) ?: return
        val fromBlock = findBlock(activeFloor) ?: return

        if (!viewport.isInitialized) {
            activeFloor = targetFloor
            return
        }

        val baseOffsetY = pendingScrollTargetY ?: viewport.offsetY
        val deltaWorldY = targetBlock.originY - fromBlock.originY
        val targetOffsetY = viewport.clampOffsetY(baseOffsetY - deltaWorldY * viewport.scale)
        val targetOffsetX = viewport.clampedOffsetX()

        activeFloor = targetFloor

        if (!animated) {
            cancelCameraAnimation()
            viewport.setOffset(targetOffsetX, targetOffsetY)
            invalidate()
            return
        }

        animateCameraTo(
            targetX = targetOffsetX,
            targetY = targetOffsetY,
            durationMs = FLOOR_SCROLL_DURATION_MS,
            isFloorScroll = true
        )
    }

    fun setSelectedBoothId(boothId: String?) {
        if (selectedBoothId == boothId) return
        selectedBoothId = boothId
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val paddingPx = 48f * resources.displayMetrics.density
        viewport.onViewSizeChanged(w.toFloat(), h.toFloat(), paddingPx)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(backgroundColor)
        if (!viewport.isInitialized || floorBlocks.isEmpty()) return

        canvas.save()
        canvas.translate(viewport.offsetX, viewport.offsetY)
        canvas.scale(viewport.scale, viewport.scale)

        val visibleTopWorldY = viewport.screenToWorldY(0f) - FLOOR_GAP
        val visibleBottomWorldY = viewport.screenToWorldY(height.toFloat()) + FLOOR_GAP

        // Draw only floors intersecting the visible screen range.
        for (i in floorBlocks.indices) {
            val block = floorBlocks[i]
            if (block.originY + block.height < visibleTopWorldY || block.originY - FLOOR_HEADER_SPACE > visibleBottomWorldY) {
                continue
            }
            drawFloorBlock(canvas, block)
        }

        canvas.restore()
    }

    private fun drawFloorBlock(canvas: Canvas, block: FloorRenderBlock) {
        canvas.drawText(
            block.headerLabel,
            block.originX,
            block.originY - FLOOR_LABEL_OFFSET_Y,
            floorHeaderPaint
        )

        canvas.save()
        canvas.translate(block.originX, block.originY)

        canvas.drawRect(block.localRect, floorFillPaint)
        drawGrid(canvas, block.width, block.height)
        canvas.drawRect(block.localRect, floorBorderPaint)
        drawBooths(canvas, block)

        canvas.restore()
    }

    private fun drawGrid(canvas: Canvas, width: Float, height: Float) {
        var x = GRID_STEP
        while (x < width) {
            canvas.drawLine(x, 0f, x, height, gridPaint)
            x += GRID_STEP
        }
        var y = GRID_STEP
        while (y < height) {
            canvas.drawLine(0f, y, width, y, gridPaint)
            y += GRID_STEP
        }
    }

    private fun drawBooths(canvas: Canvas, block: FloorRenderBlock) {
        val textOffsetY = -(boothLabelPaint.descent() + boothLabelPaint.ascent()) / 2f
        val booths = block.booths
        val paths = block.boothPaths
        var selectedIndex = -1

        for (i in booths.indices) {
            val booth = booths[i]
            if (booth.id == selectedBoothId) {
                selectedIndex = i
                continue
            }
            drawSingleBooth(canvas, booth, paths[i], textOffsetY, isSelected = false)
        }

        // Draw selected booth last so its highlight border sits cleanly on top.
        if (selectedIndex != -1) {
            drawSingleBooth(canvas, booths[selectedIndex], paths[selectedIndex], textOffsetY, isSelected = true)
        }
    }

    private fun drawSingleBooth(
        canvas: Canvas,
        booth: Booth,
        path: Path,
        textOffsetY: Float,
        isSelected: Boolean
    ) {
        val palette = BoothColors.paletteOf(booth.category)
        boothFillPaint.color = palette.fill

        if (isSelected) {
            canvas.drawPath(path, selectedHaloPaint)
            canvas.drawPath(path, boothFillPaint)
            canvas.drawPath(path, selectedBorderPaint)
        } else {
            boothBorderPaint.color = palette.stroke
            canvas.drawPath(path, boothFillPaint)
            canvas.drawPath(path, boothBorderPaint)
        }

        canvas.drawText(
            booth.code,
            booth.labelPoint.x,
            booth.labelPoint.y + textOffsetY,
            boothLabelPaint
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleGestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelCameraAnimation()
                activePointerId = event.getPointerId(0)
                downTouchX = event.x
                downTouchY = event.y
                lastTouchX = event.x
                lastTouchY = event.y
                isTapCandidate = true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                isTapCandidate = false
            }

            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = event.findPointerIndex(activePointerId)
                if (pointerIndex != -1) {
                    val x = event.getX(pointerIndex)
                    val y = event.getY(pointerIndex)

                    if (isTapCandidate) {
                        val movedX = x - downTouchX
                        val movedY = y - downTouchY
                        if (movedX * movedX + movedY * movedY > touchSlopSq) {
                            isTapCandidate = false
                            lastTouchX = x
                            lastTouchY = y
                        }
                    }

                    if (!isTapCandidate && !scaleGestureDetector.isInProgress && !isScaling) {
                        viewport.panBy(x - lastTouchX, y - lastTouchY)
                        syncActiveFloorFromViewport()
                        invalidate()
                        lastTouchX = x
                        lastTouchY = y
                    } else if (scaleGestureDetector.isInProgress || isScaling) {
                        lastTouchX = x
                        lastTouchY = y
                    }
                }
            }

            MotionEvent.ACTION_POINTER_UP -> {
                // Switch active pointer to the remaining finger to avoid a jump.
                val liftedIndex = event.actionIndex
                val liftedId = event.getPointerId(liftedIndex)
                if (liftedId == activePointerId) {
                    val remainingIndex = if (liftedIndex == 0) 1 else 0
                    activePointerId = event.getPointerId(remainingIndex)
                    lastTouchX = event.getX(remainingIndex)
                    lastTouchY = event.getY(remainingIndex)
                } else {
                    val currentIndex = event.findPointerIndex(activePointerId)
                    if (currentIndex != -1) {
                        lastTouchX = event.getX(currentIndex)
                        lastTouchY = event.getY(currentIndex)
                    }
                }
            }

            MotionEvent.ACTION_UP -> {
                if (isTapCandidate) {
                    handleTap(event.x, event.y)
                }
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isScaling = false
                isTapCandidate = false
                snapBackToBounds()
                performClick()
            }

            MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isScaling = false
                isTapCandidate = false
                snapBackToBounds()
            }
        }
        return true
    }

    // Convert screen tap to world coordinates, locate the tapped floor, then hit-test its booths.
    private fun handleTap(screenX: Float, screenY: Float) {
        if (!viewport.isInitialized) return
        val worldX = viewport.screenToWorldX(screenX)
        val worldY = viewport.screenToWorldY(screenY)

        val tappedBooth = findBoothAt(worldX, worldY)
        val nextSelection = if (tappedBooth != null && tappedBooth.id == selectedBoothId) null else tappedBooth

        selectedBoothId = nextSelection?.id
        invalidate()
        onBoothSelected?.invoke(nextSelection)
    }

    private fun findBoothAt(worldX: Float, worldY: Float): Booth? {
        for (b in floorBlocks.indices) {
            val block = floorBlocks[b]
            if (worldY < block.originY - BORDER_HIT_TOLERANCE ||
                worldY > block.originY + block.height + BORDER_HIT_TOLERANCE ||
                worldX < block.originX - BORDER_HIT_TOLERANCE ||
                worldX > block.originX + block.width + BORDER_HIT_TOLERANCE
            ) {
                continue
            }

            val localX = worldX - block.originX
            val localY = worldY - block.originY
            val booths = block.booths

            for (i in booths.indices.reversed()) {
                if (booths[i].contains(localX, localY, edgeTolerance = 0f)) {
                    return booths[i]
                }
            }
            for (i in booths.indices.reversed()) {
                if (booths[i].contains(localX, localY, edgeTolerance = BORDER_HIT_TOLERANCE)) {
                    return booths[i]
                }
            }
        }
        return null
    }

    // Detect whichever floor is closest to the vertical center of the screen while panning.
    private fun syncActiveFloorFromViewport() {
        if (isFloorScrollAnimating || floorBlocks.isEmpty() || !viewport.isInitialized) return
        val centerWorldY = viewport.screenToWorldY(height / 2f)

        var closestBlock = floorBlocks[0]
        var minDist = abs(centerWorldY - closestBlock.centerY)
        for (i in 1 until floorBlocks.size) {
            val dist = abs(centerWorldY - floorBlocks[i].centerY)
            if (dist < minDist) {
                minDist = dist
                closestBlock = floorBlocks[i]
            }
        }

        if (closestBlock.floor != activeFloor) {
            activeFloor = closestBlock.floor
            onActiveFloorChanged?.invoke(activeFloor)
        }
    }

    // Spring back smoothly to the nearest border if released while overscrolled.
    private fun snapBackToBounds() {
        val targetX = viewport.clampedOffsetX()
        val targetY = viewport.clampedOffsetY()
        if (abs(targetX - viewport.offsetX) < 0.5f && abs(targetY - viewport.offsetY) < 0.5f) return

        animateCameraTo(
            targetX = targetX,
            targetY = targetY,
            durationMs = SNAP_BACK_DURATION_MS,
            isFloorScroll = false
        )
    }

    private fun animateCameraTo(
        targetX: Float,
        targetY: Float,
        durationMs: Long,
        isFloorScroll: Boolean
    ) {
        val startX = viewport.offsetX
        val startY = viewport.offsetY

        cancelCameraAnimation()
        isFloorScrollAnimating = isFloorScroll
        pendingScrollTargetY = if (isFloorScroll) targetY else null

        cameraAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = smoothInterpolator
            addUpdateListener { animator ->
                val t = animator.animatedValue as Float
                val curX = startX + (targetX - startX) * t
                val curY = startY + (targetY - startY) * t
                viewport.setOffset(curX, curY)
                if (!isFloorScrollAnimating) {
                    syncActiveFloorFromViewport()
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    isFloorScrollAnimating = false
                    pendingScrollTargetY = null
                }

                override fun onAnimationCancel(animation: Animator) {
                    isFloorScrollAnimating = false
                    pendingScrollTargetY = null
                }
            })
            start()
        }
    }

    private fun cancelCameraAnimation() {
        cameraAnimator?.cancel()
        cameraAnimator = null
        isFloorScrollAnimating = false
        pendingScrollTargetY = null
    }

    private fun buildBoothPath(booth: Booth): Path {
        return Path().apply {
            val pts = booth.polygon
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                lineTo(pts[i].x, pts[i].y)
            }
            close()
        }
    }

    private fun findBlock(floor: MallFloor): FloorRenderBlock? {
        for (i in floorBlocks.indices) {
            if (floorBlocks[i].floor == floor) return floorBlocks[i]
        }
        return null
    }

    override fun onDetachedFromWindow() {
        cancelCameraAnimation()
        super.onDetachedFromWindow()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    companion object {
        private const val GRID_STEP = 200f
        private const val FLOOR_HEADER_SPACE = 80f
        private const val FLOOR_GAP = 260f
        private const val FLOOR_LABEL_OFFSET_Y = 24f
        private const val SNAP_BACK_DURATION_MS = 350L
        private const val FLOOR_SCROLL_DURATION_MS = 380L
        private const val BORDER_HIT_TOLERANCE = 3f
    }
}
