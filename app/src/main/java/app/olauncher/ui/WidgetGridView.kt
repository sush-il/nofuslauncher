package app.olauncher.ui

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import app.olauncher.R
import app.olauncher.helper.themeColor
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A grid of square cells with a fixed number of columns; the rows grow as needed. Each child is a widget that
 * covers some cells. In edit mode the grid dots show, you can drag a widget to move it, and drag the handle
 * on one of its edges to resize it. Everything snaps to cells and widgets never overlap.
 */
class WidgetGridView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : ViewGroup(context, attrs) {

    class Tile(val id: Int, val view: View, var x: Int, var y: Int, var w: Int, var h: Int) {
        var sentW = -1
        var sentH = -1
    }

    var columns = 4
    var onSelected: ((Int?) -> Unit)? = null
    var onTileChanged: ((Tile) -> Unit)? = null

    var editMode = false
        set(value) {
            if (field == value) return
            field = value
            if (!value) select(null as Tile?)
            requestLayout()
            invalidate()
        }

    private val tiles = mutableListOf<Tile>()
    private var selected: Tile? = null

    private val density = resources.displayMetrics.density
    private val inset = (5 * density).toInt()
    private val handleZone = 30 * density
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2 * density }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    private val cell get() = if (width > 0) width.toFloat() / columns else 0f

    init {
        setWillNotDraw(false)
    }

    // ------------------------------------------------------------------ content

    fun clearTiles() {
        tiles.clear()
        selected = null
        removeAllViews()
    }

    fun addTile(id: Int, view: View, x: Int, y: Int, w: Int, h: Int): Tile {
        val tile = Tile(id, view, x, y, w, h)
        tiles += tile
        addView(view)
        return tile
    }

    fun selectedId(): Int? = selected?.id

    fun selectById(id: Int?) {
        select(tiles.firstOrNull { it.id == id })
    }

    private fun select(tile: Tile?) {
        if (selected === tile) return
        selected = tile
        onSelected?.invoke(tile?.id)
        invalidate()
    }

    /** First free spot (top-left first) for a widget w x h cells. */
    fun findFreeSpot(w: Int, h: Int): Pair<Int, Int> {
        var y = 0
        while (true) {
            for (x in 0..columns - w) if (!overlaps(x, y, w, h, null)) return Pair(x, y)
            y++
        }
    }

    /**
     * How many cells a widget should cover. Uses the larger of its minimum size in dp and the size it asks for
     * (target cells are in 4-column launcher cells, so they are scaled to our column count).
     */
    fun cellsFor(info: android.appwidget.AppWidgetProviderInfo, screenWidthPx: Int): Pair<Int, Int> {
        val cellDp = (if (width > 0) width else screenWidthPx) / density / columns
        var w = ceil(info.minWidth / cellDp).toInt()
        var h = ceil(info.minHeight / cellDp).toInt()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            w = max(w, ceil(info.targetCellWidth * columns / 4.0).toInt())
            h = max(h, ceil(info.targetCellHeight * columns / 4.0).toInt())
        }
        return Pair(w.coerceIn(1, columns), h.coerceIn(1, 8))
    }

    private fun overlaps(x: Int, y: Int, w: Int, h: Int, ignore: Tile?): Boolean = tiles.any {
        it !== ignore && x < it.x + it.w && it.x < x + w && y < it.y + it.h && it.y < y + h
    }

    // ------------------------------------------------------------------ layout

    private fun rows(): Int {
        val used = tiles.maxOfOrNull { it.y + it.h } ?: 0
        return if (editMode) max(used + 2, 5) else max(used, 1)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val c = w.toFloat() / columns
        tiles.forEach {
            val tw = (it.w * c).toInt() - 2 * inset
            val th = (it.h * c).toInt() - 2 * inset
            it.view.measure(MeasureSpec.makeMeasureSpec(tw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(th, MeasureSpec.EXACTLY))
        }
        setMeasuredDimension(w, (rows() * c).toInt())
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val c = cell
        tiles.forEach {
            val left = (it.x * c).toInt() + inset
            val top = (it.y * c).toInt() + inset
            it.view.layout(left, top, left + it.view.measuredWidth, top + it.view.measuredHeight)
            // Tell the widget how much room it has, so it can pick a layout
            val view = it.view
            if (view is AppWidgetHostView && (it.sentW != view.measuredWidth || it.sentH != view.measuredHeight)) {
                it.sentW = view.measuredWidth
                it.sentH = view.measuredHeight
                val wDp = (view.measuredWidth / density).toInt()
                val hDp = (view.measuredHeight / density).toInt()
                // Newer widgets (Glance / Compose) read the list of sizes; older ones read min/max
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S)
                    view.updateAppWidgetSize(android.os.Bundle(), listOf(android.util.SizeF(wDp.toFloat(), hDp.toFloat())))
                else view.updateAppWidgetSize(null, wDp, hDp, wDp, hDp)
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    override fun dispatchDraw(canvas: Canvas) {
        val c = cell
        if (editMode && c > 0) {
            dotPaint.color = context.themeColor(R.attr.textOnSurfaceMuted)
            dotPaint.alpha = 110
            for (cx in 0..columns) for (cy in 0..rows()) canvas.drawCircle((cx * c).coerceIn(3 * density, width - 3 * density), cy * c, 2 * density, dotPaint)
        }
        super.dispatchDraw(canvas)
        val sel = selected
        if (editMode && sel != null) {
            val color = context.themeColor(R.attr.textOnSurface)
            framePaint.color = color
            handlePaint.color = color
            rect.set(sel.x * c + inset, sel.y * c + inset, (sel.x + sel.w) * c - inset, (sel.y + sel.h) * c - inset)
            canvas.drawRoundRect(rect, 18 * density, 18 * density, framePaint)
            val hl = 14 * density
            val ht = 3.5f * density
            val cx = rect.centerX()
            val cy = rect.centerY()
            for ((x, y, horizontal) in listOf(
                Triple(rect.left, cy, false), Triple(rect.right, cy, false),
                Triple(cx, rect.top, true), Triple(cx, rect.bottom, true),
            )) {
                val hw = if (horizontal) hl else ht
                val hh = if (horizontal) ht else hl
                canvas.drawRoundRect(x - hw, y - hh, x + hw, y + hh, ht, ht, handlePaint)
            }
        }
    }

    // ------------------------------------------------------------------ touch (edit mode only)

    private val edgeLeft = 1
    private val edgeTop = 2
    private val edgeRight = 4
    private val edgeBottom = 8

    private var dragTile: Tile? = null
    private var dragEdges = 0
    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var startW = 0
    private var startH = 0
    private var changed = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = editMode

    private fun tileAt(x: Float, y: Float): Tile? {
        val c = cell
        return tiles.lastOrNull { x >= it.x * c && x < (it.x + it.w) * c && y >= it.y * c && y < (it.y + it.h) * c }
    }

    /** Which edges of the selected tile the finger is near (within the handle zone). */
    private fun edgesAt(tile: Tile, x: Float, y: Float): Int {
        val c = cell
        val l = tile.x * c
        val t = tile.y * c
        val r = (tile.x + tile.w) * c
        val b = (tile.y + tile.h) * c
        // On small widgets the handle zones shrink, so the middle of the widget still moves it
        val zx = min(handleZone, (r - l) / 3)
        val zy = min(handleZone, (b - t) / 3)
        if (x < l - zx || x > r + zx || y < t - zy || y > b + zy) return 0
        // Only the middle part of an edge is a handle, so corners and the body still move the widget
        val midX = x in (l + r) / 2 - 2.2f * handleZone..(l + r) / 2 + 2.2f * handleZone
        val midY = y in (t + b) / 2 - 2.2f * handleZone..(t + b) / 2 + 2.2f * handleZone
        var edges = 0
        if (midY && kotlin.math.abs(x - l) <= zx) edges = edges or edgeLeft
        if (midY && kotlin.math.abs(x - r) <= zx) edges = edges or edgeRight
        if (midX && kotlin.math.abs(y - t) <= zy) edges = edges or edgeTop
        if (midX && kotlin.math.abs(y - b) <= zy) edges = edges or edgeBottom
        // Prefer one edge: the nearest
        if (edges and (edges - 1) != 0) {
            val d = mapOf(
                edgeLeft to kotlin.math.abs(x - l), edgeRight to kotlin.math.abs(x - r),
                edgeTop to kotlin.math.abs(y - t), edgeBottom to kotlin.math.abs(y - b),
            ).filterKeys { edges and it != 0 }
            edges = d.minByOrNull { it.value }!!.key
        }
        return edges
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!editMode) return false
        val c = cell
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val sel = selected
                val edges = if (sel != null) edgesAt(sel, e.x, e.y) else 0
                val tile = if (edges != 0) sel else tileAt(e.x, e.y)
                if (tile == null) {
                    select(null as Tile?)
                    dragTile = null
                    return true
                }
                select(tile)
                dragTile = tile
                dragEdges = edges
                downX = e.x
                downY = e.y
                startX = tile.x; startY = tile.y; startW = tile.w; startH = tile.h
                changed = false
            }
            MotionEvent.ACTION_MOVE -> {
                val tile = dragTile ?: return true
                val dx = ((e.x - downX) / c).roundToInt()
                val dy = ((e.y - downY) / c).roundToInt()
                var nx = startX; var ny = startY; var nw = startW; var nh = startH
                if (dragEdges == 0) {
                    nx = (startX + dx).coerceIn(0, columns - startW)
                    ny = max(0, startY + dy)
                } else {
                    if (dragEdges and edgeRight != 0) nw = (startW + dx).coerceIn(1, columns - startX)
                    if (dragEdges and edgeLeft != 0) { nx = (startX + dx).coerceIn(0, startX + startW - 1); nw = startX + startW - nx }
                    if (dragEdges and edgeBottom != 0) nh = max(1, startH + dy)
                    if (dragEdges and edgeTop != 0) { ny = (startY + dy).coerceIn(0, startY + startH - 1); nh = startY + startH - ny }
                }
                if ((nx != tile.x || ny != tile.y || nw != tile.w || nh != tile.h) && !overlaps(nx, ny, nw, nh, tile)) {
                    tile.x = nx; tile.y = ny; tile.w = nw; tile.h = nh
                    changed = true
                    requestLayout()
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                val tile = dragTile
                if (tile != null && changed) onTileChanged?.invoke(tile)
                dragTile = null
            }
        }
        return true
    }
}
