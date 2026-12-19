package com.mcpay.telephony

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.FontRes
import androidx.core.content.res.ResourcesCompat
import com.mcpay.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * InCallOverlayManager:
 * Renders a large Noir card (~55% of screen height from top, leaving bottom 40-45% free for End-call button).
 * Built with classic Android Views and WindowManager (TYPE_APPLICATION_OVERLAY).
 * Non-touchable (FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE).
 * Surface #141416, 1dp #2A2A2F border, 6dp corners, #34343B plunk edge.
 *
 * Layout inside (top to bottom):
 * 1. "MC ’pay" small-caps wordmark + live status line in lavender (#B9A7FF)
 * 2. Five lavender/muted progress dots
 * 3. Big heading in Instrument Serif (28sp): "Next, you'll get a call from the bank"
 * 4. Three numbered steps in Sora (20sp):
 *    "1. Answer the call"
 *    "2. Press 1 to confirm the payment"
 *    "3. Enter your UPI PIN on the dial pad"
 * 5. Small amber hint/warning at bottom: "Don't press anything now. Hang up only if the voice menu doesn't match."
 *
 * Shown ONLY during Call 1. Disappears when Call 1 ends. No overlay on callback.
 */
class InCallOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: View? = null
    private var animationJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    // Progress dot views
    private val dotViews = ArrayList<View>(5)

    // Step labels
    private val stepLabels = listOf(
        "Dialing...",
        "Choosing transfer...",
        "Entering mobile number...",
        "Entering amount...",
        "Confirming with bank..."
    )
    private var statusTextView: TextView? = null

    fun showOverlay(
        instructionText: String = "Press the green call button. When that call ends, the bank calls you back: press 1, then type your UPI PIN. Come back here and confirm.",
        onDismissOnly: () -> Unit = { removeOverlay() },
        onCancelPayment: () -> Unit = {},
    ) {
        if (!Settings.canDrawOverlays(context)) {
            return
        }
        if (overlayView != null) return

        try {
            val root = createOverlayView(instructionText, onDismissOnly, onCancelPayment)

            // Height is ~55% of the screen height, top edge at 15% of screen height
            val screenHeight = OverlayStyle.getScreenHeightPx(windowManager, context)
            val overlayHeight = (screenHeight * 0.55f).toInt()

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayHeight,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = OverlayStyle.calculateOverlayTopOffsetPx(screenHeight)
            }

            windowManager.addView(root, params)
            overlayView = root

            startProgressAnimation()
        } catch (_: Exception) {
            removeOverlay()
        }
    }

    fun removeOverlay() {
        animationJob?.cancel()
        animationJob = null

        overlayView?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        dotViews.clear()
        statusTextView = null
    }

    private fun createOverlayView(
        instructionText: String,
        onDismissOnly: () -> Unit,
        onCancelPayment: () -> Unit,
    ): View {
        dotViews.clear()

        val displayMetrics = context.resources.displayMetrics
        val screenHeight = displayMetrics.heightPixels
        val screenHeightDp = screenHeight / displayMetrics.density

        // Adaptive scaling so text is large (28sp / 20sp) while guaranteed never to overflow on smaller phones
        val isCompact = screenHeightDp < 700
        val headingSize = if (isCompact) 23f else 28f
        val stepSize = if (isCompact) 17f else 20f
        val tipSize = if (isCompact) 11.5f else 13f

        val serifTypeface = loadFontSafe(R.font.instrument_serif_regular, Typeface.SERIF)
        val sansTypeface = loadFontSafe(R.font.sora, Typeface.SANS_SERIF)
        val sansBoldTypeface = Typeface.create(sansTypeface, Typeface.BOLD)

        // Outer margin wrapper
        val wrapper = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dpToPx(16), 0, dpToPx(16), 0)
        }

        // Noir card container: #141416 face, 1dp #2A2A2F border, 6dp corners, 5dp #34343B plunk edge inside fixed height
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(
                dpToPx(20),
                dpToPx(18),
                dpToPx(20),
                dpToPx(14 + OverlayStyle.PLUNK_OFFSET_DP)
            )
            background = OverlayStyle.createCardBackground(displayMetrics.density, withPlunkEdge = true)
        }

        // 1. Top Header: Small-caps wordmark + live status line in lavender
        val headerLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val titleView = TextView(context).apply {
            text = "MC ’pay"
            setTextColor(OverlayStyle.TEXT_PRIMARY)
            textSize = 12f
            typeface = sansBoldTypeface
            isAllCaps = true
            letterSpacing = OverlayStyle.LETTER_SPACING_SMALL_CAPS
        }

        val statusView = TextView(context).apply {
            text = "  ·  ${stepLabels[0]}"
            setTextColor(OverlayStyle.LAVENDER_ACCENT)
            textSize = 13f
            typeface = sansTypeface
        }
        statusTextView = statusView

        headerLayout.addView(titleView)
        headerLayout.addView(statusView)
        card.addView(headerLayout)

        // 2. Five progress dots row
        val dotsLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, dpToPx(8), 0, dpToPx(10))
            }
        }

        val initialDots = OverlayStyle.overlayDotStates(0L)
        for (i in 0 until OverlayStyle.DOT_COUNT) {
            val dot = View(context).apply {
                val size = dpToPx(9)
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    setMargins(dpToPx(4), 0, dpToPx(4), 0)
                }
                background = createDotDrawable(isActive = initialDots.getOrElse(i) { false })
            }
            dotViews.add(dot)
            dotsLayout.addView(dot)
        }
        card.addView(dotsLayout)

        // 3. Big Heading (Instrument Serif): "Next, you'll get a call from the bank"
        val headingView = TextView(context).apply {
            text = "Next, you'll get a call from the bank"
            setTextColor(OverlayStyle.TEXT_PRIMARY)
            textSize = headingSize
            typeface = serifTypeface
            gravity = Gravity.CENTER_HORIZONTAL
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, dpToPx(8))
            }
        }
        card.addView(headingView)

        // 4. Three numbered steps (Sora)
        val stepsContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f // Distributes height evenly without overflow
            ).apply {
                setMargins(dpToPx(6), 0, dpToPx(6), 0)
            }
        }

        val stepList = listOf(
            "1. Answer the call",
            "2. Press 1 to confirm the payment",
            "3. Enter your UPI PIN on the dial pad"
        )

        stepList.forEach { stepText ->
            val stepView = TextView(context).apply {
                text = stepText
                setTextColor(OverlayStyle.TEXT_PRIMARY)
                textSize = stepSize
                typeface = sansTypeface
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
            }
            stepsContainer.addView(stepView)
        }
        card.addView(stepsContainer)

        // 5. Small amber instruction line at the bottom
        val tipView = TextView(context).apply {
            text = instructionText
            setTextColor(OverlayStyle.AMBER_HINT)
            textSize = tipSize
            typeface = sansTypeface
            gravity = Gravity.CENTER_HORIZONTAL
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, dpToPx(6), 0, 0)
            }
        }
        card.addView(tipView)

        // 6. Small "Cancel payment" button at the bottom (once only)
        var cancelTapped = false
        val cancelButton = TextView(context).apply {
            text = "Cancel payment"
            setTextColor(OverlayStyle.TEXT_PRIMARY)
            textSize = 13f
            typeface = sansBoldTypeface
            gravity = Gravity.CENTER
            setPadding(dpToPx(18), dpToPx(8), dpToPx(18), dpToPx(8))
            minHeight = dpToPx(44)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = OverlayStyle.CORNER_RADIUS_DP * displayMetrics.density
                setColor(OverlayStyle.CLOSE_BG_COLOR)
                setStroke(dpToPx(OverlayStyle.BORDER_WIDTH_DP), OverlayStyle.BORDER_COLOR)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, dpToPx(8), 0, 0)
            }
            setOnClickListener {
                if (cancelTapped) return@setOnClickListener
                cancelTapped = true
                isEnabled = false
                onCancelPayment()
            }
        }
        card.addView(cancelButton)

        wrapper.addView(card)

        // Top-right X button (44dp+ touch target, ~18dp visual icon)
        val closeTouchContainer = FrameLayout(context).apply {
            val touchSize = dpToPx(44)
            layoutParams = FrameLayout.LayoutParams(touchSize, touchSize, Gravity.TOP or Gravity.END).apply {
                setMargins(0, dpToPx(4), dpToPx(4), 0)
            }
            contentDescription = "Close overlay"
            setOnClickListener {
                onDismissOnly()
            }
            val closeIcon = TextView(context).apply {
                text = "✕"
                textSize = 12f
                setTextColor(OverlayStyle.TEXT_PRIMARY)
                typeface = sansBoldTypeface
                gravity = Gravity.CENTER
                val visualSize = dpToPx(20)
                layoutParams = FrameLayout.LayoutParams(visualSize, visualSize, Gravity.CENTER)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(OverlayStyle.CLOSE_BG_COLOR)
                    setStroke(dpToPx(OverlayStyle.BORDER_WIDTH_DP), OverlayStyle.BORDER_COLOR)
                }
            }
            addView(closeIcon)
        }
        wrapper.addView(closeTouchContainer)

        return wrapper
    }

    private fun createDotDrawable(isActive: Boolean): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(
                if (isActive) OverlayStyle.DOT_ACTIVE_COLOR else OverlayStyle.DOT_UPCOMING_COLOR
            )
        }
    }

    private fun startProgressAnimation() {
        animationJob?.cancel()
        if (areAnimationsDisabled()) {
            updateStepUI(stepIndex = 0, elapsedMs = 0L)
            return
        }
        animationJob = scope.launch {
            var elapsedMs = 0L
            for (step in 0 until OverlayStyle.DOT_COUNT) {
                if (!isActive) break
                updateStepUI(stepIndex = step, elapsedMs = elapsedMs)

                if (step < OverlayStyle.STEP_DELAYS_MS.size) {
                    val pause = OverlayStyle.STEP_DELAYS_MS[step]
                    elapsedMs += pause
                    delay(pause)
                } else {
                    break
                }
            }
        }
    }

    private fun updateStepUI(stepIndex: Int, elapsedMs: Long) {
        statusTextView?.text = "  ·  ${stepLabels.getOrElse(stepIndex) { "In call..." }}"

        val dotStates = OverlayStyle.overlayDotStates(elapsedMs)
        dotViews.forEachIndexed { i, view ->
            view.background = createDotDrawable(isActive = dotStates.getOrElse(i) { false })
        }
    }

    private fun areAnimationsDisabled(): Boolean {
        val animatorScale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        } catch (_: Exception) {
            1f
        }
        val animatorsEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            true
        }
        return animatorScale <= 0f || !animatorsEnabled
    }

    private fun loadFontSafe(@FontRes resId: Int, fallback: Typeface): Typeface {
        return try {
            ResourcesCompat.getFont(context, resId) ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    private fun dpToPx(dp: Int): Int {
        val density = context.resources.displayMetrics.density
        return (dp * density).toInt()
    }
}
