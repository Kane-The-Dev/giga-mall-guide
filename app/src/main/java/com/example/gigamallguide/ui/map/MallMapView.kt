package com.example.gigamallguide.ui.map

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
import com.example.gigamallguide.data.MockMallRepository
import com.example.gigamallguide.model.Booth
import kotlin.math.abs

// Single-Canvas map view with elastic pan and pinch-to-zoom.
class MallMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val viewport = MapViewport(
        worldWidth = MockMallRepository.WORLD_WIDTH,
        worldHeight = MockMallRepository.WORLD_HEIGHT
    )

    private var booths: List<Booth> = emptyList()
    private var boothPaths: List<Path> = emptyList()
    private var selectedBoothId: String? = null

    var onBoothSelected: ((Booth?) -> Unit)? = null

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

    private var snapBackAnimator: ValueAnimator? = null
    private val snapBackInterpolator = DecelerateInterpolator(2f)

    private val scaleGestureDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                cancelSnapBack()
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
                invalidate()
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        }
    )

    // Pre-allocated paints and rects reused across frames.
    private val mallFloorRect = RectF(
        0f,
        0f,
        MockMallRepository.WORLD_WIDTH,
        MockMallRepository.WORLD_HEIGHT
    )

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

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val boothFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DBEAFE")
        style = Paint.Style.FILL
    }

    private val boothBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2563EB")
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

    fun setBooths(items: List<Booth>) {
        booths = items
        // Pre-build Path per booth once so onDraw() does zero allocations.
        boothPaths = items.map { booth ->
            Path().apply {
                val pts = booth.polygon
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) {
                    lineTo(pts[i].x, pts[i].y)
                }
                close()
            }
        }
        invalidate()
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
        if (!viewport.isInitialized) return

        canvas.save()
        canvas.translate(viewport.offsetX, viewport.offsetY)
        canvas.scale(viewport.scale, viewport.scale)

        canvas.drawRect(mallFloorRect, floorFillPaint)
        drawGrid(canvas)
        canvas.drawRect(mallFloorRect, floorBorderPaint)
        drawBooths(canvas)

        canvas.restore()
    }

    private fun drawGrid(canvas: Canvas) {
        var x = GRID_STEP
        while (x < viewport.worldWidth) {
            canvas.drawLine(x, 0f, x, viewport.worldHeight, gridPaint)
            x += GRID_STEP
        }
        var y = GRID_STEP
        while (y < viewport.worldHeight) {
            canvas.drawLine(0f, y, viewport.worldWidth, y, gridPaint)
            y += GRID_STEP
        }
    }

    private fun drawBooths(canvas: Canvas) {
        val textOffsetY = -(boothLabelPaint.descent() + boothLabelPaint.ascent()) / 2f
        var selectedIndex = -1

        for (i in booths.indices) {
            val booth = booths[i]
            if (booth.id == selectedBoothId) {
                selectedIndex = i
                continue
            }
            drawSingleBooth(canvas, booth, boothPaths[i], textOffsetY, isSelected = false)
        }

        // Draw selected booth last so its highlight border sits cleanly on top.
        if (selectedIndex != -1) {
            drawSingleBooth(canvas, booths[selectedIndex], boothPaths[selectedIndex], textOffsetY, isSelected = true)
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
                cancelSnapBack()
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

    // Convert screen tap to world coordinates and run two-pass polygon hit-testing.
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
        for (i in booths.indices.reversed()) {
            if (booths[i].contains(worldX, worldY, edgeTolerance = 0f)) {
                return booths[i]
            }
        }
        // Fallback pass for taps landing directly on the outer border stroke.
        for (i in booths.indices.reversed()) {
            if (booths[i].contains(worldX, worldY, edgeTolerance = BORDER_HIT_TOLERANCE)) {
                return booths[i]
            }
        }
        return null
    }

    // Spring back smoothly to the nearest border if released while overscrolled.
    private fun snapBackToBounds() {
        val startX = viewport.offsetX
        val startY = viewport.offsetY
        val targetX = viewport.clampedOffsetX()
        val targetY = viewport.clampedOffsetY()

        if (abs(targetX - startX) < 0.5f && abs(targetY - startY) < 0.5f) return

        cancelSnapBack()
        snapBackAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SNAP_BACK_DURATION_MS
            interpolator = snapBackInterpolator
            addUpdateListener { animator ->
                val t = animator.animatedValue as Float
                val curX = startX + (targetX - startX) * t
                val curY = startY + (targetY - startY) * t
                viewport.setOffset(curX, curY)
                invalidate()
            }
            start()
        }
    }

    private fun cancelSnapBack() {
        snapBackAnimator?.cancel()
        snapBackAnimator = null
    }

    override fun onDetachedFromWindow() {
        cancelSnapBack()
        super.onDetachedFromWindow()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    companion object {
        private const val GRID_STEP = 200f
        private const val SNAP_BACK_DURATION_MS = 350L
        private const val BORDER_HIT_TOLERANCE = 3f
    }
}
