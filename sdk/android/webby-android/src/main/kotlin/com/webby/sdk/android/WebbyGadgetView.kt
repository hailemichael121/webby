package com.webby.sdk.android

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.DecelerateInterpolator
import com.webby.sdk.config.GadgetConfig
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Host representation rendered as a still snapshot. It is not a live resized host.
 *
 * The parked view is clipped by the window except for the visible edge. Dragging can pull it
 * fully into the window, and release snaps it back to a supported right-hand corner.
 */
internal class WebbyGadgetView(context: Context) : View(context) {

    enum class Corner {
        TOP_RIGHT,
        BOTTOM_RIGHT,
    }

    interface Listener {
        fun onDragStarted()
        fun onDragEnded(corner: Corner)
        fun onShowHostRequested()
    }

    var listener: Listener? = null

    var corner: Corner = Corner.BOTTOM_RIGHT
        private set

    val isDragging: Boolean
        get() = dragging

    private val density = resources.displayMetrics.density
    private val radiusPx = 24f * density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val moveAction = AccessibilityNodeInfo.AccessibilityAction(
        R.id.webby_action_move_corner,
        context.getString(R.string.gadget_action_move),
    )

    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(24, 0, 0, 0)
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(86, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = max(1f, density)
    }
    private val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallbackAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.webby_accent)
    }
    private val fallbackTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.webby_text)
        textSize = 16f * density
        typeface = android.graphics.Typeface.create(
            "sans-serif-medium",
            android.graphics.Typeface.NORMAL,
        )
    }
    private val grabberBackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(148, 0, 0, 0)
        style = Paint.Style.FILL
    }
    private val grabberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.webby_accent)
        style = Paint.Style.FILL
    }

    private var snapshot: Bitmap? = null
    private var insets = WebbyWindowInsets()
    internal var visibleFraction = 0.10f
        private set
    internal var dragEnabled = true
        private set
    internal var tiltDegrees = 4f
        private set
    private var topClearancePx = 0f
    private var fallbackShader: Shader? = null

    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0f
    private var startY = 0f
    private var dragging = false
    private var velocityTracker: VelocityTracker? = null
    private var snapAnimator: ValueAnimator? = null

    init {
        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        elevation = 18f * density
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: android.graphics.Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
            }
        }
        clipToOutline = true
        updateContentDescription()
    }

    fun configure(config: GadgetConfig) {
        visibleFraction = config.visiblePortion.toFloat().coerceIn(0.05f, 0.3f)
        dragEnabled = config.draggable
        tiltDegrees = config.tiltDegrees.toFloat().coerceIn(0f, 12f)
        if (visibility == VISIBLE && !dragging && isAttachedToWindow) {
            park(corner, animate = false)
        }
    }

    fun presentSnapshot(bitmap: Bitmap?, targetCorner: Corner, animate: Boolean) {
        if (snapshot !== bitmap) {
            snapshot?.recycle()
            snapshot = bitmap
        }
        corner = targetCorner
        visibility = VISIBLE
        alpha = if (animate) 0f else 1f
        updateContentDescription()
        post {
            if (visibility != VISIBLE) return@post
            park(targetCorner, animate = false)
            if (animate) {
                animate()
                    .alpha(1f)
                    .setDuration(180L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
            invalidate()
        }
    }

    fun updateInsets(newInsets: WebbyWindowInsets) {
        insets = newInsets
        if (visibility == VISIBLE && !dragging && isAttachedToWindow) {
            park(corner, animate = false)
        }
    }

    fun setTopClearance(pixels: Int) {
        val next = pixels.toFloat()
        if (topClearancePx == next) return
        topClearancePx = next
        if (visibility == VISIBLE && !dragging && isAttachedToWindow) {
            park(corner, animate = false)
        }
    }

    fun park(targetCorner: Corner, animate: Boolean) {
        val parentView = parent as? View ?: return
        if (parentView.width <= 0 || parentView.height <= 0 || width <= 0 || height <= 0) return
        corner = targetCorner
        val targetX = parkedX(parentView.width)
        val targetY = parkedY(targetCorner, parentView.height)
        val targetRotation = restRotation(targetCorner)
        updateContentDescription()
        cancelSnap()

        if (!animate || !animationsEnabled()) {
            x = targetX
            y = targetY
            rotation = targetRotation
            return
        }

        val fromX = x
        val fromY = y
        val fromRotation = rotation
        snapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val fraction = animator.animatedFraction
                x = lerp(fromX, targetX, fraction)
                y = lerp(fromY, targetY, fraction)
                rotation = lerp(fromRotation, targetRotation, fraction)
            }
            start()
        }
    }

    fun clearSnapshot() {
        snapshot?.recycle()
        snapshot = null
        invalidate()
    }

    fun hideImmediately() {
        cancelSnap()
        animate().cancel()
        visibility = GONE
        alpha = 1f
        scaleX = 1f
        scaleY = 1f
        dragging = false
        velocityTracker?.recycle()
        velocityTracker = null
    }

    fun cancelMotion() {
        cancelSnap()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val parentWidth = MeasureSpec.getSize(widthMeasureSpec)
        val parentHeight = MeasureSpec.getSize(heightMeasureSpec)
        val desiredWidth = min(parentWidth * 0.64f, 300f * density)
            .coerceAtLeast(180f * density)
            .roundToInt()
        val desiredHeight = min(parentHeight * 0.52f, 460f * density)
            .coerceAtLeast(180f * density)
            .roundToInt()
        setMeasuredDimension(
            resolveSize(desiredWidth, widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec),
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fallbackShader = LinearGradient(
            0f,
            0f,
            w.toFloat(),
            h.toFloat(),
            intArrayOf(
                context.getColor(R.color.webby_surface_raised),
                context.getColor(R.color.webby_surface_soft),
            ),
            null,
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())

        val bitmap = snapshot
        if (bitmap != null && !bitmap.isRecycled) {
            drawCenterCrop(canvas, bitmap, rect)
        } else {
            drawFallback(canvas, rect)
        }

        canvas.drawRect(rect, scrimPaint)
        canvas.drawRoundRect(rect, radiusPx, radiusPx, borderPaint)
        drawGrabber(canvas)
    }

    private fun drawCenterCrop(canvas: Canvas, bitmap: Bitmap, dst: RectF) {
        val scale = max(dst.width() / bitmap.width, dst.height() / bitmap.height)
        val sourceWidth = min(bitmap.width.toFloat(), dst.width() / scale)
        val sourceHeight = min(bitmap.height.toFloat(), dst.height() / scale)
        val left = (bitmap.width - sourceWidth) / 2f
        val top = (bitmap.height - sourceHeight) / 2f
        val src = Rect(
            left.roundToInt(),
            top.roundToInt(),
            (left + sourceWidth).roundToInt(),
            (top + sourceHeight).roundToInt(),
        )
        canvas.drawBitmap(bitmap, src, dst, imagePaint)
    }

    private fun drawFallback(canvas: Canvas, rect: RectF) {
        fallbackPaint.shader = fallbackShader
        canvas.drawRect(rect, fallbackPaint)
        fallbackPaint.shader = null
        val left = 22f * density
        var top = 34f * density
        canvas.drawRoundRect(
            left,
            top,
            left + 64f * density,
            40f * density,
            20f * density,
            20f * density,
            fallbackAccentPaint,
        )
        top += 34f * density
        repeat(3) { index ->
            canvas.drawRoundRect(
                left,
                top + index * 42f * density,
                width - 22f * density,
                top + index * 42f * density + 26f * density,
                8f * density,
                8f * density,
                fallbackPaint.apply { color = Color.argb(32, 255, 255, 255) },
            )
        }
        fallbackPaint.color = Color.TRANSPARENT
        canvas.drawText(context.getString(R.string.webby_gadget_title), left, height - 26f * density, fallbackTextPaint)
    }

    private fun drawGrabber(canvas: Canvas) {
        val centerY = height / 2f
        val back = RectF(
            7f * density,
            centerY - 31f * density,
            21f * density,
            centerY + 31f * density,
        )
        canvas.drawRoundRect(back, 7f * density, 7f * density, grabberBackPaint)
        val grip = RectF(
            12.5f * density,
            centerY - 15f * density,
            15.5f * density,
            centerY + 15f * density,
        )
        canvas.drawRoundRect(grip, 1.5f * density, 1.5f * density, grabberPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || visibility != VISIBLE) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelSnap()
                animate().cancel()
                alpha = 1f
                downRawX = event.rawX
                downRawY = event.rawY
                startX = x
                startY = y
                dragging = false
                isPressed = true
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().also { it.addMovement(event) }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                if (!dragEnabled) return true
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!dragging && hypot(dx, dy) > touchSlop) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    rotation = 0f
                    elevation = 28f * density
                    listener?.onDragStarted()
                }
                if (dragging) {
                    applyDragPosition(event.rawX, event.rawY)
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                velocityTracker?.addMovement(event)
                isPressed = false
                if (dragging) {
                    applyDragPosition(event.rawX, event.rawY)
                    finishDrag()
                } else {
                    performClick()
                    velocityTracker?.recycle()
                    velocityTracker = null
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                isPressed = false
                if (dragging) {
                    finishDrag()
                } else {
                    velocityTracker?.recycle()
                    velocityTracker = null
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun applyDragPosition(rawX: Float, rawY: Float) {
        val parentView = parent as? View ?: return
        val margin = 12f * density
        val minX = insets.left + margin
        val maxX = parkedX(parentView.width)
        val minY = max(insets.top + margin, topClearancePx)
        val maxY = parentView.height - insets.bottom - margin - height
        x = (startX + rawX - downRawX).coerceIn(minX, max(maxX, minX))
        y = (startY + rawY - downRawY).coerceIn(minY, max(maxY, minY))
        invalidate()
    }

    private fun finishDrag() {
        parent?.requestDisallowInterceptTouchEvent(false)
        velocityTracker?.computeCurrentVelocity(1000, 6000f * density)
        val velocityY = velocityTracker?.yVelocity ?: 0f
        velocityTracker?.recycle()
        velocityTracker = null
        dragging = false
        elevation = 18f * density

        val parentView = parent as? View
        val midpoint = (parentView?.height ?: height) / 2f
        val targetCorner = when {
            velocityY < -600f -> Corner.TOP_RIGHT
            velocityY > 600f -> Corner.BOTTOM_RIGHT
            y + height / 2f < midpoint -> Corner.TOP_RIGHT
            else -> Corner.BOTTOM_RIGHT
        }
        listener?.onDragEnded(targetCorner)
        park(targetCorner, animate = true)
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (!dragging) {
            listener?.onShowHostRequested()
        }
        return true
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (dragEnabled) info.addAction(moveAction)
        info.isClickable = true
        info.contentDescription = contentDescription

        val parentView = parent as? View
        if (parentView != null && isAttachedToWindow) {
            val viewLocation = IntArray(2)
            val parentLocation = IntArray(2)
            getLocationOnScreen(viewLocation)
            parentView.getLocationOnScreen(parentLocation)
            val visibleLeft = max(viewLocation[0], parentLocation[0])
            val visibleRight = min(
                viewLocation[0] + width,
                parentLocation[0] + parentView.width,
            )
            if (visibleRight > visibleLeft) {
                info.setBoundsInScreen(
                    Rect(
                        visibleLeft,
                        viewLocation[1],
                        visibleRight,
                        viewLocation[1] + height,
                    ),
                )
            }
        }
    }

    override fun performAccessibilityAction(action: Int, arguments: android.os.Bundle?): Boolean {
        if (action == R.id.webby_action_move_corner) {
            if (!dragEnabled) return false
            val target = if (corner == Corner.BOTTOM_RIGHT) Corner.TOP_RIGHT else Corner.BOTTOM_RIGHT
            park(target, animate = true)
            return true
        }
        return super.performAccessibilityAction(action, arguments)
    }

    private fun updateContentDescription() {
        val cornerName = context.getString(
            if (corner == Corner.TOP_RIGHT) R.string.gadget_corner_top else R.string.gadget_corner_bottom,
        )
        contentDescription = context.getString(R.string.gadget_description_format, cornerName)
    }

    private fun parkedX(parentWidth: Int): Float {
        val visibleWidth = max(parentWidth * visibleFraction, 48f * density)
        return parentWidth - min(visibleWidth, width.toFloat())
    }

    private fun parkedY(targetCorner: Corner, parentHeight: Int): Float {
        val margin = 16f * density
        return if (targetCorner == Corner.BOTTOM_RIGHT) {
            (parentHeight - insets.bottom - margin - height)
                .coerceAtLeast(max(insets.top + margin, topClearancePx))
        } else {
            max(insets.top + margin, topClearancePx)
        }
    }

    private fun restRotation(targetCorner: Corner): Float {
        return if (targetCorner == Corner.BOTTOM_RIGHT) -tiltDegrees else tiltDegrees
    }

    private fun cancelSnap() {
        snapAnimator?.cancel()
        snapAnimator = null
    }

    override fun onDetachedFromWindow() {
        cancelSnap()
        velocityTracker?.recycle()
        velocityTracker = null
        super.onDetachedFromWindow()
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float {
        return start + (end - start) * fraction
    }

}
