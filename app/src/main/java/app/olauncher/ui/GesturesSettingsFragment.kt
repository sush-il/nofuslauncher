package app.olauncher.ui

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import app.olauncher.helper.OlDialog
import app.olauncher.helper.createDialog
import app.olauncher.helper.isAccessServiceEnabled
import app.olauncher.helper.openUrl
import app.olauncher.helper.showToast
import app.olauncher.listener.DeviceAdmin

/** Swipe left/right apps and double tap to lock. (Swipe down already opens notifications on home.) */
class GesturesSettingsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private lateinit var deviceManager: DevicePolicyManager
    private lateinit var componentName: ComponentName
    private var _binding: FragmentSettingsGesturesBinding? = null
    private val binding get() = _binding!!
    private var dialog: OlDialog? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsGesturesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
        deviceManager = requireContext().getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        componentName = ComponentName(requireContext(), DeviceAdmin::class.java)

        binding.bar.pageTitle.setText(R.string.settings_gestures_title)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }

        binding.rowSwipeLeft.setCheckedSilently(prefs.swipeLeftEnabled)
        binding.rowSwipeLeft.setOnCheckedChangeListener { prefs.swipeLeftEnabled = it }
        binding.rowSwipeRight.setCheckedSilently(prefs.swipeRightEnabled)
        binding.rowSwipeRight.setOnCheckedChangeListener { prefs.swipeRightEnabled = it }
        binding.rowSwipeLeftApp.setOnClickListener {
            pickApp(prefs.swipeLeftEnabled, Constants.FLAG_SET_SWIPE_LEFT_APP)
        }
        binding.rowSwipeRightApp.setOnClickListener {
            pickApp(prefs.swipeRightEnabled, Constants.FLAG_SET_SWIPE_RIGHT_APP)
        }
        binding.rowDoubleTap.setOnCheckedChangeListener { onDoubleTapToggled(it) }

        populateSwipeApps()
        viewModel.updateSwipeApps.observe(viewLifecycleOwner) { populateSwipeApps() }
    }

    override fun onResume() {
        super.onResume()
        // The user may have just enabled the accessibility service in system settings.
        binding.rowDoubleTap.setCheckedSilently(lockIsOn())
    }

    private fun lockIsOn() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            prefs.lockModeOn && isAccessServiceEnabled(requireContext())
        else prefs.lockModeOn

    private fun populateSwipeApps() {
        binding.rowSwipeLeftApp.setSubtitle(prefs.appNameSwipeLeft)
        binding.rowSwipeRightApp.setSubtitle(prefs.appNameSwipeRight)
    }

    private fun pickApp(enabled: Boolean, flag: Int) {
        if (!enabled) {
            requireContext().showToast(getString(R.string.turn_on_swipe_first))
            return
        }
        viewModel.getAppList(true)
        findNavController().navigate(R.id.action_gestures_to_appList, bundleOf(Constants.Key.FLAG to flag))
    }

    private fun onDoubleTapToggled(on: Boolean) {
        if (!on) {
            prefs.lockModeOn = false
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) removeActiveAdmin()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (isAccessServiceEnabled(requireContext())) {
                prefs.lockModeOn = true
            } else {
                binding.rowDoubleTap.setCheckedSilently(false)
                showAccessibilityDialog()
            }
        } else if (deviceManager.isAdminActive(componentName)) {
            prefs.lockModeOn = true
        } else {
            binding.rowDoubleTap.setCheckedSilently(false)
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName)
                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.admin_permission_message))
            requireActivity().startActivityForResult(intent, Constants.REQUEST_CODE_ENABLE_ADMIN)
        }
    }

    // Prominent disclosure before sending the user to accessibility settings
    private fun showAccessibilityDialog() {
        val newDialog = requireContext().createDialog(
            title = R.string.gestures,
            action = R.string.enable,
            message = R.string.accessibility_disclosure,
            neutral = R.string.not_working,
            onNeutral = { requireContext().openUrl(Constants.URL_DOUBLE_TAP) },
            onAction = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
        )
        dialog?.dismiss()
        dialog = newDialog
        newDialog.showRespectingStatusBar()
    }

    private fun removeActiveAdmin() {
        try {
            deviceManager.removeActiveAdmin(componentName)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroyView() {
        dialog?.dismiss()
        dialog = null
        super.onDestroyView()
        _binding = null
    }
}
