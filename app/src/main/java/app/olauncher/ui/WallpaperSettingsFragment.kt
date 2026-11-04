package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.navigation.fragment.findNavController
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentSettingsWallpaperBinding
import app.olauncher.helper.SolidColors
import app.olauncher.helper.applyWindowBackground
import app.olauncher.helper.wallpaperActive
import app.olauncher.helper.solidColorIndex

/** Wallpaper source (phone wallpaper or a solid color) and which solid color. */
class WallpaperSettingsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private var _binding: FragmentSettingsWallpaperBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsWallpaperBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        binding.bar.pageTitle.setText(R.string.settings_wallpaper_title)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }

        binding.rowSystemWallpaper.setCheckedSilently(prefs.systemWallpaper)
        binding.rowSystemWallpaper.setOnCheckedChangeListener {
            prefs.systemWallpaper = it
            requireActivity().applyWindowBackground(prefs)
            populateWallpaperNote()
        }
        populateWallpaperNote()

        binding.rowTransparentDrawer.setCheckedSilently(prefs.transparentAppDrawer)
        binding.rowTransparentDrawer.setOnCheckedChangeListener { prefs.transparentAppDrawer = it }

        val circles = ThemeCirclesView(requireContext()).apply {
            options = SolidColors.colors.map { ThemeCirclesView.Option(it) }
            selected = solidColorIndex(requireContext(), prefs)
            onSelected = {
                prefs.solidColor = it
                requireActivity().applyWindowBackground(prefs)
            }
        }
        binding.rowImmersive.setTrailing(circles)
    }

    /** The wallpaper only shows with a dark theme: say so when it is switched on but not showing. */
    private fun populateWallpaperNote() = binding.rowSystemWallpaper.setSubtitle(
        if (prefs.systemWallpaper && !prefs.wallpaperActive()) getString(R.string.wallpaper_needs_dark) else null
    )

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
