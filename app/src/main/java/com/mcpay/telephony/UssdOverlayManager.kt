package com.mcpay.telephony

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

/**
 * UssdOverlayManager:
 * Renders a compact instruction card at the top of screen during a USSD payment.
 * Leaves the middle and bottom of the screen completely free so the system USSD dialog
 * and soft keyboard remain clearly visible and usable without overlapping.
 *
 * Window flags: FLAG_NOT_FOCUSABLE so that touches outside the overlay view pass through to the USSD box,
 * while the card and its top-right close button receive click events.
 *
 * Steps displayed:
 * 1. Paste UPI ID
 * 2. Enter amount
 * 3. Enter 1
 * 4. Enter UPI PIN
 */
class UssdOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: View? = null

    fun isOverlayShowing(): Boolean = overlayView != null

    fun showOverlay(
        upiId: String,
        payeeName: String?,
        amountHint: String?,
        instructionText: String = "UPI ID copied. Press call. In the box: paste the UPI ID, enter the amount, 1, then your PIN. Come back here and confirm.",
        isDirectMobile: Boolean = false,
        onClose: () -> Unit
    ) {
        if (!Settings.canDrawOverlays(context)) {
            return
        }
        if (overlayView != null) return

        try {
            val root = createOverlayView(upiId, payeeName, amountHint, instructionText, isDirectMobile, onClose)

            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val screenHeight = OverlayStyle.getScreenHeightPx(windowManager, context)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutType,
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
        } catch (_: Exception) {
            removeOverlay()
        }
    }

    fun removeOverlay() {
        val view = overlayView ?: return
        overlayView = null
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
    }

    private fun createOverlayView(
        upiId: String,
        payeeName: String?,
        amountHint: String?,
        instructionText: String,
        isDirectMobile: Boolean,
        onClose: () -> Unit
    ): View {
        val sansTypeface = loadFontSafe(R.font.sora, Typeface.SANS_SERIF)
        val sansBoldTypeface = Typeface.create(sansTypeface, Typeface.BOLD)
        val density = context.resources.displayMetrics.density

        // Outer container with padding
        val root = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dpToPx(12), dpToPx(4), dpToPx(12), dpToPx(4))
        }

        // Noir Compact Card
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(
                dpToPx(14),
                dpToPx(10),
                dpToPx(14),
                dpToPx(10 + OverlayStyle.PLUNK_OFFSET_DP)
            )
            background = OverlayStyle.createCardBackground(density, withPlunkEdge = true)
        }

        // Top Row: Payee info on left, Close button on right
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            gravity = Gravity.CENTER_VERTICAL
        }

        val payeeColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f)
        }

        if (!payeeName.isNullOrBlank()) {
            val nameView = TextView(context).apply {
                text = payeeName
                textSize = 11f
                setTextColor(OverlayStyle.TEXT_MUTED)
                typeface = sansBoldTypeface
                isAllCaps = true
                letterSpacing = OverlayStyle.LETTER_SPACING_SMALL_CAPS
            }
            payeeColumn.addView(nameView)
        }

        val upiView = TextView(context).apply {
            text = upiId
            textSize = 15f
            setTextColor(OverlayStyle.LAVENDER_ACCENT)
            typeface = sansBoldTypeface
        }
        payeeColumn.addView(upiView)

        if (!amountHint.isNullOrBlank()) {
            val hintView = TextView(context).apply {
                text = amountHint
                textSize = 11f
                setTextColor(OverlayStyle.TEXT_MUTED)
                typeface = sansTypeface
            }
            payeeColumn.addView(hintView)
        }

        headerRow.addView(payeeColumn)

        // Close button (✕) — 44dp+ touch target, ~18dp visual icon
        val closeTouchContainer = FrameLayout(context).apply {
            val touchSize = dpToPx(44)
            layoutParams = LinearLayout.LayoutParams(touchSize, touchSize).apply {
                gravity = Gravity.TOP or Gravity.END
            }
            contentDescription = "Close overlay"
            setOnClickListener {
                onClose()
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
        headerRow.addView(closeTouchContainer)

        card.addView(headerRow)

        // Small divider spacer
        val spacer1 = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(6))
        }
        card.addView(spacer1)

        if (!isDirectMobile) {
            // 4 Numbered Steps (compact 13sp)
            val step2Text = if (!amountHint.isNullOrBlank()) {
                val cleanAmt = amountHint.removePrefix("Amount: ").trim()
                "2. Enter amount ($cleanAmt)"
            } else {
                "2. Enter amount"
            }

            val steps = listOf(
                "1. Paste UPI ID",
                step2Text,
                "3. Enter 1",
                "4. Enter UPI PIN"
            )

            val stepsRow = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }

            steps.forEach { stepText ->
                val stepView = TextView(context).apply {
                    text = stepText
                    textSize = 13f
                    setTextColor(OverlayStyle.TEXT_PRIMARY)
                    typeface = sansBoldTypeface
                    setPadding(0, dpToPx(1), 0, dpToPx(1))
                }
                stepsRow.addView(stepView)
            }
            card.addView(stepsRow)
        }

        // Amber hint instruction at the bottom
        val footerText = TextView(context).apply {
            text = instructionText
            textSize = if (isDirectMobile) 12.5f else 11f
            setTextColor(OverlayStyle.AMBER_HINT)
            typeface = sansTypeface
            setPadding(0, dpToPx(4), 0, 0)
        }
        card.addView(footerText)

        root.addView(card)
        return root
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
