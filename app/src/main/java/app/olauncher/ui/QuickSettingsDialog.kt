package app.olauncher.ui

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import app.olauncher.data.Prefs
import app.olauncher.databinding.DialogQuickSettingsBinding
import app.olauncher.helper.applyThemeChoice

/** Bottom sheet shown on a long press of the home screen: theme circles and shortcuts to settings pages. */
class QuickSettingsDialog(
    private val activity: Activity,
    private val prefs: Prefs,
    private val animate: Boolean = true,
    private val openPage: (destinationId: Int) -> Unit,
) : Dialog(activity) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val binding = DialogQuickSettingsBinding.inflate(layoutInflater)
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
            setWindowAnimations(if (animate) app.olauncher.R.style.SheetAnimation else 0) // quick slide up
            setDimAmount(0.55f)
        }

        binding.themeSlot.addView(ThemeCirclesView(context).apply {
            options = ThemeCirclesView.themeOptions()
            selected = prefs.themeChoice
            onSelected = {
                val (x, y) = centerOnScreen(it)
                dismiss()
                applyThemeChoice(activity, prefs, it, x, y, reopenQuickSettings = true)
            }
        })

        fun go(destination: Int) {
            dismiss()
            openPage(destination)
        }
        binding.tileWallpaper.setOnClickListener { go(app.olauncher.R.id.wallpaperSettingsFragment) }
        binding.tileHome.setOnClickListener { go(app.olauncher.R.id.homeSettingsFragment) }
        binding.tileDrawer.setOnClickListener { go(app.olauncher.R.id.drawerSettingsFragment) }
        binding.tileSettings.setOnClickListener { go(app.olauncher.R.id.settingsFragment) }
    }
}
