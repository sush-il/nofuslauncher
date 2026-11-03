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
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.result.contract.ActivityResultContracts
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
 * The widget page (swipe left on home). Hosts widgets from other apps, one per row, each in a rounded card
 * with an optional grayscale filter. Widgets only update while this page is on screen.
 */
class WidgetsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private lateinit var host: AppWidgetHost
    private lateinit var manager: AppWidgetManager
    private var _binding: FragmentWidgetsBinding? = null
    private val binding get() = _binding!!

    private var pendingId = -1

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

        binding.bar.pageTitle.setText(R.string.widgets_title)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }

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

    // ------------------------------------------------------------------ list

    private fun render() {
        val list = binding.widgetList
        list.removeAllViews()

        // Forget widgets whose app was removed
        val all = prefs.widgets
        val alive = all.filter { manager.getAppWidgetInfo(it.id) != null }
        if (alive.size != all.size) {
            all.filter { it !in alive }.forEach { host.deleteAppWidgetId(it.id) }
            prefs.widgets = alive
        }
        alive.forEach { list.addView(card(it)) }

        list.addView(SettingsRow(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setBackgroundResource(R.drawable.bg_settings_card)
            setIcon(R.drawable.ic_add)
            setTitle(getString(R.string.widgets_add))
            setSubtitle(getString(R.string.widgets_add_sub))
            setOnClickListener { pickProvider() }
        })
    }

    private fun card(entry: Prefs.WidgetEntry): View {
        val info = manager.getAppWidgetInfo(entry.id)
        val card = LayoutInflater.from(requireContext()).inflate(R.layout.item_widget_card, binding.widgetList, false)
        val holder = card.findViewById<FrameLayout>(R.id.widgetHolder)
        val density = resources.displayMetrics.density

        val hostView = host.createView(requireContext(), entry.id, info)
        applyMonochrome(hostView, entry.mono)
        val height = maxOf(info.minHeight, (80 * density).toInt())
        holder.addView(hostView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height))
        // Tell the widget how much room it has, so it can pick a layout
        holder.post {
            val widthDp = (holder.width / density).toInt()
            val heightDp = (height / density).toInt()
            hostView.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
        }
        card.findViewById<ImageView>(R.id.widgetMore).setOnClickListener { showOptions(entry, info) }
        return card
    }

    private fun applyMonochrome(view: AppWidgetHostView, on: Boolean) {
        if (on) {
            val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }
            view.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
        } else view.setLayerType(View.LAYER_TYPE_NONE, null)
    }

    private fun showOptions(entry: Prefs.WidgetEntry, info: AppWidgetProviderInfo) {
        val list = prefs.widgets
        val index = list.indexOfFirst { it.id == entry.id }
        val actions = mutableListOf<Pair<String, () -> Unit>>()
        actions += getString(if (entry.mono) R.string.widget_mono_on else R.string.widget_mono_off) to {
            prefs.widgets = list.map { if (it.id == entry.id) it.copy(mono = !it.mono) else it }
            render()
        }
        if (index > 0) actions += getString(R.string.widget_move_up) to { move(index, index - 1) }
        if (index < list.size - 1) actions += getString(R.string.widget_move_down) to { move(index, index + 1) }
        actions += getString(R.string.widget_remove) to {
            host.deleteAppWidgetId(entry.id)
            prefs.widgets = list.filterNot { it.id == entry.id }
            render()
        }
        ChoiceSheet(
            requireActivity(), info.loadLabel(requireContext().packageManager),
            actions.map { it.first }, checked = if (entry.mono) setOf(0) else emptySet(),
        ) { actions[it].second() }.show()
    }

    private fun move(from: Int, to: Int) {
        val list = prefs.widgets.toMutableList()
        list.add(to, list.removeAt(from))
        prefs.widgets = list
        render()
    }

    // ------------------------------------------------------------------ adding

    private fun pickProvider() {
        val pm = requireContext().packageManager
        val providers = manager.installedProviders
            .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
            .filter { it.provider.packageName != BuildConfig.APPLICATION_ID }
            .map { info ->
                val app = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                } catch (e: Exception) {
                    info.provider.packageName
                }
                Pair("$app · ${info.loadLabel(pm)}", info)
            }
            .sortedBy { it.first.lowercase() }
        if (providers.isEmpty()) {
            requireContext().showToast(getString(R.string.widgets_none_found))
            return
        }
        ChoiceSheet(requireActivity(), getString(R.string.widgets_add), providers.map { it.first }) { index ->
            startAdd(providers[index].second)
        }.show()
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
        prefs.widgets = prefs.widgets + Prefs.WidgetEntry(id, mono = false)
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
