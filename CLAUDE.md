# Nofus Launcher: project guide for Claude

A minimal, text-only Android launcher. It is a fork of Olauncher (GPL-3.0) that has been restyled and extended a lot.
Read this first. **Keep it up to date** (see the last section).

The user is a junior developer who wants to learn: follow the working style in their global `~/.claude/CLAUDE.md`
(terse answers, a short "LEARN" note before each meaningful step, brief "what/why/impact" after changes).

## Rules that apply to everything

- **Never mention the reference launcher** this app is modelled on, anywhere that gets committed: code, comments,
  strings, commit messages, PR text, this file. Say "the reference launcher" if you must.
- **Local reference material** (spec, screenshots, a sample backup file) lives in a folder that is listed in
  `.git/info/exclude`. It is never committed and never added to `.gitignore`. Its `REQUIREMENTS.md` is the detailed spec and
  decision log. Read it when you need design details; update its status section as work lands.
- **Git**: author email must be the GitHub noreply one (`34659821+sush-il@users.noreply.github.com`, already set globally).
  **No `Co-Authored-By` / "Generated with" lines** in commits or PRs. Work on a feature branch, commit as you go,
  one logical change per commit. The remote `origin` is the user's fork `sush-il/nofuslauncher`.
  Only push when the user asks.
- Only build features we actually have or the user asked for. Do not add UI for features that do not exist.
- The package id is still `app.olauncher` (`.debug` for debug builds). It must be changed before any public release,
  or it will clash with Olauncher.

## Build, test, run

```
./gradlew :app:assembleDebug          # build
./gradlew :app:testDebugUnitTest      # unit tests (a few, mostly search matching)
```

Development is in WSL2 (Fedora); the phone is connected over USB to Windows. `adb` from Windows works from WSL:
`/mnt/c/Users/SushilBhandari/tools/platform-tools/adb.exe` (copy the APK to a Windows path first, e.g.
`C:\Users\SushilBhandari\tools\apk\app-debug.apk`, then `adb.exe install -r <path>`).
The debug app is `app.olauncher.debug`, activity `app.olauncher.MainActivity`. Its saved settings can be read/edited with
`adb shell run-as app.olauncher.debug ...` (file `shared_prefs/app.olauncher.xml`).

**Safety when driving the phone** (we had two incidents):
- Before every tap, check the foreground window (`dumpsys window | grep mCurrentFocus`) is our app. Stop if not.
- Never tap on rows of the app drawer list while testing: it launches real apps.
- Screenshots can capture private notifications. Delete screenshots after use. Do not change phone settings without
  asking and noting the old value (the screen timeout was left at 10 minutes once and still needs resetting by the user).
- After `install`, wait a few seconds before touching: Android shows "app is being updated" and drops input.
- `screenrecord` + `ffmpeg` frame extraction is good for judging animations.

## How the app works

Single activity (`MainActivity`) with a navigation graph (`res/navigation/nav_graph.xml`). Classic Views + ViewBinding, no Compose.
`MainViewModel` is shared by all fragments (app list, usage stats, events). `Prefs` wraps one SharedPreferences file.

