package app.olauncher.helper

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.content.res.Configuration
import android.content.res.Resources
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.core.content.res.ResourcesCompat
import app.olauncher.R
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
        ThemeChoice.AUTO -> if (systemIsDark()) 0 else 2
        else -> 0
    }
}

/** The pref values for a theme choice. Also used when a backup is restored. */
fun Prefs.setThemeChoiceValues(choice: Int) {
    themeChoice = choice
    solidColor = -1
    appTheme = when (choice) {
        ThemeChoice.WHITE -> AppCompatDelegate.MODE_NIGHT_NO
        ThemeChoice.AUTO -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        else -> AppCompatDelegate.MODE_NIGHT_YES
    }
}

/**
 * Picks a theme for the whole app and rebuilds the screen you are on. MainActivity handles uiMode changes
 * itself, so AppCompat does not rebuild it when the mode changes: we always do it here, once.
 */
fun applyThemeChoice(
    activity: Activity,
    prefs: Prefs,
    choice: Int,
    originX: Float = activity.resources.displayMetrics.widthPixels / 2f,
    originY: Float = activity.resources.displayMetrics.heightPixels / 2f,
    reopenQuickSettings: Boolean = false,
) {
    ThemeTransition.capture(activity, originX, originY, reopenQuickSettings)
    prefs.setThemeChoiceValues(choice)
    AppCompatDelegate.setDefaultNightMode(prefs.nightMode())
    activity.recreate()
}

/**
 * Is the system wallpaper actually shown? Only with a dark theme: light text-on-dark rules mean a light theme's dark text
 * would be unreadable on a dark picture. The saved setting is kept, so the wallpaper returns with a dark theme.
 */
fun Prefs.wallpaperActive(): Boolean = systemWallpaper && nightMode() == AppCompatDelegate.MODE_NIGHT_YES

/** Wallpaper on: let the system wallpaper show through. Off: paint the window a solid color. */
fun Activity.applyWindowBackground(prefs: Prefs) {
    if (prefs.wallpaperActive()) {
        // The window must be translucent to show the wallpaper: with an opaque pixel format nothing clears the
        // previous frame, so scrolling a transparent list leaves smeared trails of the old rows
        window.setFormat(PixelFormat.TRANSLUCENT)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    } else {
        window.setBackgroundDrawable(ColorDrawable(SolidColors.colors[solidColorIndex(this, prefs)]))
        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    }
}

/** The typography choices, in Prefs.fontChoice order. */
object FontChoice {
    val labels = listOf(R.string.font_space_grotesk, R.string.font_system, R.string.font_serif, R.string.font_mono, R.string.font_light)
    val overlays = listOf(0, R.style.FontSystemOverlay, R.style.FontSerifOverlay, R.style.FontMonoOverlay, R.style.FontLightOverlay)

    /** A preview typeface for the picker. */
    fun typeface(context: Context, choice: Int): Typeface? = when (choice) {
        1 -> Typeface.SANS_SERIF
        2 -> Typeface.SERIF
        3 -> Typeface.MONOSPACE
        4 -> Typeface.create("sans-serif-light", Typeface.NORMAL)
        else -> ResourcesCompat.getFont(context, R.font.space_grotesk)
    }
}

/** The font the current theme uses for text. For code that draws text itself (custom views). */
fun Context.mainTypeface(bold: Boolean = false): Typeface? {
    val value = TypedValue()
    if (!theme.resolveAttribute(R.attr.mainFontFamily, value, true)) return null
    val base = if (value.resourceId != 0) ResourcesCompat.getFont(this, value.resourceId)
    else value.string?.let { Typeface.create(it.toString(), Typeface.NORMAL) }
    return if (bold && base != null) Typeface.create(base, Typeface.BOLD) else base
}

fun systemIsDark(): Boolean =
    Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

/**
 * The light/dark mode to apply. "Follow system" is turned into a plain yes/no here, because letting
 * AppCompat resolve it left some screens in the wrong theme (dark text on a dark background).
 */
fun Prefs.nightMode(): Int =
    if (appTheme == AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        if (systemIsDark()) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
    else appTheme

/** A color from the current theme, e.g. themeColor(R.attr.textOnSurface). For code that draws itself. */
fun Context.themeColor(@AttrRes attr: Int): Int {
    val value = TypedValue()
    theme.resolveAttribute(attr, value, true)
    return value.data
}
