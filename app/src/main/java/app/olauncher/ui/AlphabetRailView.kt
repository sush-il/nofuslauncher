package app.olauncher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.content.res.ResourcesCompat
import app.olauncher.R

/** Vertical A-Z strip. Touch or drag on it to jump to a letter. */
class AlphabetRailView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val maxItemHeight = 26 * density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.textOnSurface)
        textSize = 15 * density
        textAlign = Paint.Align.CENTER
        typeface = ResourcesCompat.getFont(context, R.font.space_grotesk)
            ?.let { Typeface.create(it, Typeface.BOLD) }
    }

    var letters: List<String> = emptyList()
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    var onLetterSelected: ((String) -> Unit)? = null
    private var lastIndex = -1

    private fun itemHeight() = if (letters.isEmpty()) 0f else minOf(height.toFloat() / letters.size, maxItemHeight)
    private fun top() = (height - itemHeight() * letters.size) / 2f

    override fun onDraw(canvas: Canvas) {
        val item = itemHeight()
        val offset = paint.fontMetrics.let { -(it.ascent + it.descent) / 2f }
        letters.forEachIndexed { i, letter ->
            canvas.drawText(letter, width / 2f, top() + item * i + item / 2f + offset, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (letters.isEmpty()) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent.requestDisallowInterceptTouchEvent(true)
                val index = ((event.y - top()) / itemHeight()).toInt().coerceIn(0, letters.size - 1)
                if (index != lastIndex) {
                    lastIndex = index
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onLetterSelected?.invoke(letters[index])
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> lastIndex = -1
        }
        return true
    }
}
