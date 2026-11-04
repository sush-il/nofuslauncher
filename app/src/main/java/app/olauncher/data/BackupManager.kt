package app.olauncher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import android.view.Gravity
import app.olauncher.BuildConfig
import app.olauncher.helper.setThemeChoiceValues
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Backup file in the same shape as the launcher this one is modelled on: a "metadata" block and a flat
 * "data" map. Settings both launchers have use the SAME key names and value formats, so a file from one
 * can be loaded by the other (keys the app does not know are ignored). Settings only this app has use
 * their own key names in the same map.
 */
object BackupManager {

    private const val SCHEMA_VERSION = 2
    private const val FOLDER_ICON_CODE_POINT = 58055

    // Font numbers used by the shared "appFontFamily" key: 1 is Space Grotesk. Our other fonts sit at 10+.
    private const val FONT_SPACE_GROTESK = 1
    private const val FONT_OWN_BASE = 10

    // ---------------------------------------------------------------- export

    fun export(context: Context, prefs: Prefs): String {
        val data = JSONObject()

        // Home screen
        val favorites = (1..prefs.homeAppsNum.coerceIn(0, 8))
            .filter { !prefs.getIsShortcut(it) }
            .map { prefs.getAppPackage(it) }
            .filter { it.isNotBlank() }
        data.put("favoriteApps", JSONArray(favorites))
        data.put("homeStyle", 0)
        data.put("classicHomeAlignment", gravityName(prefs.homeAlignment))
        data.put("clockAlignment_classic", gravityName(prefs.clockAlignment))
        data.put("showClock_classic", prefs.dateTimeVisibility == Constants.DateTime.ON)
        data.put("showCalendar_classic", prefs.dateTimeVisibility != Constants.DateTime.OFF)
        data.put("showUsageTime", prefs.showAppUsage)
        data.put("showSystemStatusBar", prefs.showStatusBar)
        if (prefs.calendarAppPackage.isNotBlank()) data.put("calendarAppPackage", prefs.calendarAppPackage)

        // Apps
        data.put("completelyHiddenApps", JSONArray(prefs.hiddenApps.map { it.substringBefore("|") }.distinct().sorted()))
        data.put("customAppNames", prefs.renameLabels().entries.joinToString("&") { "${it.key}=${encode(it.value)}" })
        data.put("enableFolders", true)
        data.put("appGroups", exportFolders(prefs.folders))

        // Look and feel
        data.put("app_theme_preference", prefs.themeChoice)
        data.put("appFontFamily", if (prefs.fontChoice == 0) FONT_SPACE_GROTESK else FONT_OWN_BASE + prefs.fontChoice)
        data.put("enableSystemWallpaper", prefs.systemWallpaper)
        data.put("transparentAppDrawer", prefs.transparentAppDrawer)

        // Gestures
        data.put("swipeDownNotificationsEnabled", prefs.swipeDownNotifications)
        data.put("longPressGestureEnabled", prefs.longPressGesture)
        data.put("widgetPageEnabled", prefs.widgetPageEnabled)

        // Only in this app
        data.put("onboardingComplete", true)
        data.put("textSizeScale", prefs.textSizeScale.toDouble())
        data.put("boldFont", prefs.boldFont)
        data.put("homeBlockOrder", prefs.homeBlockOrder.joinToString(","))
        data.put("homeStackAlignment", prefs.homeStackAlignment)
        data.put("homeBlockGap", prefs.homeBlockGap)
        data.put("dotMatrixClock", prefs.dotMatrixClock)
        data.put("homeAppDots", prefs.homeAppDots)
        data.put("showTotalScreenTime", prefs.showTotalScreenTime)
        data.put("showAzStrip", prefs.showAzStrip)
        data.put("stripOnLeft", prefs.stripOnLeft)
        data.put("showGoogleApps", prefs.showGoogleApps)
        data.put("showSystemApps", prefs.showSystemApps)
        data.put("showFolderAppsInList", prefs.showFolderAppsInList)
        data.put("drawerTransition", prefs.drawerTransition)
        data.put("immersiveColor", prefs.solidColor)
        data.put("swipeLeftEnabled", prefs.swipeLeftEnabled)
        data.put("swipeRightEnabled", prefs.swipeRightEnabled)
        data.put("swipeLeftApp", prefs.appPackageSwipeLeft)
        data.put("swipeRightApp", prefs.appPackageSwipeRight)
        if (prefs.clockAppPackage.isNotBlank()) data.put("clockAppPackage", prefs.clockAppPackage)

        val metadata = JSONObject()
            .put("app_name", "Nofus Launcher")
            .put("version", BuildConfig.VERSION_NAME.removePrefix("v"))
            .put("build_number", BuildConfig.VERSION_CODE.toString())
            .put("schema_version", SCHEMA_VERSION)
            .put("timestamp", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.US).format(Date()))
            .put("included_categories", JSONArray(listOf("settings", "features")))

