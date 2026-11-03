package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentSettingsMenuBinding
import app.olauncher.helper.applyThemeChoice
import app.olauncher.helper.showToast

/** Root of settings: a list of rows, each opening a sub page. */
class SettingsMenuFragment : BaseFragment() {

    private var _binding: FragmentSettingsMenuBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: MainViewModel

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsMenuBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
        viewModel.isOlauncherDefault()

        binding.backButton.setOnClickListener { findNavController().popBackStack() }

        // Hide the "set default" card once we are the default launcher.
        viewModel.isOlauncherDefault.observe(viewLifecycleOwner) { isDefault ->
            binding.defaultLauncherGroup.visibility = if (isDefault) View.GONE else View.VISIBLE
        }
        binding.rowDefaultLauncher.setOnClickListener { viewModel.resetLauncherLiveData.call() }

        binding.rowHome.setOnClickListener {
            findNavController().navigate(R.id.action_settingsMenu_to_homeSettings)
        }
        binding.rowGestures.setOnClickListener {
            findNavController().navigate(R.id.action_settingsMenu_to_gestures)
        }
        binding.rowDrawer.setOnClickListener {
            findNavController().navigate(R.id.action_settingsMenu_to_drawerSettings)
        }
        binding.rowWallpaper.setOnClickListener { findNavController().navigate(R.id.wallpaperSettingsFragment) }

        val prefs = Prefs(requireContext())
        binding.rowTheme.setTrailing(ThemeCirclesView(requireContext()).apply {
            options = ThemeCirclesView.themeOptions()
            selected = prefs.themeChoice
            onSelected = { applyThemeChoice(requireActivity(), prefs, it) }
        })
        // Temporary: long press the title to reach options that have not moved to a new page yet.
        binding.title.setOnLongClickListener { openLegacySettings(); true }
        listOf(
            binding.rowLanguage,
            binding.rowTransparency, binding.rowBackup,
        ).forEach { row -> row.setOnClickListener { requireContext().showToast(getString(R.string.coming_soon)) } }
    }

    private fun openLegacySettings() {
        findNavController().navigate(R.id.action_settingsMenu_to_legacySettings)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
