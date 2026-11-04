package app.olauncher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import kotlin.math.abs

/**
 * A LinearLayout that notices a clear right-to-left swipe anywhere on it (even over child views) and calls
 * [onSwipeLeft]. Mostly-vertical drags are left alone so lists and widgets still scroll. Turn it off with [swipeEnabled].
 */
class HorizontalSwipeLayout @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    var swipeEnabled = true
    var onSwipeLeft: (() -> Unit)? = null

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val distance = 80 * resources.displayMetrics.density
    private var downX = 0f
    private var downY = 0f
    private var tracking = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!swipeEnabled) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                tracking = true
            }
            MotionEvent.ACTION_MOVE -> if (tracking) {
                val dx = ev.x - downX
                val dy = ev.y - downY
                // Take over once the finger clearly goes left more than it goes up/down
                if (dx < -slop * 2 && abs(dx) > abs(dy) * 2) return true
                if (abs(dy) > slop * 2) tracking = false
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> tracking = false
        }
        return false
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!swipeEnabled) return false
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            if (e.x - downX < -distance) onSwipeLeft?.invoke()
            tracking = false
        }
        return true
    }
}
