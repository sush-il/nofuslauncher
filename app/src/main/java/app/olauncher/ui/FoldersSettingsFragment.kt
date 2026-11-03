package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentSettingsFoldersBinding

/** Lists folders and an "Add folder" row. Each row opens the folder editor. */
class FoldersSettingsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private var _binding: FragmentSettingsFoldersBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsFoldersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        binding.bar.pageTitle.setText(R.string.folders_title)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }
    }

    // Rebuild every time we come back from the editor.
    override fun onResume() {
        super.onResume()
        val group = binding.foldersGroup
        group.removeAllViews()
        prefs.folders.forEach { folder ->
            group.addView(newRow().apply {
                setIcon(R.drawable.ic_nav_folder)
                setTitle(folder.name)
                setSubtitle(resources.getQuantityString(R.plurals.folder_app_count, folder.apps.size, folder.apps.size))
                setOnClickListener { openEditor(folder.name) }
            })
        }
        group.addView(newRow().apply {
            setIcon(R.drawable.ic_add)
            setTitle(getString(R.string.folder_add))
            setSubtitle(getString(R.string.folder_add_sub))
            setOnClickListener { openEditor(null) }
        })
    }

    private fun newRow() = SettingsRow(requireContext()).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun openEditor(name: String?) {
        findNavController().navigate(R.id.action_folders_to_edit, bundleOf(Constants.Key.FOLDER_NAME to name))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
