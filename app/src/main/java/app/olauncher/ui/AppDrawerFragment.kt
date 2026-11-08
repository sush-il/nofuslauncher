package app.olauncher.ui

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.text.Spannable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import androidx.appcompat.widget.SearchView
import androidx.core.os.bundleOf
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.RecyclerView.Recycler
import app.olauncher.BuildConfig
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.AppFolder
import app.olauncher.data.AppModel
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentAppDrawerBinding
import app.olauncher.helper.appUsagePermissionGranted
import app.olauncher.helper.FolderMenu
import app.olauncher.helper.deletePinnedShortcut
import app.olauncher.helper.openScreenTimeApp
import app.olauncher.helper.dpToPx
import app.olauncher.helper.hideKeyboard
import app.olauncher.helper.wallpaperActive
import app.olauncher.helper.isEinkDisplay
import app.olauncher.helper.isSystemApp
import app.olauncher.helper.openAppInfo
import app.olauncher.helper.openSearch
import app.olauncher.helper.openUrl
import app.olauncher.helper.showKeyboard
import app.olauncher.helper.showToast
import app.olauncher.helper.uninstall

class AppDrawerFragment : BaseFragment() {


    private lateinit var prefs: Prefs
    private lateinit var adapter: AppDrawerAdapter
    private lateinit var linearLayoutManager: LinearLayoutManager
    private var searchTextView: TextView? = null
    private var cachedIsCjkKeyboard: Boolean? = null
    private lateinit var letterDecoration: AppLetterDecoration
    private var letterPositions: Map<String, Int> = emptyMap()

    private var flag = Constants.FLAG_LAUNCH_APP
    private var openFolder: String? = null
    private var folderSheet: FolderSheetDialog? = null
    private var canRename = false
    private var sheet: AppActionsDialog? = null
    private var currentAppList: List<AppModel>? = null
    private var currentPrivateSpaceApps: List<AppModel>? = null
    private var currentPrivateSpaceLocked: Boolean = true
    private var currentPrivateSpaceAvailable: Boolean = false

    private val viewModel: MainViewModel by activityViewModels()
    private var _binding: FragmentAppDrawerBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAppDrawerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        arguments?.let {
            flag = it.getInt(Constants.Key.FLAG, Constants.FLAG_LAUNCH_APP)
            canRename = it.getBoolean(Constants.Key.RENAME, false)
        }

