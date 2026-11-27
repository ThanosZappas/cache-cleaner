<p align="center">
  <img src="docs/icon.svg" width="160" alt="Cache Cleaner icon: a broom with sparkles on a midnight-blue tile">
</p>

<h1 align="center">Cache Cleaner</h1>

<p align="center">
  A small, offline Android cleaner with one big Clean button.<br>
  No ads, analytics, trackers, accounts, upsells or network permission.
</p>

<p align="center">
  <img alt="Android 8+" src="https://img.shields.io/badge/Android-8.0%2B-8C96F0?logo=android&logoColor=white&labelColor=1B1F3B">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-8C96F0?logo=kotlin&logoColor=white&labelColor=1B1F3B">
  <img alt="No internet permission" src="https://img.shields.io/badge/network-none-8C96F0?labelColor=1B1F3B">
</p>

Kotlin + Jetpack Compose (Material 3), min SDK 26, target SDK 37.

## Build

Requirements: JDK 17 and an Android SDK with platform 37 (set `sdk.dir` in `local.properties`
or `ANDROID_HOME`).

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # JVM tests: schedule math, scanner rules, deleter safety
./gradlew assembleRelease      # minified, unsigned; sign it with your own key
```

Install on a device with `adb install app/build/outputs/apk/debug/app-debug.apk`.

## Screens

- **Home**: the measured reclaimable size, the Clean button (progress ring while cleaning, then
  "freed" with the measured result), and the next scheduled clean if there is one.
- **Categories**: a switch per category, with its measured size and what it needs, if anything.
- **Schedule**: Off / Daily at a time / Custom date and time with an optional repeat, plus a
  switch for the "finished" notification.
- **Settings**: theme (system/light/dark), wallpaper colors on Android 12+, permission status,
  version.

## What gets cleaned

| Category | Default | Rule |
|---|---|---|
| App caches | on | This app's own cache always. Other apps' caches only through Shizuku (below). |
| Temporary files | on | `*.tmp`, `*.temp`, and the contents of folders named `cache` / `.cache` in shared storage. |
| Thumbnails | on | Contents of `.thumbnails` folders. |
| Empty folders | off | Folders with nothing in them. Standard folders (DCIM, Download, Pictures, …) are kept. |
| Leftover APKs | off | `.apk` files in `Download/` whose app is installed at the same or newer version, plus APKs that fail to parse. APKs changed in the last 10 minutes are skipped (download in progress). |
| Log files | on | `*.log` and `*.log.N` in shared storage. |

Safety rules: `Android/` (data, obb, media) is never touched, symlinks are never followed,
`.nomedia` files are kept, folders are deleted only if still empty at delete time, and each
file belongs to exactly one category, so sizes never add up twice.

Empty folders and APKs show a confirmation dialog listing what will go before a manual clean.
Scheduled cleans **skip** those two categories, because nobody is there to confirm.

Sizes are only ever measured: file sizes from the scan, and "freed" counts only files whose
delete succeeded. For other apps' caches, the system's own numbers before and after are used.
Where nothing can be measured (missing permission, no Shizuku), no number is shown.

## Permissions

| Permission | Why | How it's granted |
|---|---|---|
| All files access (`MANAGE_EXTERNAL_STORAGE`, Android 11+) | Read and delete junk in shared storage | System settings page, opened from the app with an explanation |
| `READ/WRITE_EXTERNAL_STORAGE` (Android 8–10 only) | Same, on older Android | Runtime dialog |
| Usage access (`PACKAGE_USAGE_STATS`) | Lets `StorageStatsManager` report other apps' cache sizes. Only asked for once Shizuku is ready | System settings page |
| `POST_NOTIFICATIONS` (Android 13+) | The "scheduled clean finished" notification, which can be turned off | Asked when a schedule is first turned on |
| `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `FOREGROUND_SERVICE` | Added by WorkManager to run and restore scheduled cleans | Automatic |
| `moe.shizuku.manager.permission.API_V23` | Added by the Shizuku library | Shizuku's own dialog |

There is **no** `INTERNET` permission. WorkManager's `ACCESS_NETWORK_STATE` is removed in the
manifest, because the app never uses network constraints. There is no `QUERY_ALL_PACKAGES`:
installed apps are found through a launcher-intent `<queries>` entry. An APK whose app has no
launcher icon therefore looks "not installed" and is kept.

## Shizuku (other apps' caches)

