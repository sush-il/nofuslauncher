package app.olauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Process
import android.provider.MediaStore

/** On the very first launch, fill the home screen with the phone's usual apps so it is not empty. */
object HomeDefaults {

    fun apply(context: Context, prefs: Prefs) {
        val candidates = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )
        val launcher = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val user = Process.myUserHandle()
        val picked = mutableListOf<Triple<String, String, String>>() // package, label, class

        for (intent in candidates) {
            val pkg = context.packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName ?: continue
            if (pkg == "android" || pkg == context.packageName || picked.any { it.first == pkg }) continue
            val info = launcher.getActivityList(pkg, user).firstOrNull() ?: continue
            picked.add(Triple(pkg, info.label.toString(), info.componentName.className))
        }
        if (picked.isEmpty()) return
        picked.take(8).forEachIndexed { i, (pkg, label, className) ->
            prefs.setHomeApp(i + 1, label, pkg, className, user.toString())
        }
        prefs.homeAppsNum = picked.size.coerceAtMost(8)
    }
}
