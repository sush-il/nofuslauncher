package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.navigation.fragment.findNavController
import app.olauncher.R
import app.olauncher.databinding.FragmentSettingsListBinding

/** Plain-language list of what this launcher does and does not do with your data. */
class TransparencySettingsFragment : BaseFragment() {

    private var _binding: FragmentSettingsListBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.bar.pageTitle.setText(R.string.settings_transparency_title)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }

        listOf(
            Triple(R.drawable.ic_nav_transparency, R.string.tp_tracking_title, R.string.tp_tracking_sub),
            Triple(R.drawable.ic_nav_backup, R.string.tp_device_title, R.string.tp_device_sub),
            Triple(R.drawable.ic_nav_apps, R.string.tp_apps_title, R.string.tp_apps_sub),
            Triple(R.drawable.ic_nav_clock, R.string.tp_usage_title, R.string.tp_usage_sub),
            Triple(R.drawable.ic_nav_gesture, R.string.tp_shade_title, R.string.tp_shade_sub),
            Triple(R.drawable.ic_nav_apps, R.string.tp_widgets_title, R.string.tp_widgets_sub),
            Triple(R.drawable.ic_nav_info, R.string.tp_open_title, R.string.tp_open_sub),
        ).forEach { (icon, title, sub) ->
            binding.listGroup.addView(SettingsRow(requireContext()).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setIcon(icon)
                setTitle(getString(title))
                setSubtitle(getString(sub))
                makeStatic()
            })
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
