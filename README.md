# Neo Launcher

A monochrome, neo-brutalist Android home-screen launcher built with Kotlin and Jetpack Compose.

- Sharp 90-degree corners, thick ink borders, hard offset shadows that "press down" on tap
- Paper / ink palette (light + dark) with ONE optional accent colour, used only in tiny places
- No app icons anywhere: apps are shown as stylised names only
- Widgets: Clock (rolling digits), Weather (Open-Meteo), Calendar, Battery (segment bar)
- App drawer opens ONLY from the APPS button (rectangle wipe from the button), A-Z rail, instant search
- Dedicated Settings page with custom square toggles / segmented controls
- No filler text, taglines or quotes. Every label is functional.

## Build and run

1. Open this folder in **Android Studio (Ladybug 2024.2 or newer)**. It syncs Gradle automatically (JDK 17+).
2. Run the `app` configuration on a device or emulator (Android 8.0 / API 26 or newer).
3. Press Home and choose **Neo Launcher** > **Always**, or use Settings > System > DEFAULT LAUNCHER.

Command line: `./gradlew assembleDebug` (APK ends up in `app/build/outputs/apk/debug/`).

## Permissions

| Permission | Why |
|---|---|
| `INTERNET` | Weather and city lookup from Open-Meteo (no API key) |
| `ACCESS_COARSE_LOCATION` | Automatic weather location (manual city also available) |
| `READ_CALENDAR` | Upcoming events in the calendar widget |
| `REQUEST_DELETE_PACKAGES` | The UNINSTALL action in the long-press app menu |

Runtime permissions are requested only when you tap the relevant widget or setting.

## Project structure

```
app/src/main/
  AndroidManifest.xml            HOME + DEFAULT launcher filters, singleTask
  java/com/neolauncher/
    MainActivity.kt              Activity, permissions, role request, system bars
    LauncherViewModel.kt         State holder (apps, dock, weather, calendar, battery, settings)
    HostActions.kt               Things only the Activity can do
    data/                        Models, DataStore settings, apps (LauncherApps), weather, calendar, battery
    ui/LauncherRoot.kt           Layer stack: home, drawer, settings, sheets, launch transition, back handling
    ui/theme/Design.kt           Palette, motion, haptics, typography
    ui/components/Brutal.kt      BrutalBox, PressRow, toggles, choice, field, glyphs, paper grain
    ui/home/                     HomeScreen + Clock / Weather / Battery / Calendar widgets
    ui/drawer/AppDrawer.kt       Drawer with reveal, search, A-Z rail
    ui/settings/SettingsScreen.kt  Settings and the dock / hidden apps / calendars sub-pages
  res/font/                      Anton + Space Mono (SIL Open Font License 1.1)
```

## Notes

- Animations: Settings > MOTION > FULL / REDUCED / OFF. The system animator scale is respected too.
- Weather glyphs animate in short bursts every few seconds instead of continuously, to save battery.
- Hidden apps and the dock are stored as stable component + user keys, so work-profile apps are handled.
- Fonts are bundled locally: Anton (display) and Space Mono (labels), both under the SIL OFL 1.1.
