package app.olauncher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout

/**
 * Root of a bottom sheet. Dragging down moves the sheet with the finger; letting go past a third of
 * its height (or flinging) dismisses it, otherwise it springs back. Lists inside can say when they
 * are at the top via [canDragDown] so scrolling and dragging do not fight.
 */
class DragDismissLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    var canDragDown: () -> Boolean = { true }
    var onDismiss: (() -> Unit)? = null
    /** 0 = sheet fully up, 1 = fully dragged away. Lets the owner fade the dim behind it. */
    var onProgress: ((Float) -> Unit)? = null

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downY = 0f
    private var dragging = false
    private var tracker: VelocityTracker? = null

    private fun track(event: MotionEvent) {
        if (tracker == null) tracker = VelocityTracker.obtain()
        tracker?.addMovement(event)
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = event.rawY
                dragging = false
                tracker?.clear()
                track(event)
            }

            MotionEvent.ACTION_MOVE -> {
                track(event)
                if (!dragging && event.rawY - downY > slop && canDragDown()) {
                    dragging = true
                    downY = event.rawY - slop
                }
            }
        }
        return dragging
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        track(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = event.rawY
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!dragging && event.rawY - downY > slop) dragging = true
                if (dragging) {
                    translationY = (event.rawY - downY).coerceAtLeast(0f)
                    onProgress?.invoke((translationY / height).coerceIn(0f, 1f))
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) return true
                dragging = false
                tracker?.computeCurrentVelocity(1000)
                val flingDown = (tracker?.yVelocity ?: 0f) > 1500f
                tracker?.recycle()
                tracker = null
                if (flingDown || translationY > height * 0.3f) {
                    animate().translationY(height.toFloat()).setDuration(130)
                        .setInterpolator(DecelerateInterpolator())
                        .withEndAction { onDismiss?.invoke() }
                        .start()
                    onProgress?.invoke(1f)
                } else {
                    animate().translationY(0f).setDuration(240)
                        .setInterpolator(OvershootInterpolator(1.4f))
                        .start()
                    onProgress?.invoke(0f)
                }
            }
        }
        return true
    }
}
