package app.olauncher.ui

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.databinding.DialogFolderSheetBinding
import app.olauncher.helper.formatAppTime
import app.olauncher.helper.themeColor

/**
 * A folder, shown as a sheet that slides up from the bottom. It is only as tall as its apps need
 * (up to about half the screen, then it scrolls) and can be dragged down to close.
 */
class FolderSheetDialog(
    private val activity: Activity,
    private val folderName: String,
    private var apps: List<AppModel>,
    private val usageOf: (AppModel) -> Long?,
    private val onApp: (AppModel) -> Unit,
    private val onAppLong: (AppModel) -> Unit,
    private val onEdit: () -> Unit,
) : Dialog(activity) {

    private lateinit var binding: DialogFolderSheetBinding
    private val adapter = AppsAdapter()
    private val density = activity.resources.displayMetrics.density

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        binding = DialogFolderSheetBinding.inflate(LayoutInflater.from(context))
        setContentView(binding.root)

        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.BOTTOM)
            setWindowAnimations(R.style.SheetAnimation)
            setDimAmount(0.55f)
        }
        binding.root.onProgress = { window?.setDimAmount(0.55f * (1f - it)) }
        binding.root.onDismiss = {
            window?.setWindowAnimations(0)
            dismiss()
        }
        binding.root.canDragDown = { !binding.folderApps.canScrollVertically(-1) }

        binding.folderTitle.text = folderName
        binding.folderEdit.setOnClickListener { onEdit() }
        binding.folderApps.layoutManager = LinearLayoutManager(context)
        binding.folderApps.adapter = adapter
        render()
    }

    /** Refresh after an app was added to or removed from the folder. */
    fun submit(newApps: List<AppModel>) {
        apps = newApps
        if (isShowing) render()
    }

    private fun render() {
        binding.folderCount.text = apps.size.toString()
        binding.folderEmpty.isVisible = apps.isEmpty()
        binding.folderApps.isVisible = apps.isNotEmpty()
        // Grow with the number of apps, up to about half the screen, then scroll
        val screen = activity.resources.displayMetrics.heightPixels
        val maxList = (screen * 0.5f - 120 * density).toInt()
        // At least four rows tall, so a folder with two apps still opens high enough to reach comfortably
        val rows = maxOf(apps.size, 4)
        binding.folderApps.layoutParams.height = minOf((rows * 56 * density).toInt(), maxList)
        binding.folderApps.requestLayout()
        adapter.notifyDataSetChanged()
    }

    private inner class AppsAdapter : RecyclerView.Adapter<AppsAdapter.Holder>() {
        inner class Holder(val label: TextView) : RecyclerView.ViewHolder(label)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
            LayoutInflater.from(parent.context).inflate(R.layout.item_sheet_app, parent, false) as TextView
        )

        override fun getItemCount() = apps.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val app = apps[position]
            val text = SpannableStringBuilder(app.appLabel)
            usageOf(app)?.let { millis ->
                val start = text.length
                text.append("  ").append(formatAppTime(millis))
                text.setSpan(RelativeSizeSpan(0.55f), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                text.setSpan(
                    ForegroundColorSpan(holder.label.context.themeColor(R.attr.textOnSurfaceMuted)),
                    start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            holder.label.text = text
            holder.label.setOnClickListener { onApp(app) }
            holder.label.setOnLongClickListener { onAppLong(app); true }
        }
    }
}
