package app.olauncher.data

import android.os.UserHandle

/** A named group of apps. Apps are stored as "package|user", the same key hidden apps use. */
data class AppFolder(val name: String, val apps: Set<String>) {
    companion object {
        fun appId(appPackage: String, user: UserHandle) = appPackage + "|" + user.toString()
    }
}
