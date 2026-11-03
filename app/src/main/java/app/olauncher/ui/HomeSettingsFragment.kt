package app.olauncher.ui

import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.DialogTextSizeBinding
import app.olauncher.databinding.FragmentSettingsHomeBinding
import app.olauncher.helper.OlDialog
import app.olauncher.helper.appUsagePermissionGranted
import app.olauncher.helper.createDialog
import app.olauncher.helper.hideStatusBar
import app.olauncher.helper.isTablet
import app.olauncher.helper.showPopupMenu
import app.olauncher.helper.showStatusBar
import app.olauncher.helper.showToast

/** Home screen options: how many apps, clock/date, alignment, status bar, text. */
class HomeSettingsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private var _binding: FragmentSettingsHomeBinding? = null
    private val binding get() = _binding!!
    private var dialog: OlDialog? = null
    private var pendingTextSizeScale = -1f

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
        viewModel.isOlauncherDefault()

        binding.bar.pageTitle.setText(R.string.settings_home_title)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }

        populateAll()
        binding.rowHomeApps.setOnClickListener { showHomeAppsNumMenu(it) }
        binding.rowDateTime.setOnClickListener { showDateTimeMenu(it) }
        binding.rowAlignment.setOnClickListener { showAlignmentMenu(it) }
        binding.rowTextSize.setOnClickListener { showTextSizeDialog() }
        binding.rowTypography.setOnClickListener { findNavController().navigate(R.id.action_homeSettings_to_fonts) }

        // Set the switch state first, then listen, so the initial value does not fire the listener.
        binding.rowStatusBar.isChecked = prefs.showStatusBar
        binding.rowStatusBar.setOnCheckedChangeListener { on ->
            prefs.showStatusBar = on
            if (on) requireActivity().window.showStatusBar() else requireActivity().window.hideStatusBar()
        }
        binding.rowDotMatrix.isChecked = prefs.dotMatrixClock
        binding.rowDotMatrix.setOnCheckedChangeListener { on ->
            prefs.dotMatrixClock = on
            viewModel.toggleDateTime() // makes home redraw the clock and date
        }
        binding.rowDots.isChecked = prefs.homeAppDots
        binding.rowDots.setOnCheckedChangeListener { on ->
            prefs.homeAppDots = on
            viewModel.refreshHome(false)
        }
        // Per-app time needs "usage access", which exists from Android 10 on.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            binding.rowAppUsage.visibility = View.GONE
            binding.rowTotalTime.visibility = View.GONE
        }
        binding.rowTotalTime.isChecked = prefs.showTotalScreenTime
        binding.rowTotalTime.setOnCheckedChangeListener { on ->
            prefs.showTotalScreenTime = on
            if (on && !requireContext().appUsagePermissionGranted())
                viewModel.showDialog.postValue(Constants.Dialog.DIGITAL_WELLBEING) // asks for usage access
            viewModel.refreshHome(false)
        }
        binding.rowAppUsage.isChecked = prefs.showAppUsage
        binding.rowAppUsage.setOnCheckedChangeListener { on ->
            prefs.showAppUsage = on
            if (on && !requireContext().appUsagePermissionGranted())
                viewModel.showDialog.postValue(Constants.Dialog.DIGITAL_WELLBEING) // asks for usage access
            viewModel.refreshHome(false)
        }
        binding.rowBold.isChecked = prefs.boldFont
        binding.rowBold.setOnCheckedChangeListener { on ->
            prefs.boldFont = on
            requireActivity().recreate()
        }

        viewModel.homeAppAlignment.observe(viewLifecycleOwner) { populateAlignment() }
    }

    private fun populateAll() {
        populateHomeApps()
        populateDateTime()
        populateAlignment()
        populateTextSize()
    }

    private fun populateHomeApps() =
        binding.rowHomeApps.setSubtitle(getString(R.string.home_apps_count, prefs.homeAppsNum))

    private fun populateDateTime() = binding.rowDateTime.setSubtitle(
        getString(
            when (prefs.dateTimeVisibility) {
                Constants.DateTime.DATE_ONLY -> R.string.clock_date_date_only
                Constants.DateTime.ON -> R.string.clock_date_on
                else -> R.string.clock_date_off
            }
        )
    )

    private fun populateAlignment() = binding.rowAlignment.setSubtitle(
        getString(
            when (prefs.homeAlignment) {
                Gravity.CENTER -> R.string.center
                Gravity.END -> R.string.right
                else -> R.string.left
            }
        )
    )

    private fun populateTextSize() = binding.rowTextSize.setSubtitle(formatScale(prefs.textSizeScale))

    private fun showHomeAppsNumMenu(anchor: View) {
        anchor.showPopupMenu(configure = { menu ->
            for (num in 0..8) menu.add(Menu.NONE, num, num, num.toString())
        }) { item ->
            prefs.homeAppsNum = item.itemId
            populateHomeApps()
            viewModel.refreshHome(true)
        }
    }

    private fun showDateTimeMenu(anchor: View) {
        anchor.showPopupMenu(R.menu.date_time) { item ->
            when (item.itemId) {
                R.id.dateTimeOn -> setDateTime(Constants.DateTime.ON)
                R.id.dateTimeOff -> setDateTime(Constants.DateTime.OFF)
                R.id.dateOnly -> setDateTime(Constants.DateTime.DATE_ONLY)
            }
        }
    }

    private fun setDateTime(selected: Int) {
        prefs.dateTimeVisibility = selected
        populateDateTime()
        viewModel.toggleDateTime()
    }

    private fun showAlignmentMenu(anchor: View) {
        anchor.showPopupMenu(
            R.menu.alignment,
            configure = { menu ->
                menu.findItem(R.id.alignmentBottom).setTitle(
                    if (prefs.homeBottomAlignment) R.string.bottom_on else R.string.bottom_off
                )
            }
        ) { item ->
            when (item.itemId) {
                R.id.alignmentLeft -> viewModel.updateHomeAlignment(Gravity.START)
                R.id.alignmentCenter -> viewModel.updateHomeAlignment(Gravity.CENTER)
                R.id.alignmentRight -> viewModel.updateHomeAlignment(Gravity.END)
                R.id.alignmentBottom -> toggleBottomAlignment()
            }
        }
    }

    private fun toggleBottomAlignment() {
        if (viewModel.isOlauncherDefault.value != true) {
            requireContext().showToast(getString(R.string.please_set_olauncher_as_default_first), Toast.LENGTH_LONG)
            return
        }
        prefs.homeBottomAlignment = !prefs.homeBottomAlignment
        viewModel.updateHomeAlignment(prefs.homeAlignment)
    }

    // Text size: preview inside the dialog, apply (and restart the activity) when it closes.

    private fun currentScale() = if (pendingTextSizeScale > 0) pendingTextSizeScale else prefs.textSizeScale

    private fun formatScale(scale: Float) = String.format("%.1f", scale)

    private fun showTextSizeDialog() {
        var stepper: DialogTextSizeBinding? = null
        val newDialog = requireContext().createDialog(R.string.text_size, R.string.okay) { container ->
            DialogTextSizeBinding.inflate(layoutInflater, container, false).also { stepper = it }.root
        }
        stepper?.apply {
            textSizeCurrent.text = formatScale(currentScale())
            textSizeMinus.setOnClickListener { adjustTextSize(-0.1f, this) }
            textSizePlus.setOnClickListener { adjustTextSize(0.1f, this) }
        }
        newDialog.setOnDismissListener { applyTextSize() }
        dialog?.dismiss()
        dialog = newDialog
        newDialog.showRespectingStatusBar()
    }

    private fun adjustTextSize(delta: Float, dialogBinding: DialogTextSizeBinding) {
        val maxScale = if (isTablet(requireContext())) 2.0f else 1.5f
        val current = currentScale()
        val clamped = (Math.round((current + delta) * 10f) / 10f).coerceIn(0.5f, maxScale)
        if (clamped == current) return
        pendingTextSizeScale = clamped
        dialogBinding.textSizeCurrent.text = formatScale(clamped)
        binding.rowTextSize.setSubtitle(formatScale(clamped))
    }

    private fun applyTextSize() {
        val pending = pendingTextSizeScale
        pendingTextSizeScale = -1f
        if (pending < 0 || prefs.textSizeScale == pending) return
        prefs.textSizeScale = pending
        activity?.takeIf { !it.isChangingConfigurations }?.recreate()
    }

    override fun onDestroyView() {
        dialog?.dismiss()
        dialog = null
        applyTextSize()
        super.onDestroyView()
        _binding = null
    }
}
