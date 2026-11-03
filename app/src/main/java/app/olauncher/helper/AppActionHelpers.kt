package app.olauncher.helper

import android.content.Context
import android.content.Intent
import android.view.Menu
import android.view.View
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
 * The popup behind the "folder" button of an app sheet: your folders (a tick = the app is in it) and
 * "New folder…". [onToggle] gets the folder name and whether the app was added; [onNewFolder] gets the app id.
 */
object FolderMenu {
    private const val NEW_FOLDER = -1

    fun show(
        anchor: View,
        prefs: Prefs,
        app: AppModel,
        onToggle: (folderName: String, added: Boolean) -> Unit,
        onNewFolder: (appId: String) -> Unit,
    ) {
        val id = AppFolder.appId(app.appPackage, app.user)
        val folders = prefs.folders
        anchor.showPopupMenu(configure = { menu ->
            folders.forEachIndexed { i, f -> menu.add(Menu.NONE, i, i, if (id in f.apps) "✓  ${f.name}" else f.name) }
            menu.add(Menu.NONE, NEW_FOLDER, folders.size, anchor.context.getString(R.string.folder_new_option))
        }) { item ->
            if (item.itemId == NEW_FOLDER) onNewFolder(id)
            else {
                val target = folders[item.itemId]
                val adding = id !in target.apps
                prefs.folders = prefs.folders.map {
                    if (it.name == target.name) it.copy(apps = if (adding) it.apps + id else it.apps - id) else it
                }
                onToggle(target.name, adding)
            }
        }
    }
}
