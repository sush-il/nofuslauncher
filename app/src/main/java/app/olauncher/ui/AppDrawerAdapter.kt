package app.olauncher.ui

import android.os.UserHandle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Filter
import android.widget.Filterable
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.data.Constants
import app.olauncher.databinding.AdapterAppDrawerBinding
import app.olauncher.databinding.AdapterFolderRowBinding
import app.olauncher.databinding.AdapterPrivateSpaceHeaderBinding
import app.olauncher.helper.appLabelMatches
import app.olauncher.helper.formatAppTime
import app.olauncher.helper.themeColor

class AppDrawerAdapter(
    private var flag: Int,
    private val appLabelGravity: Int,
    private val appClickListener: (AppModel) -> Unit,
    private val appMenuListener: (AppModel) -> Unit,
    private val privateSpaceToggleListener: () -> Unit = {},
    private val privateSpaceSettingsListener: () -> Unit = {},
    private val folderClickListener: (AppModel.FolderRow) -> Unit = {},
) : ListAdapter<AppModel, RecyclerView.ViewHolder>(DIFF_CALLBACK), Filterable {

    companion object {
        const val VIEW_TYPE_APP = 0
        const val VIEW_TYPE_PRIVATE_HEADER = 1
        const val VIEW_TYPE_FOLDER = 2

        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<AppModel>() {
            override fun areItemsTheSame(oldItem: AppModel, newItem: AppModel): Boolean = when {
                oldItem is AppModel.App && newItem is AppModel.App ->
                    oldItem.appPackage == newItem.appPackage && oldItem.user == newItem.user

                oldItem is AppModel.PinnedShortcut && newItem is AppModel.PinnedShortcut ->
                    oldItem.identity == newItem.identity

                oldItem is AppModel.PrivateSpaceHeader && newItem is AppModel.PrivateSpaceHeader -> true

                oldItem is AppModel.FolderRow && newItem is AppModel.FolderRow -> oldItem.name == newItem.name

                else -> false
            }

            override fun areContentsTheSame(oldItem: AppModel, newItem: AppModel): Boolean =
                oldItem == newItem
        }
    }

    private var autoLaunch = true
    private var isBangSearch = false
    private var autoLaunchedQuery: String? = null
    var allowAutoLaunch = true
    private val appFilter = createAppFilter()
    private val myUserHandle = android.os.Process.myUserHandle()

    /** Today's foreground millis per package, or null to hide times. */
    private var usage: Map<String, Long>? = null

    fun setUsage(newUsage: Map<String, Long>?) {
        usage = newUsage
        if (itemCount > 0) notifyItemRangeChanged(0, itemCount)
    }

    var appsList: MutableList<AppModel> = mutableListOf()
    var appFilteredList: MutableList<AppModel> = mutableListOf()

    override fun getItemViewType(position: Int): Int {
        return when (appFilteredList.getOrNull(position)) {
            is AppModel.PrivateSpaceHeader -> VIEW_TYPE_PRIVATE_HEADER
            is AppModel.FolderRow -> VIEW_TYPE_FOLDER
            else -> VIEW_TYPE_APP
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            VIEW_TYPE_PRIVATE_HEADER -> PrivateSpaceHeaderViewHolder(
                AdapterPrivateSpaceHeaderBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
            )

            VIEW_TYPE_FOLDER -> FolderViewHolder(
                AdapterFolderRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            )

            else -> ViewHolder(
                AdapterAppDrawerBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        try {
            if (appFilteredList.isEmpty() || position == RecyclerView.NO_POSITION) return
            val appModel = appFilteredList[holder.bindingAdapterPosition]
            when (holder) {
                is PrivateSpaceHeaderViewHolder -> {
                    holder.bind(
                        appLabelGravity,
                        privateSpaceToggleListener,
                        privateSpaceSettingsListener,
                    )
                }

                is FolderViewHolder -> {
                    val folder = appModel as AppModel.FolderRow
                    val total = usage?.let { map -> folder.appIds.sumOf { map[it.substringBefore("|")] ?: 0L } }
                    holder.bind(folder, total, appLabelGravity, folderClickListener)
                }

                is ViewHolder -> {
                    holder.itemView.tag = appLabelGravity
                    holder.bind(
                        myUserHandle,
                        appModel,
                        appClickListener,
                        appMenuListener,
                        usage?.let { it[appModel.appPackage] ?: 0L },
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun getFilter(): Filter = this.appFilter

    private fun createAppFilter(): Filter {
        return object : Filter() {
            override fun performFiltering(charSearch: CharSequence?): FilterResults {
                isBangSearch = charSearch?.startsWith("!") ?: false
                autoLaunch = allowAutoLaunch && (charSearch?.startsWith(" ")?.not() ?: true)

                val appFilteredList = (if (charSearch.isNullOrBlank()) browseList()
                else appsList.filter { app ->
                    app !is AppModel.PrivateSpaceHeader && app !is AppModel.FolderRow && appLabelMatches(app.appLabel, charSearch)
                } as MutableList<AppModel>)

                val filterResults = FilterResults()
                filterResults.values = appFilteredList
                return filterResults
            }

            @Suppress("UNCHECKED_CAST")
            override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
                results?.values?.let {
                    val items = it as MutableList<AppModel>
                    appFilteredList = items
                    submitList(appFilteredList) {
                        autoLaunch(constraint?.toString())
                    }
                }
            }
        }
    }

    private fun autoLaunch(query: String?) {
        // App list refreshes re-run the current query, so launch only once until it changes
        if (query == autoLaunchedQuery) return
        autoLaunchedQuery = null
        try {
            if (itemCount == 1
                && autoLaunch
                && isBangSearch.not()
                && flag == Constants.FLAG_LAUNCH_APP
                && appFilteredList.isNotEmpty()
                && appFilteredList[0] !is AppModel.PrivateSpaceHeader
                // Skip the empty bottom-padding item, left alone when the app list is empty
                && appFilteredList[0].appPackage.isNotEmpty()
            ) {
                autoLaunchedQuery = query
                appClickListener(appFilteredList[0])
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /** Apps shown only while searching (e.g. apps inside a folder), not when just browsing the list. */
    private var hiddenWhenBrowsing: (AppModel) -> Boolean = { false }

    private fun browseList(): MutableList<AppModel> = appsList.filterNot(hiddenWhenBrowsing).toMutableList()

    fun setAppList(appsList: MutableList<AppModel>, hiddenWhenBrowsing: (AppModel) -> Boolean = { false }) {
        this.hiddenWhenBrowsing = hiddenWhenBrowsing
        // Add empty app for bottom padding in recyclerview and assign to list
        appsList.add(
            AppModel.App(
                appLabel = "",
                key = null,
                appPackage = "",
                activityClassName = "",
                isNew = false,
                user = android.os.Process.myUserHandle()
            )
        )
        this.appsList = appsList
        this.appFilteredList = browseList()
        submitList(appFilteredList)
    }

    fun launchFirstInList() {
        val first = appFilteredList.firstOrNull { it !is AppModel.PrivateSpaceHeader && it.appPackage.isNotEmpty() }
        if (first != null) appClickListener(first)
    }

    class FolderViewHolder(private val binding: AdapterFolderRowBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(
            folder: AppModel.FolderRow,
            totalMillis: Long?,
            labelGravity: Int,
            clickListener: (AppModel.FolderRow) -> Unit,
        ) = with(binding) {
            val title = SpannableStringBuilder(folder.name)
            if (totalMillis != null) {
                val start = title.length
                title.append("  ").append(formatAppTime(totalMillis))
                title.setSpan(RelativeSizeSpan(0.55f), start, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                title.setSpan(
                    ForegroundColorSpan(root.context.themeColor(R.attr.textOnSurfaceMuted)),
                    start, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            folderTitle.text = title
            folderTitle.gravity = labelGravity
            folderTitle.setOnClickListener { clickListener(folder) }
        }
    }

    class PrivateSpaceHeaderViewHolder(private val binding: AdapterPrivateSpaceHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(
            appLabelGravity: Int,
            toggleListener: () -> Unit,
            settingsListener: () -> Unit,
        ) = with(binding) {
            privateSpaceTitle.gravity = appLabelGravity
            privateSpaceTitle.setOnClickListener { toggleListener() }
            privateSpaceTitle.setOnLongClickListener {
                settingsListener()
                true
            }
        }
    }

    class ViewHolder(private val binding: AdapterAppDrawerBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(
            myUserHandle: UserHandle,
            appModel: AppModel,
            clickListener: (AppModel) -> Unit,
            menuListener: (AppModel) -> Unit,
            usageMillis: Long? = null,
        ) = with(binding) {
            val title = SpannableStringBuilder(appModel.appLabel)
            if (appModel.isNew) title.append(" ✦")
            if (usageMillis != null && appModel.appLabel.isNotEmpty()) {
                val start = title.length
                title.append("  ").append(formatAppTime(usageMillis))
                title.setSpan(RelativeSizeSpan(0.55f), start, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                title.setSpan(
                    ForegroundColorSpan(root.context.themeColor(R.attr.textOnSurfaceMuted)),
                    start, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            appTitle.text = title
            appTitle.gravity = appLabelGravityOf(root)
            otherProfileIndicator.isVisible = appModel.user != myUserHandle

            appTitle.setOnClickListener { clickListener(appModel) }
            appTitle.setOnLongClickListener {
                if (appModel.appPackage.isNotEmpty()) menuListener(appModel)
                true
            }
        }

        private fun appLabelGravityOf(root: View): Int = (root.tag as? Int) ?: android.view.Gravity.START
    }
}