Since Android 11, normal apps can't clear other apps' caches, and this app doesn't use hidden
APIs to try. [Shizuku](https://shizuku.rikka.app/guide/setup/) is a free app that lets apps run
shell-level commands after you start it over wireless debugging or ADB (or with root).

When Shizuku is installed, running and has authorized Cache Cleaner:

1. The app asks for **Usage access** so it can measure all apps' cache size
   (`StorageStatsManager.queryStatsForUser`).
2. Cleaning starts a Shizuku *user service* (`CacheTrimService`) that runs
   `pm trim-caches 999999999999999`. That's the same command as `adb shell pm trim-caches`: it asks
   the system to free more space than exists, which clears every app's cache.
3. "Freed" for this category is the system-measured drop in total cache size.

Without Shizuku, the category shows **Needs Shizuku** (or "not running" / "not authorized") with
a button to fix it, and only this app's own cache is cleaned. On most phones Shizuku has to be
started again after each reboot, and scheduled cleans then fall back to the app's own cache.

## Scheduling

Scheduled cleans use WorkManager, so they're approximate: Android may delay them in Doze or
battery saver. Each run enqueues the next one, which keeps daily runs on the chosen wall-clock
time; periodic work would drift. WorkManager stores its jobs and restores them after a reboot,
and the app also re-creates a lost schedule whenever it starts.

**Xiaomi / Redmi / POCO (MIUI, HyperOS):** the Schedule screen shows a card with buttons for
**Autostart** (needed so jobs come back after a reboot) and **Battery saver → No restrictions**.
If Android reports background use as restricted for the app on any phone, a warning explains
that scheduled cleans won't run.

## Google Play notes

The manifest avoids `QUERY_ALL_PACKAGES`, exact alarms and `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
All files access still needs a Play Console declaration, and Google decides whether a cleaner
qualifies; it may be refused. Sideloading and F-Droid have no such limit.

## Dependencies

| Library | Why |
|---|---|
| Compose BOM, `ui`, `material3`, `ui-tooling(-preview)` | UI (tooling is debug-only) |
| `activity-compose`, `core-ktx` | Activity host, permission launchers, notification compat |
| `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose` | Lifecycle-aware state, ViewModels |
| `navigation-compose` | Single-activity navigation between the four tabs |
| `datastore-preferences` | Settings |
| `work-runtime` | Scheduled cleans that survive reboot |
| `dev.rikka.shizuku:api` + `provider` | Optional Shizuku integration |

There's no Hilt (`AppContainer` wires the few objects by hand), no icon library (six vector
drawables), and no serialization plugin (string routes).

## Code map

```
app/src/main/java/com/cachecleaner/
  CacheCleanerApp, AppContainer, MainActivity
  clean/      Model, SharedStorageScanner (one pass, pure JVM), Deleter, ApkInspector, CleanEngine
  shizuku/    ShizukuManager (state + user service), CacheTrimService (runs in Shizuku), AIDL
  schedule/   ScheduleConfig (next-run math), CleanScheduler (WorkManager), CleanWorker, Notifier
  system/     AccessChecker (permissions, background limits), SystemScreens (settings intents)
  data/       SettingsRepository (DataStore)
  ui/         AppNav, CleanViewModel, PrefsViewModel, shared components, one package per screen
```

The launcher icon is a broom with sparkles on a Midnight tile (`#1B1F3B`, accent `#8C96F0`), as an
adaptive icon with a monochrome layer for themed icons (`mipmap-anydpi/ic_launcher.xml`). The app
theme uses the same colors (`ui/theme/Theme.kt`, `Brand`); wallpaper colors are off by default and
can be turned on in Settings.

## Verified so far

- `./gradlew assembleDebug`, `assembleRelease` (R8) and `lintDebug` succeed. Lint only reports
  newer library versions; the versions are pinned to ones already in the local Gradle cache.
- 16 JVM unit tests pass: next-run math (daily, DST, custom with repeats), scanner classification
  and protected folders, and deleter safety (`.nomedia` kept, re-check before deleting folders).
- The merged manifest has no `INTERNET` or `ACCESS_NETWORK_STATE`.
- On a Xiaomi Mi 10T Pro (Android 12, MIUI 14): installs, launches without crashes, renders in
  dark mode with wallpaper colors. A custom weekly schedule registered with JobScheduler for the
  right time and survived reinstalling.
- `pm help` on that phone confirms the `pm trim-caches DESIRED_FREE_SPACE` syntax.

## Not verified yet

- **Shizuku end to end**: binding the user service, running the trim through it, and the
  Usage-access before/after measurement. Shizuku wasn't available on any test device.
- **A real clean on a device**: covered only by the JVM tests on a temporary folder. Nothing was
  deleted on the test phone, and the emulator run was stopped before it booted.
- **A scheduled clean actually running**, its notification, surviving a reboot, and the MIUI
  Autostart / Battery saver shortcuts. These OEM screens differ between MIUI and HyperOS versions;
  each has a fallback to the app's settings page.
- **The Categories, Schedule and Settings screens as rendered** (MIUI blocks adb taps), and light
  mode, the indigo fallback theme and the time/date pickers.
- **Other Android versions**: the Android 8–10 runtime-permission path, Android 11, 13 and newer,
  and target SDK 37 behavior on Android 17.
- **The minified release build at runtime**, including the R8 keep rule for the Shizuku service.
- **Leftover-APK detection with real installed apps** (only the rules are unit-tested), and the
  media-index refresh after deletes on Android 10 and older.
- **Google Play acceptance** of the All files access declaration.
