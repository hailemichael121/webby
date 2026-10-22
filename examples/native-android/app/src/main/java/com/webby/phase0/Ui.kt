package com.webby.phase0

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.core.view.WindowInsetsCompat
import kotlin.math.min
import kotlin.math.roundToInt

fun Context.dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

fun Context.dpf(value: Float): Float = value * resources.displayMetrics.density

fun View.dp(value: Float): Int = context.dp(value)

fun animationsEnabled(): Boolean = ValueAnimator.areAnimatorsEnabled()

data class WindowInsetsPx(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    val imeBottom: Int = 0,
) {
    val obstructedBottom: Int
        get() = maxOf(bottom, imeBottom)

    companion object {
        fun from(insets: WindowInsetsCompat?): WindowInsetsPx {
            if (insets == null) return WindowInsetsPx()
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout(),
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            return WindowInsetsPx(
                left = bars.left,
                top = bars.top,
                right = bars.right,
                bottom = bars.bottom,
                imeBottom = ime.bottom,
            )
        }
    }
}

/**
 * Captures only the host-provided content view. System bars and overlays are excluded by design.
 */
object HostSnapshot {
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
