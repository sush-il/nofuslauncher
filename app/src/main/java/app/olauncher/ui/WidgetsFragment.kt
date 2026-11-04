package app.olauncher.ui

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import app.olauncher.BuildConfig
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentWidgetsBinding
import app.olauncher.helper.showToast

/**
 * The widget page (swipe right on home). Hosts widgets from other apps on a grid. Tap Edit to move widgets,
 * resize them from the handles on their edges, set grayscale or remove them. Widgets only update while this
 * page is on screen.
 */
class WidgetsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private lateinit var host: AppWidgetHost
    private lateinit var manager: AppWidgetManager
    private var _binding: FragmentWidgetsBinding? = null
    private val binding get() = _binding!!

    private var pendingId = -1
    private var editing = false
    private var selectedId: Int? = null

    private val bindLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) afterBound(pendingId) else cancelPending()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentWidgetsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
        host = AppWidgetHost(requireContext().applicationContext, Constants.WIDGET_HOST_ID)
        manager = AppWidgetManager.getInstance(requireContext())

        // Keep the edit bar above the gesture/navigation bar
        val barPad = binding.editBar.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.editBar) { v, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            v.updatePadding(bottom = barPad + nav)
            insets
        }
        binding.bar.pageTitle.setText(R.string.widgets_title)
        // No back button: swipe left (outside edit mode) goes back to home. A slimmer header gives the grid more height.
        binding.bar.backButton.visibility = View.GONE
        val d = resources.displayMetrics.density
        binding.bar.root.setPadding(0, (30 * d).toInt(), 0, (2 * d).toInt())
        binding.bar.pageTitle.textSize = 12f
        binding.bar.barAction.layoutParams.height = (40 * d).toInt()
        binding.root.onSwipeLeft = { findNavController().popBackStack() }
        binding.bar.barAction.setOnClickListener { setEditing(!editing) }

        binding.widgetGrid.columns = Constants.WIDGET_GRID_COLUMNS
        binding.widgetGrid.onSelected = {
            selectedId = it
            updateEditBar()
        }
        binding.widgetGrid.onTileChanged = { tile ->
            prefs.widgets = prefs.widgets.map {
                if (it.id == tile.id) it.copy(x = tile.x, y = tile.y, w = tile.w, h = tile.h) else it
            }
        }
        binding.widgetAddRow.setOnClickListener { pickProvider() }
        binding.editAdd.setOnClickListener { pickProvider() }
        binding.editMono.setOnClickListener {
            val id = selectedId ?: return@setOnClickListener
            prefs.widgets = prefs.widgets.map { if (it.id == id) it.copy(mono = !it.mono) else it }
            render()
        }
        binding.editRemove.setOnClickListener {
            val id = selectedId ?: return@setOnClickListener
            host.deleteAppWidgetId(id)
            prefs.widgets = prefs.widgets.filterNot { it.id == id }
            selectedId = null
            render()
        }

        // A widget with its own setup screen reports back through the activity
        viewModel.widgetConfigResult.observe(viewLifecycleOwner) { (resultCode, id) ->
            val widgetId = if (id > 0) id else pendingId
            if (widgetId != pendingId) return@observe
            if (resultCode == Activity.RESULT_OK) addWidget(widgetId) else cancelPending()
        }
    }

    override fun onStart() {
        super.onStart()
        host.startListening() // widgets update only while this page is open
        render()
    }

    override fun onStop() {
        host.stopListening()
        super.onStop()
    }

    // ------------------------------------------------------------------ grid

    private fun setEditing(on: Boolean) {
        editing = on
        if (!on) selectedId = null
        render()
    }

    private fun render() {
        val grid = binding.widgetGrid
        grid.clearTiles()

        // Forget widgets whose app was removed
        migrateGrid()
        val all = prefs.widgets
        val alive = all.filter { manager.getAppWidgetInfo(it.id) != null }
        all.filter { it !in alive }.forEach { host.deleteAppWidgetId(it.id) }

        // Widgets from before the grid existed have no spot yet: put them in the first free one
        val placed = alive.filter { it.x >= 0 }
        val unplaced = alive.filter { it.x < 0 }
        val entries = placed.toMutableList()
        val occupied = WidgetGridView(requireContext()).also { it.columns = grid.columns }
        placed.forEach { occupied.addTile(it.id, View(requireContext()), it.x, it.y, it.w, it.h) }
        unplaced.forEach {
            val w = it.w.coerceIn(1, grid.columns)
            val (x, y) = occupied.findFreeSpot(w, it.h)
            val entry = it.copy(x = x, y = y, w = w)
            occupied.addTile(entry.id, View(requireContext()), x, y, w, it.h)
            entries += entry
        }
        if (entries != all) prefs.widgets = entries.sortedBy { e -> alive.indexOfFirst { it.id == e.id } }

        entries.forEach { entry ->
            val info = manager.getAppWidgetInfo(entry.id)
            // Application context on purpose: an Activity context makes AppCompat swap ImageView for
            // AppCompatImageView inside the widget, and RemoteViews cannot drive that ("Couldn't add widget")
            val hostView = host.createView(requireContext().applicationContext, entry.id, info)
            applyMonochrome(hostView, entry.mono)
            grid.addTile(entry.id, hostView, entry.x, entry.y, entry.w, entry.h)
        }
        grid.editMode = editing
        binding.root.swipeEnabled = !editing
        grid.selectById(selectedId)

        val empty = entries.isEmpty()
        binding.widgetAddRow.visibility = if (empty && !editing) View.VISIBLE else View.GONE
        binding.bar.barAction.visibility = if (empty && !editing) View.GONE else View.VISIBLE
        binding.bar.barAction.setText(if (editing) R.string.widgets_done else R.string.widgets_edit)
        binding.editBar.visibility = if (editing) View.VISIBLE else View.GONE
        updateEditBar()
    }

    /** Saved positions are in cells. When the grid gets more columns, scale them (neighbours stay apart). */
    private fun migrateGrid() {
        val old = prefs.widgetGridColumns
        val now = Constants.WIDGET_GRID_COLUMNS
        if (old == now) return
        prefs.widgets = prefs.widgets.map {
            if (it.x < 0) it else {
                val x = it.x * now / old
                val y = it.y * now / old
                it.copy(x = x, y = y, w = ((it.x + it.w) * now / old - x).coerceAtLeast(1), h = ((it.y + it.h) * now / old - y).coerceAtLeast(1))
            }
        }
        prefs.widgetGridColumns = now
    }

    private fun updateEditBar() {
        val entry = prefs.widgets.firstOrNull { it.id == selectedId }
        binding.editMono.isEnabled = entry != null
        binding.editRemove.isEnabled = entry != null
        binding.editMono.alpha = if (entry != null) 1f else 0.4f
        binding.editRemove.alpha = if (entry != null) 1f else 0.4f
        // Grayscale chip looks pressed while it is on
        binding.editMono.setBackgroundResource(if (entry?.mono == true) R.drawable.bg_choice_chip_selected else R.drawable.bg_choice_chip)
    }

    private fun applyMonochrome(view: AppWidgetHostView, on: Boolean) {
        if (on) {
            val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }
            view.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
        } else view.setLayerType(View.LAYER_TYPE_NONE, null)
    }

    // ------------------------------------------------------------------ adding

    private fun pickProvider() {
        val providers = manager.installedProviders
            .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
            .filter { it.provider.packageName != BuildConfig.APPLICATION_ID }
        if (providers.isEmpty()) {
            requireContext().showToast(getString(R.string.widgets_none_found))
            return
        }
        val screenWidth = resources.displayMetrics.widthPixels
        WidgetPickerSheet(
            requireActivity(), getString(R.string.widgets_add), providers,
            sizeLabel = { info ->
                val (w, h) = binding.widgetGrid.cellsFor(info, screenWidth)
                "$w x $h"
            },
        ) { startAdd(it) }.show()
    }

    private fun startAdd(info: AppWidgetProviderInfo) {
        val id = host.allocateAppWidgetId()
        pendingId = id
        if (manager.bindAppWidgetIdIfAllowed(id, info.provider)) {
            afterBound(id)
        } else {
            // The phone asks once whether this launcher may show that widget
            bindLauncher.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            )
        }
    }

    private fun afterBound(id: Int) {
        val info = manager.getAppWidgetInfo(id)
        if (info == null) {
            cancelPending()
            return
        }
        if (info.configure != null)
            host.startAppWidgetConfigureActivityForResult(requireActivity(), id, 0, Constants.REQUEST_CODE_WIDGET_CONFIGURE, null)
        else addWidget(id)
    }

    private fun addWidget(id: Int) {
        pendingId = -1
        val info = manager.getAppWidgetInfo(id)
        val grid = binding.widgetGrid
        val screenWidth = resources.displayMetrics.widthPixels
        val (w, h) = if (info != null) grid.cellsFor(info, screenWidth) else Pair(2, 2)
        // Make sure the grid knows about the widgets that are already there
        val (x, y) = grid.findFreeSpot(w, h)
        prefs.widgets = prefs.widgets + Prefs.WidgetEntry(id, mono = false, x = x, y = y, w = w, h = h)
        // After adding, jump into edit mode with the new widget selected, so it can be resized right away
        editing = true
        selectedId = id
        render()
    }

    private fun cancelPending() {
        if (pendingId > 0) host.deleteAppWidgetId(pendingId)
        pendingId = -1
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
