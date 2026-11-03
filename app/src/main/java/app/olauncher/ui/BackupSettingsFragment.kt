package app.olauncher.ui

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.navigation.fragment.findNavController
import app.olauncher.R
import app.olauncher.data.BackupManager
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentSettingsListBinding
import app.olauncher.helper.showToast

/** Save all settings to a file you choose, and load them back. The file never leaves your control. */
class BackupSettingsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private var _binding: FragmentSettingsListBinding? = null
    private val binding get() = _binding!!

    private val createFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { writeBackup(it) }
    }
    private val openFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { readBackup(it) }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        binding.bar.pageTitle.setText(R.string.settings_backup_title)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }

        binding.listGroup.addView(newRow(R.drawable.ic_nav_backup, R.string.backup_export, R.string.backup_export_sub) {
            createFile.launch("nofus-launcher-backup.json")
        })
        binding.listGroup.addView(newRow(R.drawable.ic_add, R.string.backup_restore, R.string.backup_restore_sub) {
            openFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
        })
    }

    private fun newRow(icon: Int, title: Int, sub: Int, onClick: () -> Unit) = SettingsRow(requireContext()).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setIcon(icon)
        setTitle(getString(title))
        setSubtitle(getString(sub))
        setOnClickListener { onClick() }
    }

    private fun writeBackup(uri: Uri) {
        try {
            requireContext().contentResolver.openOutputStream(uri)?.use { it.write(BackupManager.export(requireContext(), prefs).toByteArray()) }
            requireContext().showToast(getString(R.string.backup_saved))
        } catch (e: Exception) {
            requireContext().showToast(getString(R.string.backup_failed))
        }
    }

    private fun readBackup(uri: Uri) {
        val ok = try {
            val text = requireContext().contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            text != null && BackupManager.import(requireContext(), prefs, text)
        } catch (e: Exception) {
            false
        }
        requireContext().showToast(getString(if (ok) R.string.backup_restored else R.string.backup_invalid))
        if (ok) requireActivity().recreate() // reload theme, font and layout from the restored settings
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
