package com.mcpay.telephony

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.WindowManager
import kotlin.math.roundToInt

/**
 * Noir visual tokens and pure progress timing helpers for classic-View overlays
 * (InCallOverlayManager, UssdOverlayManager) and NotificationGuide accent.
 *
 * Keep purely JVM-compatible constants and functions here so unit tests can
 * verify token drift and dot progression without Android runtime mocking.
 */
object OverlayStyle {
    const val CARD_SURFACE_COLOR: Int = 0xFF141416.toInt()
    const val BORDER_COLOR: Int = 0xFF2A2A2F.toInt()
    const val SHADOW_EDGE_COLOR: Int = 0xFF34343B.toInt()
    const val LAVENDER_ACCENT: Int = 0xFFB9A7FF.toInt()
    const val TEXT_PRIMARY: Int = 0xFFFFFFFF.toInt()
    const val TEXT_MUTED: Int = 0xFF8B8B93.toInt()
    const val AMBER_HINT: Int = 0xFFFFD36B.toInt()
    const val CLOSE_BG_COLOR: Int = 0xFF232328.toInt()

    const val DOT_ACTIVE_COLOR: Int = LAVENDER_ACCENT
    const val DOT_UPCOMING_COLOR: Int = BORDER_COLOR

    const val CORNER_RADIUS_DP: Int = 6
    const val BORDER_WIDTH_DP: Int = 1
    const val PLUNK_OFFSET_DP: Int = 5
    const val LETTER_SPACING_SMALL_CAPS: Float = 0.15f
    const val OVERLAY_TOP_FRACTION: Float = 0.15f

    fun calculateOverlayTopOffsetPx(screenHeightPx: Int): Int {
        return (screenHeightPx * OVERLAY_TOP_FRACTION).toInt()
    }

    fun getScreenHeightPx(windowManager: WindowManager, context: Context): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.height()
        } else {
            context.resources.displayMetrics.heightPixels
        }
    }

    const val DOT_COUNT: Int = 5
    val STEP_DELAYS_MS: List<Long> = listOf(2_000L, 2_000L, 4_000L, 4_000L)

    /**
     * Returns the 0-based active step index for the in-call overlay at [elapsedMs].
     * Holds on the final step once all [pauseConstants] have elapsed.
     */
    fun overlayStepIndex(
        elapsedMs: Long,
        pauseConstants: List<Long> = STEP_DELAYS_MS
    ): Int {
        if (elapsedMs <= 0L || pauseConstants.isEmpty()) return 0
        var cumulative = 0L
        for ((index, pause) in pauseConstants.withIndex()) {
            cumulative += maxOf(0L, pause)
            if (elapsedMs < cumulative) {
                return index
            }
        }
        return pauseConstants.size
    }

    /**
     * Returns a list of active states (`true` = lavender active dot, `false` = muted upcoming dot)
     * for each dot in the in-call progress row at [elapsedMs].
     */
    fun overlayDotStates(
        elapsedMs: Long,
        pauseConstants: List<Long> = STEP_DELAYS_MS
    ): List<Boolean> {
        val totalDots = pauseConstants.size + 1
        val activeIndex = overlayStepIndex(elapsedMs, pauseConstants)
            .coerceIn(0, totalDots - 1)
        return List(totalDots) { index -> index <= activeIndex }
    }

    /**
     * Builds the Noir card background: #141416 face with 1dp #2A2A2F border, 6dp radius,
     * and an optional 5dp #34343B bottom plunk edge contained inside the layer bounds so
     * caller window size and position remain unchanged.
     */
    fun createCardBackground(density: Float, withPlunkEdge: Boolean = true): Drawable {
        val cornerPx = CORNER_RADIUS_DP * density
        val strokePx = maxOf(1, (BORDER_WIDTH_DP * density).roundToInt())

        val face = GradientDrawable().apply {
            setColor(CARD_SURFACE_COLOR)
            cornerRadius = cornerPx
            setStroke(strokePx, BORDER_COLOR)
        }
        if (!withPlunkEdge) return face

        val edge = GradientDrawable().apply {
            setColor(SHADOW_EDGE_COLOR)
            cornerRadius = cornerPx
        }
        val plunkPx = (PLUNK_OFFSET_DP * density).roundToInt()
        return LayerDrawable(arrayOf(edge, face)).apply {
            setLayerInset(0, 0, plunkPx, 0, 0)
            setLayerInset(1, 0, 0, 0, plunkPx)
        }
    }
}
