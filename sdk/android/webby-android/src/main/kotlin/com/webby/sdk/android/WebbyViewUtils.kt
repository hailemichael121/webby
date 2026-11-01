package com.webby.sdk.android

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import kotlin.math.min
import kotlin.math.roundToInt

internal fun Context.dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

internal fun Context.dpf(value: Float): Float = value * resources.displayMetrics.density

internal fun View.dp(value: Float): Int = context.dp(value)

internal fun animationsEnabled(): Boolean = ValueAnimator.areAnimatorsEnabled()

/**
 * Captures only the host-provided content view. System bars and overlays are excluded by design.
 */
internal object WebbyHostSnapshotCapture {
    private const val MAX_CAPTURE_WIDTH_PX = 840

    fun capture(view: View): Bitmap? {
        if (view.width <= 0 || view.height <= 0) return null
        val scale = min(1f, MAX_CAPTURE_WIDTH_PX.toFloat() / view.width.toFloat())
        val width = (view.width * scale).roundToInt().coerceAtLeast(1)
        val height = (view.height * scale).roundToInt().coerceAtLeast(1)
        return try {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                val canvas = Canvas(bitmap)
                canvas.scale(scale, scale)
                view.draw(canvas)
            }
        } catch (_: RuntimeException) {
            null
        }
    }
}