        return JSONObject().put("metadata", metadata).put("data", data).toString(2)
    }

    // ---------------------------------------------------------------- import

    /** Apply a backup. Only keys present in the file change anything. Returns false if it is not a backup. */
    fun import(context: Context, prefs: Prefs, json: String): Boolean {
        val data = try {
            JSONObject(json).getJSONObject("data")
        } catch (e: Exception) {
            return false
        }
        val user = Process.myUserHandle().toString()

        fun run(block: () -> Unit) = try { block() } catch (e: Exception) { e.printStackTrace() }

        if (data.has("favoriteApps")) run {
            val apps = data.getJSONArray("favoriteApps").strings().distinct().take(8).mapNotNull { resolveApp(context, it) }
            for (slot in 1..8) {
                val app = apps.getOrNull(slot - 1)
                if (app != null) prefs.setHomeApp(slot, app.label, app.pkg, app.className, user)
                else prefs.setHomeApp(slot, "", "", "", "")
            }
            prefs.homeAppsNum = apps.size
        }
        if (data.has("classicHomeAlignment")) run { prefs.homeAlignment = gravityOf(data.getString("classicHomeAlignment")) }
        if (data.has("clockAlignment_classic")) run { prefs.clockAlignment = gravityOf(data.getString("clockAlignment_classic")) }
        if (data.has("showClock_classic") || data.has("showCalendar_classic")) run {
            val clock = data.optBoolean("showClock_classic", prefs.dateTimeVisibility == Constants.DateTime.ON)
            val calendar = data.optBoolean("showCalendar_classic", prefs.dateTimeVisibility != Constants.DateTime.OFF)
            prefs.dateTimeVisibility = when {
                clock -> Constants.DateTime.ON
                calendar -> Constants.DateTime.DATE_ONLY
                else -> Constants.DateTime.OFF
            }
        }
        if (data.has("showUsageTime")) run { prefs.showAppUsage = data.getBoolean("showUsageTime") }
        if (data.has("showSystemStatusBar")) run { prefs.showStatusBar = data.getBoolean("showSystemStatusBar") }
        if (data.has("calendarAppPackage")) run { applyApp(context, data.getString("calendarAppPackage"), user) { p, c -> prefs.calendarAppPackage = p; prefs.calendarAppClassName = c; prefs.calendarAppUser = user } }
        if (data.has("clockAppPackage")) run { applyApp(context, data.getString("clockAppPackage"), user) { p, c -> prefs.clockAppPackage = p; prefs.clockAppClassName = c; prefs.clockAppUser = user } }

        if (data.has("completelyHiddenApps")) run {
            prefs.hiddenApps = data.getJSONArray("completelyHiddenApps").strings().map { "$it|$user" }.toMutableSet()
            prefs.hiddenAppsUpdated = true
        }
        if (data.has("customAppNames")) run {
            prefs.clearRenameLabels()
            data.getString("customAppNames").split("&").filter { it.contains("=") }.forEach {
                val pkg = it.substringBefore("=")
                val label = decode(it.substringAfter("="))
                if (pkg.isNotBlank() && label.isNotBlank()) prefs.setAppRenameLabel(pkg, label)
            }
        }
        if (data.has("appGroups")) run { prefs.folders = importFolders(data.getString("appGroups"), user) }

        if (data.has("app_theme_preference")) run { prefs.setThemeChoiceValues(data.getInt("app_theme_preference").coerceIn(0, 3)) }
        if (data.has("immersiveColor")) run { prefs.solidColor = data.getInt("immersiveColor") }
        if (data.has("appFontFamily")) run {
            val value = data.getInt("appFontFamily")
            when {
                value == FONT_SPACE_GROTESK -> prefs.fontChoice = 0
                value - FONT_OWN_BASE in 1..4 -> prefs.fontChoice = value - FONT_OWN_BASE
            }
        }
        if (data.has("enableSystemWallpaper")) run { prefs.systemWallpaper = data.getBoolean("enableSystemWallpaper") }
        if (data.has("transparentAppDrawer")) run { prefs.transparentAppDrawer = data.getBoolean("transparentAppDrawer") }
        if (data.has("swipeDownNotificationsEnabled")) run { prefs.swipeDownNotifications = data.getBoolean("swipeDownNotificationsEnabled") }
        if (data.has("longPressGestureEnabled")) run { prefs.longPressGesture = data.getBoolean("longPressGestureEnabled") }
        if (data.has("widgetPageEnabled")) run { prefs.widgetPageEnabled = data.getBoolean("widgetPageEnabled") }

        if (data.has("textSizeScale")) run { prefs.textSizeScale = data.getDouble("textSizeScale").toFloat().coerceIn(0.5f, 2f) }
        if (data.has("homeBlockOrder")) run { prefs.homeBlockOrder = data.getString("homeBlockOrder").split(",") }
        if (data.has("homeStackAlignment")) run { prefs.homeStackAlignment = data.getInt("homeStackAlignment").coerceIn(0, 4) }
        if (data.has("homeBlockGap")) run { prefs.homeBlockGap = data.getInt("homeBlockGap").coerceIn(0, 200) }
        if (data.has("boldFont")) run { prefs.boldFont = data.getBoolean("boldFont") }
        if (data.has("dotMatrixClock")) run { prefs.dotMatrixClock = data.getBoolean("dotMatrixClock") }
        if (data.has("homeAppDots")) run { prefs.homeAppDots = data.getBoolean("homeAppDots") }
        if (data.has("showTotalScreenTime")) run { prefs.showTotalScreenTime = data.getBoolean("showTotalScreenTime") }
        if (data.has("showAzStrip")) run { prefs.showAzStrip = data.getBoolean("showAzStrip") }
        if (data.has("stripOnLeft")) run { prefs.stripOnLeft = data.getBoolean("stripOnLeft") }
        if (data.has("showGoogleApps")) run { prefs.showGoogleApps = data.getBoolean("showGoogleApps") }
        if (data.has("showFolderAppsInList")) run { prefs.showFolderAppsInList = data.getBoolean("showFolderAppsInList") }
        if (data.has("showSystemApps")) run { prefs.showSystemApps = data.getBoolean("showSystemApps") }
        if (data.has("drawerTransition")) run { prefs.drawerTransition = data.getInt("drawerTransition").coerceIn(0, 2) }
        if (data.has("swipeLeftEnabled")) run { prefs.swipeLeftEnabled = data.getBoolean("swipeLeftEnabled") }
        if (data.has("swipeRightEnabled")) run { prefs.swipeRightEnabled = data.getBoolean("swipeRightEnabled") }
        if (data.has("swipeLeftApp")) run {
            resolveApp(context, data.getString("swipeLeftApp"))?.let {
                prefs.appNameSwipeLeft = it.label; prefs.appPackageSwipeLeft = it.pkg
                prefs.appActivityClassNameSwipeLeft = it.className; prefs.appUserSwipeLeft = user
            }
        }
        if (data.has("swipeRightApp")) run {
            resolveApp(context, data.getString("swipeRightApp"))?.let {
                prefs.appNameSwipeRight = it.label; prefs.appPackageSwipeRight = it.pkg
                prefs.appActivityClassNameRight = it.className; prefs.appUserSwipeRight = user
            }
        }
        return true
    }

    // ---------------------------------------------------------------- folders

    /**
     * "id=<encoded group>&id=<encoded group>". A group is "id=..&name=..&packageNames=..&iconCodePoint=.." encoded
     * as one value; its package list is comma separated and encoded once more inside it.
     */
    private fun exportFolders(folders: List<AppFolder>): String {
        val base = System.currentTimeMillis()
        return folders.mapIndexed { index, folder ->
            val id = (base + index).toString()
            val packages = folder.apps.map { it.substringBefore("|") }.distinct().joinToString(",")
            val group = "id=$id&name=${encode(folder.name)}&packageNames=${encode(packages)}&iconCodePoint=$FOLDER_ICON_CODE_POINT"
            "$id=${encode(group)}"
        }.joinToString("&")
    }

    private fun importFolders(raw: String, user: String): List<AppFolder> {
        if (raw.isBlank()) return emptyList()
        return raw.split("&").mapNotNull { entry ->
            val group = decode(entry.substringAfter("=", ""))
            val fields = group.split("&").filter { it.contains("=") }
                .associate { it.substringBefore("=") to decode(it.substringAfter("=")) }
            val name = fields["name"]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val packages = fields["packageNames"].orEmpty().split(",").filter { it.isNotBlank() }
            AppFolder(name, packages.map { "$it|$user" }.toSet())
        }
    }

    // ---------------------------------------------------------------- helpers

    private class ResolvedApp(val pkg: String, val label: String, val className: String)

    private fun resolveApp(context: Context, pkg: String): ResolvedApp? {
        if (pkg.isBlank()) return null
        val launcher = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val info = launcher.getActivityList(pkg, Process.myUserHandle()).firstOrNull() ?: return null
        return ResolvedApp(pkg, info.label.toString(), info.componentName.className)
    }

    private fun applyApp(context: Context, pkg: String, user: String, set: (String, String) -> Unit) {
        resolveApp(context, pkg)?.let { set(it.pkg, it.className) }
    }

    private fun gravityName(gravity: Int) = when (gravity) {
        Gravity.CENTER -> "center"
        Gravity.END -> "right"
        else -> "left"
    }

    private fun gravityOf(name: String) = when (name.lowercase()) {
        "center" -> Gravity.CENTER
        "right" -> Gravity.END
        else -> Gravity.START
    }

    private fun JSONArray.strings() = (0 until length()).map { getString(it) }

    // Same escaping as Dart's Uri.encodeComponent: %20 for spaces, and ! ~ ' ( ) left as they are
    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        .replace("%21", "!").replace("%7E", "~").replace("%27", "'").replace("%28", "(").replace("%29", ")")

    private fun decode(value: String) = URLDecoder.decode(value, "UTF-8")
}
