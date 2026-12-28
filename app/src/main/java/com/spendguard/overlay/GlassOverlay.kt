package com.spendguard.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.spendguard.util.BudgetStatus
import com.spendguard.util.Money

data class SpendCardData(
    val appName: String,
    val appColor: Long,
    val monthName: String,
    val monthTotalPaise: Long,
    val monthCount: Int,
    val prevMonthShort: String,
    val prevTotalPaise: Long,
    val prevCount: Int,
    val budgetPaise: Long?,
    val budgetStatus: BudgetStatus,
    /** A short "take a pause" line (see util/PauseLines); empty to hide. */
    val pauseLine: String = "",
)

/**
 * Frosted-glass pop-ups drawn with "Display over other apps" (TYPE_APPLICATION_OVERLAY).
 *
 * - Android 12+ with cross-window blur: the app behind is softly blurred and the card is a
 *   translucent dark pane with a light rim, like iOS glass.
 * - Older devices / battery saver: same pane, a bit more opaque so text stays readable.
 * Tapping the card or anywhere outside closes it; touches outside still reach the app behind.
 */
class GlassOverlay(private val context: Context) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var current: View? = null
    private var onHidden: (() -> Unit)? = null
    private val timeoutRunnable = Runnable {
        val cb = onHidden
        onHidden = null
        hide()
        cb?.invoke()
    }

    private val blurSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wm.isCrossWindowBlurEnabled

    fun showSpendCard(d: SpendCardData) {
        val pane = glassPane()
        pane.addView(headerRow(d.appColor, "${d.appName} · ${d.monthName}"))
        pane.addView(
            text(Money.format(d.monthTotalPaise), 30f, CREAM, bold = true).apply { setPadding(0, dp(6), 0, 0) }
        )
        pane.addView(text("spent this month", 13f, WHITE_70))

        val avg = if (d.monthCount > 0) " · avg ${Money.format(d.monthTotalPaise / d.monthCount)}" else ""
        val orders = if (d.monthCount == 1) "1 order" else "${d.monthCount} orders"
        val chips = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        chips.addView(chip("$orders$avg"))
        chips.addView(spacer(dp(8)))
        chips.addView(chip("${d.prevMonthShort}: ${Money.format(d.prevTotalPaise)} (${d.prevCount})"))
        pane.addView(chips)

        if (d.pauseLine.isNotBlank()) {
            // Hairline, then the pause line in soft italics so it reads as a nudge, not a warning.
            pane.addView(View(context).apply {
                setBackgroundColor(0x33F3E9DD)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                    topMargin = dp(12)
                }
            })
            pane.addView(text(d.pauseLine, 16f, BISCUIT).apply {
                typeface = Typeface.create("sans-serif", Typeface.ITALIC)
                setPadding(0, dp(10), 0, 0)
            })
        }

        if (d.budgetPaise != null) {
            val (msg, accent) = when (d.budgetStatus) {
                BudgetStatus.OVER -> "Over your ${Money.format(d.budgetPaise)} budget" to RED
                BudgetStatus.NEAR -> "Close to your ${Money.format(d.budgetPaise)} budget" to AMBER
                else -> "${Money.format(d.budgetPaise - d.monthTotalPaise)} left of ${Money.format(d.budgetPaise)}" to GREEN
            }
            pane.addView(progressBar(d.monthTotalPaise.toFloat() / d.budgetPaise, accent))
            pane.addView(text(msg, 13f, accent, bold = d.budgetStatus != BudgetStatus.OK))
        }
        pane.addView(text("Tap to close", 11f, WHITE_45).apply {
            gravity = Gravity.END
            setPadding(0, dp(8), 0, 0)
        })
        show(pane, CARD_MS, onTimeout = null)
    }

    fun showAskToLog(appName: String, appColor: Long, onLog: () -> Unit, onTimeout: () -> Unit) {
        val pane = glassPane()
        pane.addView(headerRow(appColor, appName))
        pane.addView(text("Did you order something?", 20f, CREAM, bold = true).apply { setPadding(0, dp(6), 0, dp(10)) })
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(
            button("Log amount", filled = true) {
                onHidden = null
                hide()
                onLog()
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        row.addView(spacer(dp(10)))
        row.addView(
            button("No", filled = false) {
                onHidden = null
                hide()
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        pane.addView(row)
        show(pane, ASK_MS, onTimeout)
    }

    /** "₹459 on Swiggy — found in your screenshot" with Save / Edit. Nothing is saved unless tapped. */
    fun showFoundAmount(
        appName: String,
        appColor: Long,
        amountPaise: Long,
        onSave: () -> Unit,
        onEdit: () -> Unit,
        onTimeout: () -> Unit,
    ) {
        val pane = glassPane()
        pane.addView(headerRow(appColor, "$appName · from your screenshot"))
        pane.addView(text(Money.format(amountPaise), 30f, CREAM, bold = true).apply { setPadding(0, dp(6), 0, 0) })
        pane.addView(text("Add this order to your $appName total?", 13f, WHITE_70).apply { setPadding(0, 0, 0, dp(12)) })
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(
            button("Save", filled = true) {
                onHidden = null
                hide()
                onSave()
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        row.addView(spacer(dp(10)))
        row.addView(
            button("Edit", filled = false) {
                onHidden = null
                hide()
                onEdit()
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        pane.addView(row)
        show(pane, ASK_MS, onTimeout)
    }

    /** Small confirmation with Undo after saving. */
    fun showSaved(appName: String, amountPaise: Long, onUndo: () -> Unit) {
        val pane = glassPane()
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(
            text("Saved ${Money.format(amountPaise)} to $appName", 15f, CREAM, bold = true),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        row.addView(
            text("UNDO", 14f, GREEN, bold = true).apply {
                setPadding(dp(12), dp(4), dp(4), dp(4))
                setOnClickListener {
                    onHidden = null
                    hide()
                    onUndo()
                }
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        pane.addView(row)
        show(pane, SAVED_MS, onTimeout = null, blur = false)
    }

    /** True while the full-screen food pause is on screen. */
    val isPauseShowing: Boolean get() = current is PauseScreen

    /**
     * Full-screen 5-minute pause over a food app. Unlike the cards it takes focus (so "guests"
     * can be typed) and covers the whole screen; it is removed as soon as the app is left.
     */
    fun showPauseTimer(d: PauseTimerData, onGuests: () -> Unit, onFinished: () -> Unit, onSkip: () -> Unit) {
        hide()
        val screen = PauseScreen(
            context, d, blurSupported,
            onGuests = { hide(); onGuests() },
            onFinished = { hide(); onFinished() },
            onSkip = { hide(); onSkip() },
        )
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
            windowAnimations = android.R.style.Animation_Dialog
            if (blurSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                blurBehindRadius = dp(30)
            }
        }
        try {
            wm.addView(screen, lp)
            current = screen
        } catch (e: Exception) {
            Log.w(TAG, "Could not show pause screen", e)
        }
    }

    fun hide() {
        handler.removeCallbacks(timeoutRunnable)
        current?.let { v -> runCatching { wm.removeView(v) } }
        current = null
    }

    private fun show(pane: LinearLayout, durationMs: Long, onTimeout: (() -> Unit)?, blur: Boolean = true) {
        hide()
        onHidden = onTimeout
        val root = object : FrameLayout(context) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    timeoutRunnable.run()
                    return true
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            setPadding(dp(14), 0, dp(14), 0)
            addView(pane)
        }
        pane.setOnClickListener { timeoutRunnable.run() }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP
            y = dp(52)
            windowAnimations = android.R.style.Animation_Toast
            if (blur && blurSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND or WindowManager.LayoutParams.FLAG_DIM_BEHIND
                blurBehindRadius = dp(18)
                dimAmount = 0.12f
            }
        }
        try {
            wm.addView(root, lp)
            current = root
            pane.alpha = 0f
            pane.translationY = -dp(16).toFloat()
            pane.animate().alpha(1f).translationY(0f).setDuration(220).setInterpolator(DecelerateInterpolator()).start()
            handler.postDelayed(timeoutRunnable, durationMs)
        } catch (e: Exception) {
            Log.w(TAG, "Could not show overlay (is 'Display over other apps' allowed?)", e)
        }
    }

    // ---- building blocks ----

    private fun glassPane() = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(14))
        val top = if (blurSupported) 0x8C3B211A.toInt() else 0xE63B211A.toInt()
        val bottom = if (blurSupported) 0x73160C06 else 0xE6160C06.toInt()
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(top, bottom)).apply {
            cornerRadius = dp(28).toFloat()
            setStroke(dp(1), 0x59F3E9DD)
        }
        elevation = dp(10).toFloat()
    }

    private fun headerRow(color: Long, label: String) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color.toInt())
                setStroke(dp(1), 0x80F3E9DD.toInt())
            }
        }, LinearLayout.LayoutParams(dp(10), dp(10)))
        addView(spacer(dp(8)))
        addView(text(label, 13f, WHITE_70).apply { layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) })
        addView(text("SpendGuard", 11f, WHITE_45).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        })
    }

    private fun chip(label: String) = text(label, 12f, CREAM).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        setPadding(dp(10), dp(5), dp(10), dp(5))
        background = GradientDrawable().apply {
            cornerRadius = dp(50).toFloat()
            setColor(0x26F3E9DD)
            setStroke(dp(1), 0x33F3E9DD)
        }
    }

    private fun button(label: String, filled: Boolean, onClick: () -> Unit) = text(label, 15f, if (filled) 0xFF160C06.toInt() else CREAM, bold = true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = GradientDrawable().apply {
            cornerRadius = dp(50).toFloat()
            setColor(if (filled) 0xF2F3E9DD.toInt() else 0x1FF3E9DD)
            setStroke(dp(1), 0x59F3E9DD)
        }
        setOnClickListener { onClick() }
    }

    private fun progressBar(fraction: Float, accent: Int): View {
        val f = fraction.coerceIn(0f, 1f)
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).apply {
                topMargin = dp(12)
                bottomMargin = dp(4)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setColor(0x26F3E9DD)
            }
            val fill = View(context).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dp(3).toFloat()
                    setColor(accent)
                }
            }
            addView(fill, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0f))
            addView(View(context), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            // Animate the fill weight from 0 to the fraction.
            ValueAnimator.ofFloat(0f, f).apply {
                duration = 600
                startDelay = 150
                interpolator = DecelerateInterpolator()
                addUpdateListener { a ->
                    val v = a.animatedValue as Float
                    (fill.layoutParams as LinearLayout.LayoutParams).weight = v
                    (getChildAt(1).layoutParams as LinearLayout.LayoutParams).weight = 1f - v
                    requestLayout()
                }
            }.start()
        }
    }

    private fun spacer(width: Int) = View(context).apply { layoutParams = LinearLayout.LayoutParams(width, 1) }

    private fun text(s: String, sp: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
        text = s
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        typeface = if (bold) Typeface.create("sans-serif-medium", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
        setShadowLayer(4f, 0f, 1f, 0x40000000)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    }

    private fun dp(v: Int): Int = (v * context.resources.displayMetrics.density).toInt()

    companion object {
        private const val TAG = "GlassOverlay"
        const val CARD_MS = 9_000L
        const val ASK_MS = 15_000L
        const val SAVED_MS = 4_000L
        private val WHITE_70 = 0xB3F3E9DD.toInt()
        private const val WHITE_45 = 0x73F3E9DD
        private val GREEN = 0xFFA9C79A.toInt()
        private val AMBER = 0xFFE9B872.toInt()
        private val RED = 0xFFE58B73.toInt()
        /** Mocha palette: cream text on espresso glass (see ui/Glass.kt). */
        private val CREAM = 0xFFF3E9DD.toInt()
        private val BISCUIT = 0xFFD8B28F.toInt()
    }
}
