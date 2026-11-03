package app.olauncher.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.Rect
import android.view.View
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.data.AppModel

/**
 * Draws a small letter ("A", "B"...) above the first app of each letter, without adding rows
 * to the adapter. The space for it comes from getItemOffsets.
 */
class AppLetterDecoration(
    private val adapter: AppDrawerAdapter,
    private val recyclerView: RecyclerView,
) : RecyclerView.ItemDecoration() {

    private val density = recyclerView.resources.displayMetrics.density
    private val headerHeight = (34 * density).toInt()
    private val textStart = 24 * density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = recyclerView.context.getColor(R.color.textSectionHeader)
        textSize = 13 * density
        letterSpacing = 0.1f
        typeface = ResourcesCompat.getFont(recyclerView.context, R.font.space_grotesk)
            ?.let { Typeface.create(it, Typeface.BOLD) }
    }

    var enabled = true
        set(value) {
            field = value
            recyclerView.invalidateItemDecorations()
        }

    /** Header text above the row at [position]: a letter, "FOLDERS", or null for rows that get none. */
    fun letterAt(position: Int): String? {
        val app = adapter.appFilteredList.getOrNull(position) ?: return null
        if (app is AppModel.FolderRow) return "FOLDERS"
        if (app is AppModel.PrivateSpaceHeader || app.appLabel.isBlank()) return null
        val first = app.appLabel.trim().first()
        return if (first.isLetter()) first.uppercaseChar().toString() else "#"
    }

    private fun isGroupStart(position: Int): Boolean {
        val letter = letterAt(position) ?: return false
        return position == 0 || letterAt(position - 1) != letter
    }

    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val position = parent.getChildAdapterPosition(view)
        if (enabled && position != RecyclerView.NO_POSITION && isGroupStart(position))
            outRect.top = headerHeight
    }

    override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        if (!enabled) return
        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            val position = parent.getChildAdapterPosition(child)
            if (position == RecyclerView.NO_POSITION || !isGroupStart(position)) continue
            paint.alpha = (child.alpha * 255).toInt()
            val baseline = child.top + child.translationY - headerHeight * 0.3f
            c.drawText(letterAt(position) ?: continue, textStart, baseline, paint)
        }
    }
}
