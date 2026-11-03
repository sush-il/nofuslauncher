package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.AppFolder
import app.olauncher.data.AppModel
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentFolderEditBinding
import app.olauncher.helper.showToast

/** Create or edit one folder: a name and a checklist of apps. */
class FolderEditFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private var _binding: FragmentFolderEditBinding? = null
    private val binding get() = _binding!!

    private var originalName: String? = null
    private val selected = mutableSetOf<String>()
    private var apps: List<AppModel.App> = emptyList()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentFolderEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
        originalName = arguments?.getString(Constants.Key.FOLDER_NAME)

        binding.bar.pageTitle.setText(if (originalName == null) R.string.folder_add else R.string.folder_edit)
        binding.bar.backButton.setOnClickListener { findNavController().popBackStack() }

        val existing = prefs.folders.firstOrNull { it.name == originalName }
        if (existing != null && savedInstanceState == null) {
            binding.folderName.setText(existing.name)
            selected.addAll(existing.apps)
        } else if (savedInstanceState == null) {
            // New folder started from an app's long-press menu: that app is already ticked.
            arguments?.getString(Constants.Key.PRESELECT_APP)?.let { selected.add(it) }
        } else {
            selected.addAll(savedInstanceState.getStringArrayList(STATE_SELECTED).orEmpty())
        }
        binding.deleteButton.visibility = if (existing != null) View.VISIBLE else View.GONE

        binding.appsList.layoutManager = LinearLayoutManager(requireContext())
        binding.appsList.adapter = AppsAdapter()
        viewModel.appList.observe(viewLifecycleOwner) { list ->
            apps = list.orEmpty().filterIsInstance<AppModel.App>().filter { it.appLabel.isNotBlank() }
            binding.appsList.adapter?.notifyDataSetChanged()
        }
        viewModel.getAppList()

        binding.saveButton.setOnClickListener { save() }
        binding.deleteButton.setOnClickListener {
            prefs.folders = prefs.folders.filterNot { it.name == originalName }
            leave()
        }
    }

    private fun save() {
        val name = binding.folderName.text.toString().trim()
        if (name.isEmpty()) {
            requireContext().showToast(getString(R.string.folder_name_needed))
            return
        }
        val others = prefs.folders.filterNot { it.name == originalName }
        if (others.any { it.name.equals(name, ignoreCase = true) }) {
            requireContext().showToast(getString(R.string.folder_name_taken))
            return
        }
        val saved = AppFolder(name, selected.toSet())
        val all = prefs.folders
        val index = all.indexOfFirst { it.name == originalName }
        prefs.folders = if (index >= 0) all.toMutableList().also { it[index] = saved } else all + saved
        leave()
    }

    // From a folder's own screen, go back to the main drawer: that folder may be renamed or gone.
    private fun leave() {
        val nav = findNavController()
        if (arguments?.getBoolean(Constants.Key.FROM_FOLDER_VIEW) == true)
            nav.popBackStack(R.id.appListFragment, true)
        else nav.popBackStack()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_SELECTED, ArrayList(selected))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private inner class AppsAdapter : RecyclerView.Adapter<AppsAdapter.Holder>() {
        inner class Holder(val box: CheckBox) : RecyclerView.ViewHolder(box)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
            LayoutInflater.from(parent.context).inflate(R.layout.item_folder_app, parent, false) as CheckBox
        )

        override fun getItemCount() = apps.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val app = apps[position]
            val id = AppFolder.appId(app.appPackage, app.user)
            holder.box.setOnCheckedChangeListener(null)
            holder.box.text = app.appLabel
            holder.box.isChecked = id in selected
            holder.box.setOnCheckedChangeListener { _, checked -> if (checked) selected.add(id) else selected.remove(id) }
        }
    }

    private companion object {
        const val STATE_SELECTED = "selected"
    }
}
