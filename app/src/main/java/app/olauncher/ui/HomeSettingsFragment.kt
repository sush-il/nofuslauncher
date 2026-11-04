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
import app.olauncher.helper.showStatusBar
import app.olauncher.helper.showToast

/** Home screen options: how many apps, clock/date, alignment, status bar, text. */
class HomeSettingsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private var _binding: FragmentSettingsHomeBinding? = null
    private val binding get() = _binding!!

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

        // Four collapsible groups instead of one long list
        SettingsSections.bind(binding.headerApps, binding.groupApps, prefs, "home_apps")
        SettingsSections.bind(binding.headerClock, binding.groupClock, prefs, "home_clock")
        SettingsSections.bind(binding.headerLayout, binding.groupLayout, prefs, "home_layout")
        SettingsSections.bind(binding.headerDisplay, binding.groupDisplay, prefs, "home_display")

        populateAll()
        binding.rowHomeApps.setOnClickListener { showHomeAppsNumMenu() }
        binding.rowRearrange.setOnClickListener {
            RearrangeDialog.forHomeApps(requireActivity(), prefs) { viewModel.refreshHome(false) }
        }
        binding.rowArrangeHome.setOnClickListener {
            RearrangeDialog.forHomeBlocks(requireActivity(), prefs) { viewModel.refreshHome(false) }
        }
        binding.rowStackPosition.setOnClickListener {
            val names = positionOptions.map { getString(it.first) }
            ChoiceSheet(requireActivity(), getString(R.string.stack_position_title), names, checked = setOf(positionIndex())) { index ->
                prefs.homeStackAlignment = positionOptions[index].second
                prefs.homeBottomAlignment = positionOptions[index].third
                populateStack()
                viewModel.updateHomeAlignment(prefs.homeAlignment) // home redraws with the new position
            }.show()
        }
        binding.rowBlockGap.setOnClickListener {
            val names = gapNames()
            ChoiceSheet(
                requireActivity(), getString(R.string.block_gap_title), names,
                checked = setOf(Constants.BLOCK_GAPS_DP.indexOf(prefs.homeBlockGap).coerceAtLeast(0)),
            ) { index ->
                prefs.homeBlockGap = Constants.BLOCK_GAPS_DP[index]
                populateStack()
                viewModel.refreshHome(false)
            }.show()
        }
        binding.rowDateTime.setOnClickListener { showDateTimeMenu() }
        binding.rowAlignment.setOnClickListener { showAlignmentMenu() }
        binding.rowClockAlignment.setOnClickListener {
            ChoiceSheet(
                requireActivity(), getString(R.string.clock_alignment_title),
                listOf(getString(R.string.left), getString(R.string.center), getString(R.string.right)),
                checked = setOf(gravityIndex(prefs.clockAlignment)),
            ) { index ->
                prefs.clockAlignment = gravityOf(index)
                populateClockAlignment()
                viewModel.toggleDateTime() // home redraws the clock
            }.show()
        }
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

        viewModel.homeAppAlignment.observe(viewLifecycleOwner) { populateAlignment() }
    }

    private fun populateClockAlignment() = binding.rowClockAlignment.setSubtitle(
        getString(
            when (prefs.clockAlignment) {
                Gravity.START -> R.string.left
                Gravity.END -> R.string.right
                else -> R.string.center
            }
        )
    )

    private fun gapNames() = listOf(
        R.string.gap_none, R.string.gap_tight, R.string.gap_small, R.string.gap_medium, R.string.gap_large, R.string.gap_xlarge,
    ).map { getString(it) }

    /** The vertical position choices: label, stack alignment, and whether the apps hug the bottom (spread only). */
    private val positionOptions = listOf(
        Triple(R.string.stack_spread, Constants.STACK_SPREAD, false),
        Triple(R.string.stack_spread_bottom, Constants.STACK_SPREAD, true),
        Triple(R.string.stack_top, Constants.STACK_TOP, false),
        Triple(R.string.stack_center, Constants.STACK_CENTER, false),
        Triple(R.string.stack_bottom, Constants.STACK_BOTTOM, false),
    )

    private fun positionIndex() = positionOptions.indexOfFirst {
        it.second == prefs.homeStackAlignment && (it.second != Constants.STACK_SPREAD || it.third == prefs.homeBottomAlignment)
    }.coerceAtLeast(0)

    private fun populateStack() {
        binding.rowStackPosition.setSubtitle(getString(positionOptions[positionIndex()].first))
        binding.rowBlockGap.setSubtitle(gapNames()[Constants.BLOCK_GAPS_DP.indexOf(prefs.homeBlockGap).coerceAtLeast(0)])
    }

    private fun populateAll() {
        populateStack()
        populateClockAlignment()
        populateHomeApps()
        populateDateTime()
        populateAlignment()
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

    private fun gravityIndex(gravity: Int) = when (gravity) {
        Gravity.CENTER -> 1
        Gravity.END -> 2
        else -> 0
    }

    private fun gravityOf(index: Int) = when (index) {
        1 -> Gravity.CENTER
        2 -> Gravity.END
        else -> Gravity.START
    }

    private fun showHomeAppsNumMenu() {
        ChoiceSheet(
            requireActivity(), getString(R.string.home_apps_title), (0..8).map { it.toString() },
            checked = setOf(prefs.homeAppsNum), grid = true,
        ) { num ->
            prefs.homeAppsNum = num
            populateHomeApps()
            viewModel.refreshHome(true)
        }.show()
    }

    private fun showDateTimeMenu() {
        val modes = listOf(Constants.DateTime.ON, Constants.DateTime.DATE_ONLY, Constants.DateTime.OFF)
        ChoiceSheet(
            requireActivity(), getString(R.string.clock_date_title),
            listOf(getString(R.string.clock_date_on), getString(R.string.clock_date_date_only), getString(R.string.clock_date_off)),
            checked = setOf(modes.indexOf(prefs.dateTimeVisibility).coerceAtLeast(0)),
        ) { index -> setDateTime(modes[index]) }.show()
    }

    private fun setDateTime(selected: Int) {
        prefs.dateTimeVisibility = selected
        populateDateTime()
        viewModel.toggleDateTime()
    }

    private fun showAlignmentMenu() {
        ChoiceSheet(
            requireActivity(), getString(R.string.alignment_title),
            listOf(getString(R.string.left), getString(R.string.center), getString(R.string.right)),
            checked = setOf(gravityIndex(prefs.homeAlignment)),
        ) { index -> viewModel.updateHomeAlignment(gravityOf(index)) }.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
