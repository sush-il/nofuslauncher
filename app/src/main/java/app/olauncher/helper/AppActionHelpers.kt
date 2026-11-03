package app.olauncher.helper

import android.content.Context
import android.content.Intent
import app.olauncher.R
import app.olauncher.data.AppFolder
import app.olauncher.data.AppModel
import app.olauncher.data.Constants
import app.olauncher.data.Prefs

/** Opens the phone's screen time app (Digital Wellbeing). Returns false if none is installed. */
fun Context.openScreenTimeApp(): Boolean {
    val candidates = listOf(
        Constants.DIGITAL_WELLBEING_PACKAGE_NAME to Constants.DIGITAL_WELLBEING_ACTIVITY,
        Constants.DIGITAL_WELLBEING_SAMSUNG_PACKAGE_NAME to Constants.DIGITAL_WELLBEING_SAMSUNG_ACTIVITY,
    )
    for ((pkg, activity) in candidates) {
        try {
            startActivity(Intent().setClassName(pkg, activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (_: Exception) {
        }
    }
    showToast(getString(R.string.screen_time_unavailable))
    return false
}

/**
 * The chooser behind the "folder" button of an app sheet: your folders (a tick = the app is in it) and
 * "New folder…". [onToggle] gets the folder name and whether the app was added; [onNewFolder] gets the app id.
 */
object FolderMenu {
    fun show(
        activity: android.app.Activity,
        prefs: Prefs,
        appModel: AppModel,
        onToggle: (folderName: String, added: Boolean) -> Unit,
        onNewFolder: (appId: String) -> Unit,
    ) {
        val id = AppFolder.appId(appModel.appPackage, appModel.user)
        val folders = prefs.folders
        val labels = folders.map { it.name } + activity.getString(R.string.folder_new_option)
        val inside = folders.mapIndexedNotNull { i, f -> if (id in f.apps) i else null }.toSet()
        app.olauncher.ui.ChoiceSheet(activity, activity.getString(R.string.folders_title), labels, checked = inside) { index ->
            if (index == folders.size) onNewFolder(id)
            else {
                val target = folders[index]
                val adding = id !in target.apps
                prefs.folders = prefs.folders.map {
                    if (it.name == target.name) it.copy(apps = if (adding) it.apps + id else it.apps - id) else it
                }
                onToggle(target.name, adding)
            }
        }.show()
    }
}
