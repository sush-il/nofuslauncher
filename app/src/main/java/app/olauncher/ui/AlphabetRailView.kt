package app.olauncher.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import app.olauncher.R
import app.olauncher.helper.mainTypeface
import app.olauncher.helper.themeColor
import kotlin.math.abs
import kotlin.math.exp

/**
 * Compact A-Z strip. While a finger is on it the letters near the finger swell and bulge out to the
 * left, and the chosen letter pops inside a filled circle.
 */
class AlphabetRailView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val itemHeight = 22 * density
    // Room above the first and below the last letter, so the popped circle is never cut off at the edge
    private val edge = 18 * density
    private val restX get() = width - 18 * density // where letters sit when nothing is touched
    private val maxBulge = 30 * density

    private val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 13 * density
        typeface = context.mainTypeface(bold = true)
    }
    private val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    var letters: List<String> = emptyList()
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
            invalidate()
        }

    var onLetterSelected: ((String) -> Unit)? = null

    private var touchY = -1f
    private var selected = -1
    private var engaged = 0f // 0 at rest, 1 while touched
    private var pop = 1f // circle size, overshoots on every new letter

    private val engageAnimator = ValueAnimator().apply {
        addUpdateListener {
            engaged = it.animatedValue as Float
            invalidate()
        }
    }
    private val popAnimator = ValueAnimator.ofFloat(0.55f, 1f).apply {
        duration = 220
        interpolator = OvershootInterpolator(2.8f)
        addUpdateListener {
            pop = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension((64 * density).toInt(), (letters.size * itemHeight + 2 * edge).toInt())
    }

    private fun engage(to: Float) {
        engageAnimator.cancel()
        engageAnimator.setFloatValues(engaged, to)
        engageAnimator.duration = if (to > engaged) 140 else 220
        engageAnimator.interpolator = DecelerateInterpolator()
        engageAnimator.start()
    }

    override fun onDraw(canvas: Canvas) {
        val textColor = context.themeColor(R.attr.textOnSurface)
        val onCircle = context.themeColor(R.attr.surfaceBase)
        val baseline = -(letterPaint.ascent() + letterPaint.descent()) / 2f
        letters.forEachIndexed { i, letter ->
            val y = edge + itemHeight * i + itemHeight / 2f
            // How close this letter is to the finger: 1 right under it, fading to 0 about 2.5 letters away
            val distance = if (touchY < 0) 99f else abs(touchY - y) / itemHeight
            val influence = exp(-(distance * distance) / 3.2f) * engaged
            val x = restX - maxBulge * influence
            val scale = 1f + 0.55f * influence

            val isSelected = i == selected && engaged > 0f
            if (isSelected) {
                circlePaint.color = textColor
                canvas.drawCircle(x, y, 16 * density * pop * engaged.coerceAtLeast(0.2f), circlePaint)
            }
            letterPaint.color = if (isSelected) onCircle else textColor
            letterPaint.alpha = if (isSelected) 255 else (215 + 40 * influence).toInt()
            canvas.save()
            canvas.scale(scale, scale, x, y)
            canvas.drawText(letter, x, y + baseline, letterPaint)
            canvas.restore()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (letters.isEmpty()) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent.requestDisallowInterceptTouchEvent(true)
                touchY = event.y.coerceIn(0f, height.toFloat())
                val index = ((touchY - edge) / itemHeight).toInt().coerceIn(0, letters.size - 1)
                if (event.actionMasked == MotionEvent.ACTION_DOWN) engage(1f)
                if (index != selected) {
                    selected = index
                    popAnimator.cancel()
                    popAnimator.start()
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onLetterSelected?.invoke(letters[index])
                }
                invalidate()
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                engage(0f)
                postDelayed({ if (engaged == 0f) { selected = -1; touchY = -1f; invalidate() } }, 260)
            }
        }
        return true
    }
}
