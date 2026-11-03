package app.olauncher.helper

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.WindowManager
import androidx.appcompat.app.AppCompatDelegate
import app.olauncher.data.Prefs

/** The Theme circles: auto, black, dark grey, white. */
object ThemeChoice {
    const val AUTO = 0
    const val BLACK = 1
    const val GREY = 2
    const val WHITE = 3
}

/** Solid background colors, used when the system wallpaper is off. Index matches Prefs.solidColor. */
object SolidColors {
    val colors = intArrayOf(0xFF000000.toInt(), 0xFF161616.toInt(), 0xFFFFFFFF.toInt())
}

/** Which solid color is in use right now: the override if set, else what the theme implies. */
fun solidColorIndex(context: Context, prefs: Prefs): Int {
    if (prefs.solidColor in SolidColors.colors.indices) return prefs.solidColor
    return when (prefs.themeChoice) {
        ThemeChoice.GREY -> 1
        ThemeChoice.WHITE -> 2
        ThemeChoice.AUTO -> if (context.isDarkThemeOn()) 0 else 2
        else -> 0
    }
}

/** Picks a theme: sets light/dark mode, forgets any color override, and rebuilds the screen. */
fun applyThemeChoice(activity: Activity, prefs: Prefs, choice: Int) {
    prefs.themeChoice = choice
    prefs.solidColor = -1
    val mode = when (choice) {
        ThemeChoice.WHITE -> AppCompatDelegate.MODE_NIGHT_NO
        ThemeChoice.AUTO -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        else -> AppCompatDelegate.MODE_NIGHT_YES
    }
    prefs.appTheme = mode
    val modeChanged = AppCompatDelegate.getDefaultNightMode() != mode
    AppCompatDelegate.setDefaultNightMode(mode) // recreates the activity by itself when the mode changes
    if (!modeChanged) activity.recreate()
}

/** Wallpaper on: let the system wallpaper show through. Off: paint the window a solid color. */
fun Activity.applyWindowBackground(prefs: Prefs) {
    if (prefs.systemWallpaper) {
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    } else {
        window.setBackgroundDrawable(ColorDrawable(SolidColors.colors[solidColorIndex(this, prefs)]))
        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    }
}
