package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.navigation.fragment.findNavController
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentSettingsFontsBinding
import app.olauncher.helper.FontChoice

/** Pick the font used across the launcher. Each name is shown in its own font. */
class FontSettingsFragment : BaseFragment() {

    private var _binding: FragmentSettingsFontsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsFontsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val prefs = Prefs(requireContext())
        binding.bar.pageTitle.setText(R.string.typography_title)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }

        FontChoice.labels.forEachIndexed { index, label ->
            val row = SettingsRow(requireContext()).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setIcon(R.drawable.ic_nav_text)
                setTitle(getString(label))
                setTitleTypeface(FontChoice.typeface(requireContext(), index))
                setSubtitle(if (index == prefs.fontChoice) getString(R.string.font_selected) else null)
                setOnClickListener {
                    if (prefs.fontChoice != index) {
                        prefs.fontChoice = index
                        requireActivity().recreate() // text everywhere picks up the new font
                    }
                }
            }
            binding.fontsGroup.addView(row)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
