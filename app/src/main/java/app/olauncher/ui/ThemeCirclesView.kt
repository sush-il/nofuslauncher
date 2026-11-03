package app.olauncher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.ColorUtils
import app.olauncher.R
import app.olauncher.helper.mainTypeface
import app.olauncher.helper.themeColor

/** A row of round color choices. The selected one gets a white ring and a check. */
class ThemeCirclesView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    /** [fill] is the circle color. [label] draws a letter instead of a plain fill (the "auto" circle). */
    data class Option(val fill: Int, val label: String? = null, val neutral: Boolean = false)

    companion object {
        /** The four theme choices, in ThemeChoice order: auto, black, dark grey, white. */
        fun themeOptions() = listOf(
            Option(0, label = "A", neutral = true),
            Option(0xFF000000.toInt()),
            Option(0xFF161616.toInt()),
            Option(0xFFF2F2F2.toInt()),
        )
    }

    private val density = resources.displayMetrics.density
    private val pad = 5 * density

    /** Smaller circles, for rows with little spare width. */
    var compact = false
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }
    private val diameter get() = (if (compact) 28 else 34) * density
    private val gap get() = (if (compact) 9 else 14) * density

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 15 * density
        typeface = context.mainTypeface(bold = true)
    }
    private val check = Path()

    var options: List<Option> = emptyList()
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    var selected = 0
        set(value) {
            field = value
            invalidate()
        }

    var onSelected: ((Int) -> Unit)? = null

    /** Centre of circle [index] in screen coordinates, e.g. for starting an animation there. */
    fun centerOnScreen(index: Int): Pair<Float, Float> {
        val at = IntArray(2)
        getLocationOnScreen(at)
        return Pair(at[0] + pad + diameter / 2 + index * (diameter + gap), at[1] + height / 2f)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val n = options.size
        val width = if (n == 0) 0f else n * diameter + (n - 1) * gap + 2 * pad
        setMeasuredDimension(width.toInt(), (diameter + 2 * pad).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        options.forEachIndexed { i, option ->
            val cx = pad + diameter / 2 + i * (diameter + gap)
            val cy = height / 2f
            val r = diameter / 2

            fillPaint.color = if (option.neutral) context.themeColor(R.attr.surfaceIconBubble) else option.fill
            canvas.drawCircle(cx, cy, r, fillPaint)

            val isSelected = i == selected
            strokePaint.strokeWidth = (if (isSelected) 2.5f else 1.2f) * density
            strokePaint.color = context.themeColor(if (isSelected) R.attr.textOnSurface else R.attr.surfaceOutline)
            canvas.drawCircle(cx, cy, r, strokePaint)

            if (isSelected) {
                // Check mark, dark on light circles and light on dark ones
                strokePaint.strokeWidth = 2 * density
                strokePaint.strokeCap = Paint.Cap.ROUND
                val fill = if (option.neutral) context.themeColor(R.attr.surfaceIconBubble) else option.fill
                strokePaint.color = if (ColorUtils.calculateLuminance(fill) > 0.5) Color.BLACK else Color.WHITE
                check.reset()
                check.moveTo(cx - r * 0.35f, cy)
                check.lineTo(cx - r * 0.08f, cy + r * 0.28f)
                check.lineTo(cx + r * 0.38f, cy - r * 0.24f)
                canvas.drawPath(check, strokePaint)
            } else if (option.label != null) {
                textPaint.color = context.themeColor(R.attr.textOnSurface)
                canvas.drawText(option.label, cx, cy - (textPaint.ascent() + textPaint.descent()) / 2, textPaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (options.isEmpty()) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> return true
            MotionEvent.ACTION_UP -> {
                val index = ((event.x - pad) / (diameter + gap)).toInt().coerceIn(0, options.size - 1)
                selected = index
                onSelected?.invoke(index)
                performClick()
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
