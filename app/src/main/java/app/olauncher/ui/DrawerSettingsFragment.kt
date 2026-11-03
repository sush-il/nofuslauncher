package app.olauncher.ui

import android.os.Bundle
import android.view.Gravity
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
import app.olauncher.databinding.FragmentSettingsDrawerBinding
import app.olauncher.helper.showPopupMenu
import app.olauncher.helper.showToast

/** App drawer options: keyboard, hidden apps, label alignment. */
class DrawerSettingsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private var _binding: FragmentSettingsDrawerBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsDrawerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]

        binding.bar.pageTitle.setText(R.string.settings_drawer_title)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }

        binding.rowKeyboard.setCheckedSilently(prefs.autoShowKeyboard)
        binding.rowKeyboard.setOnCheckedChangeListener { on ->
            if (!on && !prefs.keyboardMessageShown) {
                // First time turning it off: explain, keep it on. Same flow as before.
                binding.rowKeyboard.setCheckedSilently(true)
                viewModel.showDialog.postValue(Constants.Dialog.KEYBOARD)
                prefs.keyboardMessageShown = true
            } else prefs.autoShowKeyboard = on
        }

        binding.rowHidden.setOnClickListener { showHiddenApps() }
        binding.rowDrawerAlign.setOnClickListener { showAlignmentMenu(it) }
        populateAlignment()
    }

    private fun showHiddenApps() {
        if (prefs.hiddenApps.isEmpty()) {
            requireContext().showToast(getString(R.string.no_hidden_apps))
            return
        }
        viewModel.getHiddenApps()
        findNavController().navigate(
            R.id.action_drawerSettings_to_appList,
            bundleOf(Constants.Key.FLAG to Constants.FLAG_HIDDEN_APPS)
        )
    }

    private fun showAlignmentMenu(anchor: View) {
        anchor.showPopupMenu(R.menu.alignment, configure = { it.removeItem(R.id.alignmentBottom) }) { item ->
            prefs.appLabelAlignment = when (item.itemId) {
                R.id.alignmentCenter -> Gravity.CENTER
                R.id.alignmentRight -> Gravity.END
                else -> Gravity.START
            }
            populateAlignment()
        }
    }

    private fun populateAlignment() = binding.rowDrawerAlign.setSubtitle(
        getString(
            when (prefs.appLabelAlignment) {
                Gravity.CENTER -> R.string.center
                Gravity.END -> R.string.right
                else -> R.string.left
            }
        )
    )

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
