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
import app.olauncher.helper.DrawerTransition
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
        binding.rowKeyboard.setOnCheckedChangeListener { prefs.autoShowKeyboard = it }

        binding.rowFolders.setOnClickListener {
            findNavController().navigate(R.id.action_drawerSettings_to_folders)
        }
        binding.rowHidden.setOnClickListener { showHiddenApps() }

        binding.rowStrip.setCheckedSilently(prefs.showAzStrip)
        binding.rowStrip.setOnCheckedChangeListener { prefs.showAzStrip = it }
        binding.rowStripSide.setOnClickListener {
            ChoiceSheet(
                requireActivity(), getString(R.string.strip_side_title),
                listOf(getString(R.string.side_left), getString(R.string.side_right)),
                checked = setOf(if (prefs.stripOnLeft) 0 else 1),
            ) { index ->
                prefs.stripOnLeft = index == 0
                populateStripSide()
            }.show()
        }
        populateStripSide()

        // Changing what the drawer lists means the list has to be rebuilt.
        binding.rowGoogleApps.setCheckedSilently(prefs.showGoogleApps)
        binding.rowGoogleApps.setOnCheckedChangeListener {
            prefs.showGoogleApps = it
            viewModel.getAppList()
        }
        binding.rowFolderApps.setCheckedSilently(prefs.showFolderAppsInList)
        binding.rowFolderApps.setOnCheckedChangeListener { prefs.showFolderAppsInList = it }
        binding.rowSystemApps.setCheckedSilently(prefs.showSystemApps)
        binding.rowSystemApps.setOnCheckedChangeListener {
            prefs.showSystemApps = it
            viewModel.getAppList()
        }

        binding.rowTransition.setOnClickListener {
            ChoiceSheet(
                requireActivity(), getString(R.string.transition_title),
                DrawerTransition.labels.map { getString(it) },
                checked = setOf(prefs.drawerTransition.coerceIn(0, 2)),
            ) { index ->
                prefs.drawerTransition = index
                populateTransition()
            }.show()
        }
        populateTransition()
        binding.rowDrawerAlign.setOnClickListener { showAlignmentMenu() }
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

    private fun showAlignmentMenu() {
        val values = listOf(Gravity.START, Gravity.CENTER, Gravity.END)
        ChoiceSheet(
            requireActivity(), getString(R.string.drawer_align_title),
            listOf(getString(R.string.left), getString(R.string.center), getString(R.string.right)),
            checked = setOf(values.indexOf(prefs.appLabelAlignment).coerceAtLeast(0)),
        ) { index ->
            prefs.appLabelAlignment = values[index]
            populateAlignment()
        }.show()
    }

    private fun populateStripSide() = binding.rowStripSide.setSubtitle(
        getString(if (prefs.stripOnLeft) R.string.side_left else R.string.side_right)
    )

    private fun populateTransition() =
        binding.rowTransition.setSubtitle(getString(DrawerTransition.labels[prefs.drawerTransition.coerceIn(0, 2)]))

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
