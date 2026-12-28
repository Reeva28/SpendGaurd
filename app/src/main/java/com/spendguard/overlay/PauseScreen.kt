package com.spendguard.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.spendguard.service.PauseGate
import com.spendguard.util.Money

data class PauseTimerData(
    val appName: String,
    /** When the countdown ends (epoch ms). */
    val endsAt: Long,
    /** Full length of the pause, for the ring. */
    val totalMs: Long,
    val monthTotalPaise: Long,
    val monthCount: Int,
    val pauseLine: String,
)

/**
 * Full-screen "PAUSE" countdown drawn over a food app (espresso glass, mocha palette).
 * Typing "guests" lets the user through straight away; "Not today" sends them to the home screen.
 * Back also leaves (it never dismisses the pause while staying in the app).
 */
@SuppressLint("ViewConstructor")
class PauseScreen(
    context: Context,
    private val d: PauseTimerData,
    blurBehind: Boolean,
    private val onGuests: () -> Unit,
    private val onFinished: () -> Unit,
    private val onSkip: () -> Unit,
) : FrameLayout(context) {

    private val countdown: TextView
    private val title: TextView
    private val question: TextView
    private val ring: RingView
    private val input: EditText
    private val actions: LinearLayout
    private var done = false

    private val tick = object : Runnable {
        override fun run() {
            val left = d.endsAt - System.currentTimeMillis()
            if (left <= 0) {
                finish()
            } else {
                val secs = (left + 999) / 1000
                countdown.text = "%d:%02d".format(secs / 60, secs % 60)
                ring.fraction = left.toFloat() / d.totalMs
                postDelayed(this, 250)
            }
        }
    }

    init {
        isFocusableInTouchMode = true
        val alpha = if (blurBehind) 0xD9 else 0xF7
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf((alpha shl 24) or 0x3B211A, (alpha shl 24) or 0x160C06),
        )

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(56), dp(28), dp(32))
        }

        column.addView(label("SpendGuard · ${d.appName}", 13f, CREAM_70))
        title = label("PAUSE", 56f, BISCUIT, bold = true).apply {
            letterSpacing = 0.25f
            setPadding(0, dp(8), 0, dp(12))
        }
        column.addView(title)

        ring = RingView(context)
        countdown = label("5:00", 54f, CREAM, bold = true).apply { fontFeatureSettings = "tnum" }
        column.addView(FrameLayout(context).apply {
            addView(ring, LayoutParams(dp(220), dp(220), Gravity.CENTER))
            addView(countdown, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }, LinearLayout.LayoutParams(dp(220), dp(220)))

        question = label("Do you really want it,\nor is it a craving?", 22f, CREAM, bold = true).apply {
            setPadding(0, dp(24), 0, dp(12))
        }
        column.addView(question)

        val orders = if (d.monthCount == 1) "1 order" else "${d.monthCount} orders"
        column.addView(label("${Money.format(d.monthTotalPaise)} on ${d.appName} this month · $orders", 13f, CREAM).apply {
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = pill(0x26F3E9DD, 0x33F3E9DD)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        if (d.pauseLine.isNotBlank()) {
            column.addView(label(d.pauseLine, 15f, BISCUIT).apply {
                typeface = Typeface.create("sans-serif", Typeface.ITALIC)
                setPadding(0, dp(14), 0, 0)
            })
        }

        input = EditText(context).apply {
            hint = "Ordering for friends or family? Type guests"
            setHintTextColor(CREAM_45)
            setTextColor(CREAM)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_DONE
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(0x1AF3E9DD)
                setStroke(dp(1), 0x59F3E9DD)
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    if (!done && PauseGate.isGuestsCode(s?.toString().orEmpty())) {
                        done = true
                        removeCallbacks(tick)
                        onGuests()
                    }
                }
            })
        }

        actions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(24), 0, 0)
            addView(input, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(label("Not today, take me out", 16f, BALSAMICO, bold = true).apply {
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = pill(CREAM, 0x59F3E9DD)
                setOnClickListener { if (!done) { done = true; onSkip() } }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(12)
                }
            })
            addView(label("The timer keeps running even if you leave the app.", 12f, CREAM_45).apply {
                setPadding(0, dp(12), 0, 0)
            })
        }
        column.addView(actions, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        addView(ScrollView(context).apply {
            isFillViewport = true
            addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /** Countdown over: a calm "okay", then the screen gets out of the way. */
    private fun finish() {
        if (done) return
        done = true
        countdown.text = "0:00"
        ring.fraction = 0f
        title.text = "OKAY"
        question.text = "Still want it? Go ahead.\nOrder mindfully."
        actions.visibility = View.GONE
        postDelayed({ onFinished() }, 2_500)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(tick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP && !done) { done = true; onSkip() }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun label(s: String, sp: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
        text = s
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        gravity = Gravity.CENTER
        typeface = if (bold) Typeface.create("sans-serif-medium", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    }

    private fun pill(fill: Int, stroke: Int) = GradientDrawable().apply {
        cornerRadius = dp(50).toFloat()
        setColor(fill)
        setStroke(dp(1), stroke)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /** Countdown ring: faint track plus a biscuit arc that drains clockwise. */
    private class RingView(context: Context) : View(context) {
        var fraction = 1f
            set(value) { field = value.coerceIn(0f, 1f); invalidate() }

        private val stroke = 10 * resources.displayMetrics.density
        private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = stroke; color = 0x26F3E9DD
        }
        private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; color = BISCUIT
        }
        private val box = RectF()

        override fun onDraw(canvas: Canvas) {
            val half = stroke / 2
            box.set(half, half, width - half, height - half)
            canvas.drawArc(box, 0f, 360f, false, track)
            canvas.drawArc(box, -90f, 360f * fraction, false, arc)
        }
    }

    private companion object {
        val CREAM = 0xFFF3E9DD.toInt()
        val CREAM_70 = 0xB3F3E9DD.toInt()
        val CREAM_45 = 0x73F3E9DD
        val BISCUIT = 0xFFD8B28F.toInt()
        val BALSAMICO = 0xFF160C06.toInt()
    }
}
