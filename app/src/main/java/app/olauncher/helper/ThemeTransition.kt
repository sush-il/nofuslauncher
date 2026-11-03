package app.olauncher.helper

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import androidx.core.view.drawToBitmap
import app.olauncher.R
import kotlin.math.hypot
import kotlin.math.max

/**
 * Circular reveal for theme changes. Before the screen is rebuilt in the new theme we keep a picture of
 * the old one; the rebuilt screen then shows that picture on top and a circle grows from the tapped
 * point, uncovering the new theme underneath.
 */
object ThemeTransition {
    private var snapshot: Bitmap? = null
    private var originX = 0f
    private var originY = 0f
    private var takenAt = 0L
    private var reopenQuickSettings = false
    private var revealing = false
    private val afterReveal = mutableListOf<() -> Unit>()

    /** Runs [block] once any reveal in progress has finished (straight away if there is none). */
    fun whenRevealDone(block: () -> Unit) {
        if (revealing) afterReveal.add(block) else block()
    }

    /** True once, right after a theme change that was started from the quick settings sheet. */
    fun consumeReopenQuickSettings(): Boolean = reopenQuickSettings.also { reopenQuickSettings = false }

    fun capture(activity: Activity, x: Float, y: Float, reopenQuickSettings: Boolean = false) {
        this.reopenQuickSettings = reopenQuickSettings
        snapshot = try {
            activity.window.decorView.drawToBitmap()
        } catch (e: Exception) {
            null
        }
        originX = x
        originY = y
        takenAt = System.currentTimeMillis()
    }

    /** Call from onCreate of the rebuilt activity. Does nothing unless a theme change just happened. */
    fun play(activity: Activity) {
        val bitmap = snapshot ?: return
        snapshot = null
        if (System.currentTimeMillis() - takenAt > 3000) return
        val decor = activity.window.decorView as ViewGroup
        val overlay = RevealOverlay(activity, bitmap, originX, originY)
        revealing = true
        decor.addView(overlay, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        overlay.start {
            decor.removeView(overlay)
            revealing = false
            afterReveal.toList().also { afterReveal.clear() }.forEach { it() }
        }
    }

    private class RevealOverlay(
        context: Context,
        private val old: Bitmap,
        private val cx: Float,
        private val cy: Float,
    ) : View(context) {
        private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5 * resources.displayMetrics.density
            color = context.themeColor(R.attr.textOnSurface)
        }
        private val dest = RectF()
        private var radius = 0f
        private var fade = 1f

        init {
            isClickable = true // swallow touches while it plays
            setLayerType(LAYER_TYPE_HARDWARE, null)
        }

        fun start(onEnd: () -> Unit) {
            // Let the new screen finish its first frames, so the circle uncovers real content and not a blank window
            postDelayed({
                val far = max(max(hypot(cx, cy), hypot(width - cx, cy)), max(hypot(cx, height - cy), hypot(width - cx, height - cy)))
                ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 650
                    interpolator = PathInterpolator(0.3f, 0f, 0.2f, 1f)
                    addUpdateListener {
                        val t = it.animatedValue as Float
                        radius = far * t
                        fade = 1f - t
                        invalidate()
                    }
                    addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            old.recycle()
                            onEnd()
                        }
                    })
                    start()
                }
            }, 260)
        }

        override fun onDraw(canvas: Canvas) {
            if (old.isRecycled) return
            dest.set(0f, 0f, width.toFloat(), height.toFloat())
            val layer = canvas.saveLayer(dest, null)
            canvas.drawBitmap(old, null, dest, null)
            canvas.drawCircle(cx, cy, radius, clear)
            canvas.restoreToCount(layer)
            // A soft ring rides the edge of the circle and fades out
            ring.alpha = (110 * fade).toInt()
            canvas.drawCircle(cx, cy, radius, ring)
        }
    }
}
