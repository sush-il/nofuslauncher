package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.navigation.fragment.findNavController
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.data.Constants
import app.olauncher.databinding.DialogTextSizeBinding
import app.olauncher.databinding.FragmentSettingsFontsBinding
import app.olauncher.helper.FontChoice
import app.olauncher.helper.OlDialog
import app.olauncher.helper.createDialog
import app.olauncher.helper.isTablet

/** Pick the font used across the launcher. Each name is shown in its own font. */
class FontSettingsFragment : BaseFragment() {

    private var _binding: FragmentSettingsFontsBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefs: Prefs
    private lateinit var textSizeRow: SettingsRow
    private var dialog: OlDialog? = null
    private var pendingTextSizeScale = -1f

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsFontsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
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

        // Size and weight
        textSizeRow = SettingsRow(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setIcon(R.drawable.ic_nav_text)
            setTitle(getString(R.string.text_size))
            setSubtitle(formatScale(prefs.textSizeScale))
            setOnClickListener { showTextSizeDialog() }
        }
        val boldRow = SettingsRow(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setIcon(R.drawable.ic_nav_text)
            setTitle(getString(R.string.bold_font))
            setSubtitle(getString(R.string.bold_font_sub))
            setHasSwitch(true)
            setCheckedSilently(prefs.boldFont)
            setOnCheckedChangeListener {
                prefs.boldFont = it
                requireActivity().recreate()
            }
        }
        binding.extrasGroup.addView(textSizeRow)
        binding.extrasGroup.addView(boldRow)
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
        textSizeRow.setSubtitle(formatScale(clamped))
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
