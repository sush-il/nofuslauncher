package app.olauncher.data

object Constants {

    object Key {
        const val FLAG = "flag"
        const val RENAME = "rename"
        const val FOLDER_NAME = "folder_name"
        const val PRESELECT_APP = "preselect_app"
    }

    object Dialog {
        const val DIGITAL_WELLBEING = "DIGITAL_WELLBEING"
    }

    object DateTime {
        const val OFF = 0
        const val ON = 1
        const val DATE_ONLY = 2

        fun isTimeVisible(dateTimeVisibility: Int): Boolean {
            return dateTimeVisibility == ON
        }

        fun isDateVisible(dateTimeVisibility: Int): Boolean {
            return dateTimeVisibility == ON || dateTimeVisibility == DATE_ONLY
        }
    }

    val CLOCK_APP_PACKAGES = arrayOf(
        "com.google.android.deskclock", //Google Clock
        "com.sec.android.app.clockpackage", //Samsung Clock
        "com.oneplus.deskclock", //OnePlus Clock
        "com.miui.clock", //Xiaomi Clock
    )

    const val FLAG_LAUNCH_APP = 100
    const val FLAG_HIDDEN_APPS = 101

    const val FLAG_SET_HOME_APP_1 = 1
    const val FLAG_SET_HOME_APP_2 = 2
    const val FLAG_SET_HOME_APP_3 = 3
    const val FLAG_SET_HOME_APP_4 = 4
    const val FLAG_SET_HOME_APP_5 = 5
    const val FLAG_SET_HOME_APP_6 = 6
    const val FLAG_SET_HOME_APP_7 = 7
    const val FLAG_SET_HOME_APP_8 = 8

    const val FLAG_SET_SWIPE_LEFT_APP = 11
    const val FLAG_SET_SWIPE_RIGHT_APP = 12
    const val FLAG_SET_CLOCK_APP = 13
    const val FLAG_SET_CALENDAR_APP = 14
    const val FLAG_SET_SCREEN_TIME_APP = 15
    const val REQUEST_CODE_LAUNCHER_SELECTOR = 678
    const val REQUEST_CODE_WIDGET_CONFIGURE = 679
    const val WIDGET_HOST_ID = 1024
    const val WIDGET_GRID_COLUMNS = 6

    /** The blocks on the home screen, in the default order (top to bottom). */
    const val BLOCK_CLOCK = "clock"
    const val BLOCK_SCREEN_TIME = "screenTime"
    const val BLOCK_APPS = "apps"
    val HOME_BLOCKS = listOf(BLOCK_CLOCK, BLOCK_SCREEN_TIME, BLOCK_APPS)

    /**
     * Where the home blocks sit vertically. Spread = the clock stays on top and the apps fill the space under it
     * (centred, or at the bottom for SPREAD_BOTTOM); the others stack all blocks together.
     */
    const val STACK_SPREAD = 0
    const val STACK_TOP = 1
    const val STACK_CENTER = 2
    const val STACK_BOTTOM = 3
    const val STACK_SPREAD_BOTTOM = 4

    /** Choices for the gap between home blocks, in dp. */
    val BLOCK_GAPS_DP = listOf(0, 8, 16, 32, 56, 88)

    const val LONG_PRESS_DELAY_MS = 150L
    const val ONE_HOUR_IN_MILLIS = 3600000L
    const val ONE_MINUTE_IN_MILLIS = 60000L

    const val MIN_ANIM_REFRESH_RATE = 30f
    const val URL_DUCK_SEARCH = "https://duck.co/?q="

    const val DIGITAL_WELLBEING_PACKAGE_NAME = "com.google.android.apps.wellbeing"
    const val DIGITAL_WELLBEING_ACTIVITY = "com.google.android.apps.wellbeing.settings.TopLevelSettingsActivity"
    const val DIGITAL_WELLBEING_SAMSUNG_PACKAGE_NAME = "com.samsung.android.forest"
    const val DIGITAL_WELLBEING_SAMSUNG_ACTIVITY = "com.samsung.android.forest.launcher.LauncherActivity"
    const val WALLPAPER_WORKER_NAME = "WALLPAPER_WORKER_NAME"
}