        // The shaded drawer background is only for readability over a wallpaper.
        // Solid color mode: paint the drawer the same color as the window so it covers home while it slides up.
        // Wallpaper mode: transparent, or the soft shade when "transparent drawer" is off.
        if (!prefs.wallpaperActive())
            binding.root.setBackgroundColor(app.olauncher.helper.SolidColors.colors[app.olauncher.helper.solidColorIndex(requireContext(), prefs)])
        else if (prefs.transparentAppDrawer) binding.root.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        initViews()
        initSearch()
        initAdapter()
        initObservers()
        initClickListeners()
    }

    private fun initViews() {
        if (flag == Constants.FLAG_HIDDEN_APPS)
            binding.search.queryHint = getString(R.string.hidden_apps)
        else if (flag in Constants.FLAG_SET_HOME_APP_1..Constants.FLAG_SET_CALENDAR_APP)
            binding.search.queryHint = "Please select an app"
        try {
            searchTextView = binding.search.findViewById(R.id.search_src_text)
            searchTextView?.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun initSearch() {
        binding.search.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                if (query?.startsWith("!") == true)
                    requireContext().openUrl(Constants.URL_DUCK_SEARCH + query.replace(" ", "%20"))
                else if (adapter.itemCount == 0)
                    requireContext().openSearch(query?.trim())
                else
                    adapter.launchFirstInList()
                return true
            }

            override fun onQueryTextChange(newText: String): Boolean {
                try {
                    adapter.allowAutoLaunch = !isSearchComposing()
                    adapter.filter.filter(newText)
                    val browsing = newText.isBlank()
                    letterDecoration.enabled = browsing
                    binding.alphabetRail.visibility = if (browsing) View.VISIBLE else View.INVISIBLE
                    binding.appRename.visibility =
                        if (canRename && newText.isNotBlank()) View.VISIBLE else View.GONE
                    return true
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                return false
            }
        })
    }

    private fun isSearchComposing(): Boolean {
        val text = searchTextView?.text
        if (text !is Spannable) return false
        val start = BaseInputConnection.getComposingSpanStart(text)
        val end = BaseInputConnection.getComposingSpanEnd(text)
        if (start !in 0 until end) return false
        return isCjkKeyboard()
    }

    private fun isCjkKeyboard(): Boolean {
        cachedIsCjkKeyboard?.let { return it }
        val result = try {
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            val subtype = imm.currentInputMethodSubtype
            val language = when {
                subtype == null -> ""
                subtype.languageTag.isNotEmpty() -> subtype.languageTag // e.g. "zh-CN", "ja-JP", "en-US"
                else -> subtype.locale // deprecated fallback, e.g. "zh_CN"
            }
            language.startsWith("zh") || language.startsWith("ja") || language.startsWith("ko")
        } catch (e: Exception) {
            false
        }
        cachedIsCjkKeyboard = result
        return result
    }

    private fun initAdapter() {
        adapter = AppDrawerAdapter(
            flag,
            prefs.appLabelAlignment,
            appClickListener = { appModel -> onAppClicked(appModel) },
            appMenuListener = { appModel -> showAppMenu(appModel) },
            privateSpaceToggleListener = {
                viewModel.togglePrivateSpaceLock()
            },
            privateSpaceSettingsListener = {
                viewModel.openPrivateSpaceSettings()
                findNavController().popBackStack(R.id.mainFragment, false)
            },
            folderClickListener = { folder -> openFolderSheet(folder.name) },
        )

        linearLayoutManager = object : LinearLayoutManager(requireContext()) {
            override fun scrollVerticallyBy(
                dx: Int,
                recycler: Recycler,
                state: RecyclerView.State,
            ): Int {
                val scrollRange = super.scrollVerticallyBy(dx, recycler, state)
                val overScroll = dx - scrollRange
                if (overScroll < -10 && binding.recyclerView.scrollState == RecyclerView.SCROLL_STATE_DRAGGING)
                    closeDrawer()
                return scrollRange
            }
        }

        binding.recyclerView.layoutManager = linearLayoutManager
        binding.recyclerView.adapter = adapter
        letterDecoration = AppLetterDecoration(adapter, binding.recyclerView)
        binding.recyclerView.addItemDecoration(letterDecoration)
        initRail()
        binding.recyclerView.addOnScrollListener(getRecyclerViewOnScrollListener())
        binding.recyclerView.itemAnimator = null
        if (requireContext().isEinkDisplay())
            binding.recyclerView.overScrollMode = View.OVER_SCROLL_NEVER
    }

    private fun onAppClicked(appModel: AppModel) {
        // Picking an app for a home slot: not one that is already on home in another slot
        if (flag in Constants.FLAG_SET_HOME_APP_1..Constants.FLAG_SET_HOME_APP_8 && appModel.appPackage.isNotEmpty() &&
            prefs.homeSlotOf(appModel.appPackage, appModel.user.toString(), ignoreSlot = flag) != 0
        ) {
            requireContext().showToast(getString(R.string.already_on_home))
            return
        }
        // Opening this launcher itself would just land on home, so show its settings instead
        if (flag == Constants.FLAG_LAUNCH_APP && appModel.appPackage == BuildConfig.APPLICATION_ID) {
            folderSheet?.dismiss()
            findNavController().navigate(R.id.action_appListFragment_to_settingsFragment2)
            return
        }
        folderSheet?.dismiss()
        viewModel.selectedApp(appModel, flag)
        if (flag == Constants.FLAG_LAUNCH_APP || flag == Constants.FLAG_HIDDEN_APPS)
            findNavController().popBackStack(R.id.mainFragment, false)
        else
            closeDrawer()
    }

    // Tapping a folder: its apps slide up from the bottom.
    private fun openFolderSheet(name: String) {
        openFolder = name
        folderSheet?.dismiss()
        val sheet = FolderSheetDialog(
            requireActivity(), name, appsInFolder(name),
            usageOf = { app -> if (usageShown()) viewModel.appUsageToday.value?.get(app.appPackage) ?: 0L else null },
            onApp = { onAppClicked(it) },
            onAppLong = { showAppMenu(it) },
            onEdit = {
                folderSheet?.dismiss()
                findNavController().navigate(
                    R.id.action_appList_to_folderEdit,
                    bundleOf(Constants.Key.FOLDER_NAME to name)
                )
            },
        )
        sheet.setOnDismissListener {
            if (folderSheet === sheet) {
                folderSheet = null
                openFolder = null
            }
        }
        folderSheet = sheet
        sheet.show()
    }

    private fun appsInFolder(name: String): List<AppModel> {
        val ids = prefs.folders.firstOrNull { it.name == name }?.apps ?: return emptyList()
        return currentAppList.orEmpty().filter { AppFolder.appId(it.appPackage, it.user) in ids }
            .sortedBy { it.appLabel.lowercase() }
    }

    // Long press on an app: the bottom sheet with its actions.
    private fun showAppMenu(appModel: AppModel) {
        if (flag != Constants.FLAG_LAUNCH_APP && flag != Constants.FLAG_HIDDEN_APPS) return
        val ctx = requireContext()
        val isApp = appModel is AppModel.App
        val inFolder = openFolder != null
        val launching = flag == Constants.FLAG_LAUNCH_APP
        val onHomeSlot = prefs.homeSlotOf(appModel.appPackage, appModel.user.toString())

        val usage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && ctx.appUsagePermissionGranted())
            viewModel.appUsageToday.value?.get(appModel.appPackage) ?: 0L
        else null

        val actions = AppActions(
            // An app can only be on the home screen once: if it already is, the button removes it instead
            addToHome = if (launching && onHomeSlot == 0) { _ -> addToHome(appModel) } else null,
            removeFromHome = if (launching && onHomeSlot != 0) ({
                prefs.setHomeApp(onHomeSlot, "", "", "", "")
                prefs.compactHomeApps()
                viewModel.refreshHome(false)
                requireContext().showToast(getString(R.string.removed_from_home))
            }) else null,
            hide = if (isApp) ({ hideApp(appModel) }) else null,
            hideLabel = if (flag == Constants.FLAG_HIDDEN_APPS) R.string.sheet_unhide_app else R.string.sheet_hide_app,
            folder = if (launching && isApp) { anchor -> showFolderPicker(appModel, anchor) } else null,
            folderLabel = when {
                inFolder -> R.string.sheet_remove_from_folder
                prefs.folders.isEmpty() -> R.string.sheet_create_folder
                else -> R.string.sheet_add_to_folder
            },
            screenTime = if (isApp) ({ openScreenTimeApp() }) else null,
            info = if (isApp) ({
                openAppInfo(ctx, appModel.user, appModel.appPackage)
                findNavController().popBackStack(R.id.mainFragment, false)
            }) else null,
            uninstall = ({ uninstallApp(appModel) }),
            uninstallLabel = if (appModel is AppModel.PinnedShortcut) R.string.sheet_remove_shortcut else R.string.sheet_uninstall,
            rename = { label ->
                val identifier = when (appModel) {
                    is AppModel.PinnedShortcut -> appModel.identity
                    is AppModel.App -> appModel.appPackage
                    else -> return@AppActions
                }
                prefs.setAppRenameLabel(identifier, label)
                viewModel.getAppList()
            },
        )
        if (usage != null) viewModel.getTodaysAppUsage()
        sheet?.dismiss()
        sheet = AppActionsDialog(requireActivity(), appModel, usage, actions).also { it.show() }
    }

    // "Add to home" puts the app at the end of the home list. Order is changed with "Rearrange apps".
    private fun addToHome(appModel: AppModel) {
        prefs.compactHomeApps()
        val slot = prefs.readHomeSlots().size + 1
        sheet?.dismiss()
        if (slot > 8) {
            requireContext().showToast(getString(R.string.home_full))
            return
        }
        viewModel.selectedApp(appModel, slot) // FLAG_SET_HOME_APP_n equals the slot number
        if (slot > prefs.homeAppsNum) prefs.homeAppsNum = slot
        viewModel.refreshHome(true)
        requireContext().showToast(getString(R.string.added_to_home))
    }

    private fun openScreenTimeApp() {
        if (requireContext().openScreenTimeApp()) findNavController().popBackStack(R.id.mainFragment, false)
    }

    private fun uninstallApp(appModel: AppModel) {
        val ctx = requireContext()
        when (appModel) {
            is AppModel.PrivateSpaceHeader, is AppModel.FolderRow -> {}
            is AppModel.PinnedShortcut ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                    ctx.deletePinnedShortcut(
                        packageName = appModel.appPackage,
                        shortcutIdToDelete = appModel.shortcutId,
                        user = appModel.user,
                    )
                }

            is AppModel.App -> {
                if (appModel.user != Process.myUserHandle()) {
                    openAppInfo(ctx, appModel.user, appModel.appPackage)
                } else if (ctx.isSystemApp(appModel.appPackage, appModel.user)) {
                    ctx.showToast(getString(R.string.system_app_cannot_delete))
                    openAppInfo(ctx, appModel.user, appModel.appPackage)
                } else {
                    ctx.uninstall(appModel.appPackage)
                }
            }
        }
        viewModel.getAppList()
    }

    private fun hideApp(appModel: AppModel) {
        val position = adapter.appFilteredList.indexOf(appModel)
        if (position < 0) return
        adapter.appFilteredList.removeAt(position)
        adapter.notifyItemRemoved(position)
        adapter.appsList.remove(appModel)

        val newSet = mutableSetOf<String>()
        newSet.addAll(prefs.hiddenApps)
        val key = appModel.appPackage + "|" + appModel.user.toString()
        if (flag == Constants.FLAG_HIDDEN_APPS) newSet.remove(key) else newSet.add(key)

        prefs.hiddenApps = newSet
        if (newSet.isEmpty()) closeDrawer()
        if (prefs.firstHide) {
            prefs.firstHide = false
            requireContext().showToast(getString(R.string.hidden_apps_hint))
        }
        viewModel.getAppList()
        viewModel.getHiddenApps()
    }

    // Folder button: pick a folder to add the app to (a tick means it is already in it).
    private fun showFolderPicker(appModel: AppModel, anchor: View) {
        val id = AppFolder.appId(appModel.appPackage, appModel.user)
        val current = openFolder
        if (current != null) {
            // Inside a folder this button removes the app.
            updateFolder(current) { it - id }
            requireContext().showToast(getString(R.string.folder_removed, current))
            sheet?.dismiss()
            return
        }
        FolderMenu.show(
            requireActivity(), prefs, appModel,
            onToggle = { name, added ->
                sheet?.dismiss()
                updateCombinedAppList()
                folderSheet?.submit(appsInFolder(name))
                requireContext().showToast(getString(if (added) R.string.folder_added else R.string.folder_removed, name))
            },
            onNewFolder = { appId ->
                sheet?.dismiss()
                findNavController().navigate(R.id.action_appList_to_folderEdit, bundleOf(Constants.Key.PRESELECT_APP to appId))
            },
        )
    }

    private fun updateFolder(name: String, change: (Set<String>) -> Set<String>) {
        prefs.folders = prefs.folders.map { if (it.name == name) it.copy(apps = change(it.apps)) else it }
        updateCombinedAppList()
        folderSheet?.submit(appsInFolder(name))
    }

    // A-Z strip: jumps to the first app of a letter. The gear opens settings.
    private fun initRail() {
        adapter.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
            override fun onChanged() = refreshRail()
            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) = refreshRail()
            override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) = refreshRail()
            override fun onItemRangeMoved(fromPosition: Int, toPosition: Int, itemCount: Int) = refreshRail()
            override fun onItemRangeChanged(positionStart: Int, itemCount: Int) = refreshRail()
        })
        binding.alphabetRail.onLetterSelected = { letter ->
            letterPositions[letter]?.let { linearLayoutManager.scrollToPositionWithOffset(it, 0) }
        }
        applyStripSettings()
        binding.drawerSettings.visibility = if (flag == Constants.FLAG_LAUNCH_APP) View.VISIBLE else View.GONE
        binding.drawerSettings.setOnClickListener {
            findNavController().navigate(R.id.action_appListFragment_to_settingsFragment2)
        }
    }

    // A-Z strip: on or off, and which side. The list leaves room on that side.
    private fun applyStripSettings() {
        val container = binding.railContainer
        val room = if (prefs.showAzStrip) 44.dpToPx() else 0
        val onLeft = prefs.stripOnLeft
        container.visibility = if (prefs.showAzStrip) View.VISIBLE else View.GONE
        (container.layoutParams as android.widget.FrameLayout.LayoutParams).gravity =
            if (onLeft) Gravity.START else Gravity.END
        val list = binding.recyclerView
        list.setPaddingRelative(if (onLeft) room else 0, list.paddingTop, if (onLeft) 0 else room, list.paddingBottom)
    }

    private fun refreshRail() {
        val positions = linkedMapOf<String, Int>()
        for (i in adapter.appFilteredList.indices) {
            val letter = letterDecoration.letterAt(i) ?: continue
            if (letter.length > 1) continue // "FOLDERS" is a header, not a letter to jump to
            positions.putIfAbsent(letter, i)
        }
        letterPositions = positions
        binding.alphabetRail.letters = positions.keys.toList()
        binding.recyclerView.invalidateItemDecorations()
    }

    private fun initObservers() {
        viewModel.firstOpen.observe(viewLifecycleOwner) {
        }
        viewModel.appUsageToday.observe(viewLifecycleOwner) {
            adapter.setUsage(if (usageShown()) it else null)
        }
        if (flag == Constants.FLAG_HIDDEN_APPS) {
            viewModel.hiddenApps.observe(viewLifecycleOwner) {
                it?.let {
                    adapter.setAppList(it.toMutableList())
                }
            }
        } else {
            viewModel.appList.observe(viewLifecycleOwner) {
                currentAppList = it
                updateCombinedAppList()
            }
            if (flag == Constants.FLAG_LAUNCH_APP) {
                viewModel.privateSpaceAvailable.observe(viewLifecycleOwner) {
                    currentPrivateSpaceAvailable = it
                    updateCombinedAppList()
                }
                viewModel.privateSpaceLocked.observe(viewLifecycleOwner) {
                    currentPrivateSpaceLocked = it
                    updateCombinedAppList()
                }
                viewModel.privateSpaceApps.observe(viewLifecycleOwner) {
                    currentPrivateSpaceApps = it
                    updateCombinedAppList()
                }
            }
        }
    }

    private fun updateCombinedAppList() {
        val allApps = currentAppList ?: return
        val folders = prefs.folders
        // Apps that live in a folder are left out of the main list unless the user wants them in both places
        val inFolders = folders.flatMapTo(HashSet()) { it.apps }
        val hideFoldered = flag == Constants.FLAG_LAUNCH_APP && !prefs.showFolderAppsInList && inFolders.isNotEmpty()
        // Foldered apps stay in the list but are hidden while browsing, so search still finds them
        val combined = allApps.toMutableList()
        if (flag == Constants.FLAG_LAUNCH_APP)
            combined.addAll(0, folders.sortedBy { it.name.lowercase() }.map { AppModel.FolderRow(it.name, it.apps) })

        if (flag == Constants.FLAG_LAUNCH_APP && currentPrivateSpaceAvailable) {
            combined.add(AppModel.PrivateSpaceHeader(isLocked = currentPrivateSpaceLocked))
            if (!currentPrivateSpaceLocked) {
                currentPrivateSpaceApps?.let { combined.addAll(it) }
            }
        }

        adapter.setAppList(combined) {
            hideFoldered && it is AppModel.App && AppFolder.appId(it.appPackage, it.user) in inFolders
        }
        adapter.filter.filter(binding.search.query)
    }

    private fun initClickListeners() {
        binding.appRename.setOnClickListener {
            val name = binding.search.query.toString().trim()
            if (name.isEmpty()) {
                requireContext().showToast(getString(R.string.type_a_new_app_name_first))
                binding.search.showKeyboard()
                return@setOnClickListener
            }

            when (flag) {
                Constants.FLAG_SET_HOME_APP_1 -> prefs.appName1 = name
                Constants.FLAG_SET_HOME_APP_2 -> prefs.appName2 = name
                Constants.FLAG_SET_HOME_APP_3 -> prefs.appName3 = name
                Constants.FLAG_SET_HOME_APP_4 -> prefs.appName4 = name
                Constants.FLAG_SET_HOME_APP_5 -> prefs.appName5 = name
                Constants.FLAG_SET_HOME_APP_6 -> prefs.appName6 = name
                Constants.FLAG_SET_HOME_APP_7 -> prefs.appName7 = name
                Constants.FLAG_SET_HOME_APP_8 -> prefs.appName8 = name
            }
            closeDrawer()
        }
    }

    private fun getRecyclerViewOnScrollListener(): RecyclerView.OnScrollListener {
        return object : RecyclerView.OnScrollListener() {

            var onTop = false

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                when (newState) {

                    RecyclerView.SCROLL_STATE_DRAGGING -> {
                        onTop = !recyclerView.canScrollVertically(-1)
                        if (onTop)
                            binding.search.hideKeyboard()
                    }

                    RecyclerView.SCROLL_STATE_IDLE -> {
                        if (!recyclerView.canScrollVertically(1))
                            binding.search.hideKeyboard()
                        else if (!recyclerView.canScrollVertically(-1))
                            if (!onTop && isRemoving.not())
                                binding.search.showKeyboard(prefs.autoShowKeyboard)
                    }
                }
            }
        }
    }

    // Pops only the drawer. A plain popBackStack() from a late overscroll frame could pop the
    // home screen too, leaving a drawer that auto-launch and back can't close (#766)
    private fun closeDrawer() = findNavController().popBackStack(R.id.appListFragment, true)

    private fun usageShown() = prefs.showAppUsage && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            requireContext().appUsagePermissionGranted()

    override fun onStart() {
        super.onStart()
        if (usageShown()) viewModel.getTodaysAppUsage()
        adapter.setUsage(if (usageShown()) viewModel.appUsageToday.value else null)
        cachedIsCjkKeyboard = null
        binding.search.showKeyboard(prefs.autoShowKeyboard)
    }

    override fun onStop() {
        binding.search.hideKeyboard()
        super.onStop()
    }

    override fun onDestroyView() {
        folderSheet?.dismiss()
        folderSheet = null
        sheet?.dismiss()
        sheet = null
        super.onDestroyView()
        searchTextView = null
        _binding = null
    }
}