**Screens (fragments)**: `HomeFragment` (clock, date, home apps, screen-time pill), `AppDrawerFragment` (search, folders, A-Z strip,
app list), `WidgetsFragment` (widget page: 6-column grid, Edit mode to move/resize, swipe left goes back, no back button; `WidgetPickerSheet` adds widgets: app list, then that app's widgets with previews), `SettingsMenuFragment` and its sub pages `HomeSettings`, `DrawerSettings`, `GesturesSettings`,
`WallpaperSettings`, `FontSettings` (Typography), `FoldersSettings`, `FolderEdit`, `TransparencySettings`, `BackupSettings`.

**Bottom sheets/dialogs** (all slide up, drag down to close, built on `DragDismissLayout`): `WidgetPickerSheet` (grouped widget picker), `AppActionsDialog` (long press an app, drawer or home),
`FolderSheetDialog` (open a folder), `ChoiceSheet` (replaces popup menus: list or number chips), `QuickSettingsDialog` (long press home),
`RearrangeDialog` (drag to reorder rows; used for the home apps and for the home blocks).

**Custom views**: `SettingsRow` (every settings row: icon bubble, title, subtitle, chevron/switch/custom trailing view),
`AlphabetRailView` (A-Z strip), `ThemeCirclesView` (theme/colour circles), `AppLetterDecoration` (letter headers drawn by an
ItemDecoration, no extra list rows).

### Data
- **Home apps** are 8 fixed slots in prefs (`appName1..8`, `appPackage1..8`, ...). Always go through `Prefs.readHomeSlots()`,
  `writeHomeSlots()`, `compactHomeApps()`, `setHomeApp()`, `homeSlotOf()`. Empty slots are hidden on home. An app can be on home only once.
  `homeAppsNum` is how many slots are shown.
- **Folders**: JSON in prefs (`AppFolder(name, apps)`, app id = `package|user`, same key format as hidden apps). In the drawer they are `AppModel.FolderRow` items, sorted A-Z at the top. Apps inside a folder are hidden from the main list unless `Prefs.showFolderAppsInList` (Drawer settings, off by default). They are only hidden while browsing: searching still finds them (the adapter gets a `hiddenWhenBrowsing` predicate).
- **Widgets**: JSON list of `WidgetEntry(id, mono, x, y, w, h)` in prefs (grid cells; `x = -1` = not placed yet; `Prefs.widgetGridColumns` records the column count they were saved for, `WidgetsFragment.migrateGrid()` rescales when `Constants.WIDGET_GRID_COLUMNS` changes). Widget ids belong to the phone and cannot be backed up.
  They are hosted with the **application context** on purpose: an Activity context makes AppCompat swap `ImageView` for `AppCompatImageView` inside the widget, RemoteViews cannot drive it, and the widget shows "Couldn't add widget". `WidgetGridView` does the grid, drag and edge-handle resize.
- **Home blocks**: `fragment_home.xml` (and the landscape copy) is a vertical `homeBlocks` stack of three direct children: `dateTimeLayout` (clock), `tvScreenTime` (pill) and `homeAppsLayout` (apps, takes the remaining height). `Prefs.homeBlockOrder` holds their order; `HomeFragment.applyBlockOrder()` moves the views. Change the order in Home settings > Arrange home. `Prefs.homeStackAlignment` (spread = apps fill the space under the clock, the original look; `Prefs.homeBottomAlignment` then puts the apps at the bottom of that space; top / center / bottom = blocks are only as tall as needed). The settings sheet shows these as five options and `Prefs.homeBlockGap` (dp between blocks) are applied in `HomeFragment.applyBlockLayout()`. New blocks (our own widgets) should be added as more children plus an entry in `Constants.HOME_BLOCKS`.
- **Backup** (`data/BackupManager.kt`): JSON `{metadata, data}` with a flat `data` map. Settings the reference launcher also has use **the same key names and
  value formats** (`favoriteApps`, `completelyHiddenApps`, `customAppNames`, `appGroups`, `classicHomeAlignment`, `app_theme_preference` 0 auto/1 black/2 dark grey/3 white, ...).
  Our own settings use their own keys in the same map. Unknown keys are ignored on import. If you add a setting, add it to export and import.
- Defaults on first run: `HomeDefaults` fills home with Phone, Messages, browser, camera.

### Settings pages
- Keep them **flat and minimal**: a plain `SettingsSectionHeader` followed by a `SettingsGroup` of `SettingsRow`s. No collapsible groups (tried, users found them harder).
  Rows have a title only; a second line is used just for the current value (e.g. "Left", "Medium"), never for a description.

### Theming (important, easy to break)
- Colours are **theme attributes** (`?attr/surfaceBase`, `surfaceCard`, `textOnSurface`, `textOnSurfaceMuted`, ...) defined in both `values/styles.xml` (light) and
  `values-night/styles.xml` (dark). `values-night` must contain only `AppTheme`; everything else lives in `values/`. Custom views read them with `Context.themeColor(R.attr.x)`.
- Theme choices (`ThemeChoice`): auto, black, dark grey, white. `Prefs.nightMode()` turns "follow system" into a plain light/dark (letting AppCompat do it gave dark text on dark).
- `MainActivity` handles `uiMode` itself, so AppCompat does **not** rebuild it on a mode change. `applyThemeChoice()` therefore always calls `recreate()` once, and `onConfigurationChanged` calls `recreate()` when the effective light/dark mode differs from the one the activity was built with (system flips while theme is Auto); without it the window stays black while text turns dark.
  `MainActivity.onStop` skips "go back to home" while `isChangingConfigurations`, so theme/font/text-size changes keep you on the same screen.
- `ThemeTransition` plays the circular reveal after the rebuild (old screenshot on top, circle grows from the tapped point).
- Background: solid colour by default (`applyWindowBackground`), or the phone wallpaper if "System Wallpaper" is on **and the theme is dark** (`Prefs.wallpaperActive()`): a light theme's dark text is unreadable on a dark wallpaper, so with a light theme the setting is kept but ignored (the wallpaper row says so). In wallpaper mode the window is set to `PixelFormat.TRANSLUCENT`; without it nothing clears old frames and a transparent list smears while scrolling.
- Font: Space Grotesk static Medium + Bold in a font family (`res/font/space_grotesk.xml`); users can pick other fonts (overlays in `styles.xml`). Always use `?attr/mainFontFamily`,
  never a hard-coded font. Bold is a text style (`mainTextStyle`). Text size is the global font scale (`Prefs.textSizeScale`).
- **Landscape**: `layout-land/` has its own `fragment_home.xml` and `fragment_app_drawer.xml`. Change both together.

### Behaviours worth knowing
- Swipe up opens the drawer (transition style is a setting; default is Slide: the drawer rises from the bottom while home moves up and out). Swipe down opens the notification shade (toggle). Long press opens quick settings (toggle).
- Swipe left opens the swipe-left app. Swipe right opens the swipe-right app, unless the **widget page** is on; then swipe right opens the widget page (slides in from the left) and the swipe-right app is paused (its settings rows grey out).
- Per-app time uses usage stats (`EventLogWrapper`), refreshed at most once a minute, optional, needs "usage access".
- Long-press an app in the drawer: sheet with add to home / remove from home, hide, folder, screen time, app info, uninstall, rename (pencil).
  Long-press a home app: remove from home, change app, folder, rearrange, screen time, app info, uninstall, rename.
- Tapping this app in the drawer opens its settings.
- Leaving the activity resets to home (`backToHomeScreen`), except while `MainViewModel.isWidgetFlowOpen` (a widget's bind prompt or setup screen is open); otherwise the widget page is destroyed and the widget is never added.
- Removed from Olauncher on purpose (UI and code): rate/share/pro/welcome pop ups, daily wallpaper, double-tap-to-lock (and its accessibility service / device admin), language picker, about links. The app needs no INTERNET permission.

## Features (keep this list current: `[x]` done, `[ ]` not done)

- [x] Text-only home: clock (optional dot-matrix style), date, home apps (0-8), alignment, clock alignment, bullet dots, status bar toggle
- [x] Per-app time on home and in the drawer (optional); total screen-time pill on home (optional, on by default)
- [x] Home blocks (clock, screen time, apps): reorder (Arrange home), vertical position (spread/top/center/bottom) and spacing, all in Home settings
- [x] Home app sheet, Rearrange apps (drag), add to home goes to the end, no duplicates, empty slots hidden, first-run default apps
- [x] App drawer: pill search, letter headers, A-Z strip (A-Z and #, bulge + circle animation, side and on/off settings), hidden apps, Google/system app visibility,
  private space, auto-keyboard (off by default), label alignment, transition style
- [x] Folders: create/edit with app search, add from app sheet, open as a bottom sheet
- [x] Themes: auto/black/dark grey/white, light and dark, circular reveal, quick settings sheet, wallpaper source + immersive colour, transparent drawer
- [x] Typography: 5 fonts, text size, bold
- [x] Gestures: swipe left/right apps (with toggles), swipe down, long press toggles
- [x] Widget page: widgets from other apps, grid with Edit mode (move, resize by edge handles, per-widget grayscale, remove), opens on swipe right
- [x] Transparency page, Backup & Restore (reference-compatible JSON)
- [ ] Widget page extras: invert option for monochrome, show the page's first-time hint
- [ ] Our own built-in widgets (the screen-time pill is the only one so far); more settings keys the reference format has but we do not
- [ ] Theme the settings pages by the "dark grey" choice (they use the dark palette)

## Next steps / known gaps

1. Verify on the phone: adding a widget end to end (bind permission prompt, finishing a setup screen), monochrome look, remove. Checked: render, move/resize persist, setup screen opens, cancel is clean.
2. Not yet verified on a device: first-run default home apps (needs a fresh install), the drawer in light mode, landscape, importing the reference launcher's backup file.
3. Widgets from other apps cannot match our design; monochrome is the only styling. Consider an invert mode for dark backgrounds.
4. Change the package id before release; replace the launcher icon.
5. Unused Olauncher leftovers were removed (daily wallpaper, double-tap-to-lock service and device admin, promo/rate/share code, network permission). They are in git history if ever needed.

## Maintaining this file

When you finish a feature, change behaviour, or learn something non-obvious, **update this file in the same commit**: tick or add items in the
feature list, adjust "How the app works", and refresh "Next steps". Also update the status section of the local `REQUIREMENTS.md`.
Keep it short and accurate; delete things that stop being true. Never put the reference launcher's name in it.
