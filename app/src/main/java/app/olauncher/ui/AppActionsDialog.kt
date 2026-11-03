package app.olauncher.ui

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.databinding.DialogAppActionsBinding
import app.olauncher.helper.formatAppTime
import app.olauncher.helper.hideKeyboard
import app.olauncher.helper.showKeyboard

/** What each button in the app sheet does. Left to the screen that owns the app list. */
class AppActions(
    val addToHome: ((anchor: View) -> Unit)?,
    val hide: (() -> Unit)?,
    val hideLabel: Int,
    val folder: ((anchor: View) -> Unit)?,
    val folderLabel: Int,
    val screenTime: (() -> Unit)?,
    val info: (() -> Unit)?,
    val uninstall: (() -> Unit)?,
    val uninstallLabel: Int,
    val rename: (String) -> Unit,
    /** Home screen sheet only. */
    val removeFromHome: (() -> Unit)? = null,
    val changeApp: (() -> Unit)? = null,
    val rearrange: (() -> Unit)? = null,
)

/** Bottom sheet shown when you long-press an app in the drawer. */
class AppActionsDialog(
    private val activity: Activity,
    private val app: AppModel,
    private val usageToday: Long?,
    private val actions: AppActions,
) : Dialog(activity) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val binding = DialogAppActionsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.onProgress = { window?.setDimAmount(0.55f * (1f - it)) }
        binding.root.onDismiss = {
            window?.setWindowAnimations(0) // already slid out by hand
            dismiss()
        }

        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.BOTTOM)
            setWindowAnimations(R.style.SheetAnimation)
            setDimAmount(0.55f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        binding.appName.text = app.appLabel
        binding.appPackage.text = app.appPackage
        binding.usagePill.isVisible = usageToday != null
        usageToday?.let { binding.usageText.text = context.getString(R.string.app_time_today, formatAppTime(it)) }

        // Pencil: turn the name into a text field; done saves the new label
        fun finishRename() {
            val label = binding.appRenameInput.text.toString().trim()
            binding.appRenameInput.hideKeyboard()
            if (label.isNotBlank()) actions.rename(label)
            dismiss()
        }
        binding.appRenameButton.setOnClickListener {
            binding.appName.visibility = View.GONE
            binding.appRenameInput.visibility = View.VISIBLE
            binding.appRenameInput.setText(app.appLabel)
            binding.appRenameInput.setSelectAllOnFocus(true)
            binding.appRenameInput.requestFocus()
            binding.appRenameInput.showKeyboard()
        }
        binding.appRenameInput.setOnEditorActionListener { _, code, _ ->
            if (code == EditorInfo.IME_ACTION_DONE) finishRename()
            true
        }

        fun addRow(@DrawableRes icon: Int, label: String, onClick: (View) -> Unit) {
            val row = SettingsRow(context).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setIcon(icon)
                asAction(label)
                setOnClickListener { onClick(this) }
            }
            binding.actions.addView(row)
        }
        // Actions that open their own picker keep the sheet until a choice is made
        fun close(block: () -> Unit): (View) -> Unit = { dismiss(); block() }

        actions.removeFromHome?.let { f -> addRow(R.drawable.ic_nav_star, context.getString(R.string.sheet_remove_from_home), close(f)) }
        actions.changeApp?.let { f -> addRow(R.drawable.ic_nav_apps, context.getString(R.string.sheet_change_app), close(f)) }
        actions.addToHome?.let { f -> addRow(R.drawable.ic_nav_star, context.getString(R.string.sheet_add_to_home)) { f(it) } }
        actions.hide?.let { f -> addRow(R.drawable.ic_nav_eye_off, context.getString(actions.hideLabel), close(f)) }
        actions.folder?.let { f -> addRow(R.drawable.ic_nav_folder_add, context.getString(actions.folderLabel)) { f(it) } }
        actions.rearrange?.let { f -> addRow(R.drawable.ic_nav_reorder, context.getString(R.string.sheet_rearrange), close(f)) }
        actions.screenTime?.let { f -> addRow(R.drawable.ic_nav_hourglass, context.getString(R.string.sheet_screen_time), close(f)) }
        actions.info?.let { f -> addRow(R.drawable.ic_nav_info, context.getString(R.string.sheet_app_info), close(f)) }
        actions.uninstall?.let { f -> addRow(R.drawable.ic_nav_trash, context.getString(actions.uninstallLabel), close(f)) }
    }
}
