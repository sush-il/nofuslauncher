package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentSettingsGesturesBinding
import app.olauncher.helper.showToast

/** Swipe left/right apps. (Swipe down already opens notifications on home.) */
class GesturesSettingsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private var _binding: FragmentSettingsGesturesBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsGesturesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]

        binding.bar.pageTitle.setText(R.string.settings_gestures_title)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }

        binding.rowSwipeLeft.setCheckedSilently(prefs.swipeLeftEnabled)
        binding.rowSwipeLeft.setOnCheckedChangeListener { prefs.swipeLeftEnabled = it }
        binding.rowSwipeRight.setCheckedSilently(prefs.swipeRightEnabled)
        binding.rowSwipeRight.setOnCheckedChangeListener { prefs.swipeRightEnabled = it }
        binding.rowSwipeDown.setCheckedSilently(prefs.swipeDownNotifications)
        binding.rowSwipeDown.setOnCheckedChangeListener { prefs.swipeDownNotifications = it }
        binding.rowLongPress.setCheckedSilently(prefs.longPressGesture)
        binding.rowLongPress.setOnCheckedChangeListener { prefs.longPressGesture = it }
        binding.rowWidgetPage.setCheckedSilently(prefs.widgetPageEnabled)
        binding.rowWidgetPage.setOnCheckedChangeListener {
            prefs.widgetPageEnabled = it
            refreshSwipeLeftState()
        }
        refreshSwipeLeftState()
        binding.rowSwipeLeftApp.setOnClickListener {
            pickApp(prefs.swipeLeftEnabled, Constants.FLAG_SET_SWIPE_LEFT_APP)
        }
        binding.rowSwipeRightApp.setOnClickListener {
            pickApp(prefs.swipeRightEnabled, Constants.FLAG_SET_SWIPE_RIGHT_APP)
        }

        populateSwipeApps()
        viewModel.updateSwipeApps.observe(viewLifecycleOwner) { populateSwipeApps() }
    }

    // With the widget page on, swipe right belongs to it: the swipe right rows wait (nothing is lost, they come back)
    private fun refreshSwipeLeftState() {
        val paused = prefs.widgetPageEnabled
        binding.rowSwipeRight.setRowEnabled(!paused)
        binding.rowSwipeRightApp.setRowEnabled(!paused)
        populateSwipeApps()
    }

    private fun populateSwipeApps() {
        binding.rowSwipeLeftApp.setSubtitle(prefs.appNameSwipeLeft)
        binding.rowSwipeRightApp.setSubtitle(
            if (prefs.widgetPageEnabled) getString(R.string.widget_paused) else prefs.appNameSwipeRight
        )
    }

    private fun pickApp(enabled: Boolean, flag: Int) {
        if (!enabled) {
            requireContext().showToast(getString(R.string.turn_on_swipe_first))
            return
        }
        viewModel.getAppList(true)
        findNavController().navigate(R.id.action_gestures_to_appList, bundleOf(Constants.Key.FLAG to flag))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
