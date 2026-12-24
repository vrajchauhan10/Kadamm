# Kadamm

Native Android walk/run tracker (app id `com.stride.run`, originally "Stride"). Java views built in code, no XML layouts, being moved page by page to Jetpack Compose; Health Connect code is Kotlin. Sessions are stored in a database (`Sessions.java`), step totals and settings in SharedPreferences, on the device, with an optional backup in the user's Google Drive.

## Build and install

- `./build.sh` builds offline with the toolchain in `tools/android-build` (JDK 17, Android SDK 35, Gradle 8.9; not in git) and writes `releases/kadamm-v<version>.apk`.
- `./build.sh install` also installs on the USB-connected phone. adb is `tools/android-build/sdk/platform-tools/adb`.
- The APK is a release build (debug signing key) so Android compiles it; a debuggable build is several times slower, so judge speed only on this one. `./build.sh debug` installs a debuggable build for `run-as`; put the normal one back afterwards.
- `python3 tests/e2e.py [name ...]` runs the on-device UI checks (screenshots in `tests/screens/`). It refuses to tap unless Kadamm is in the foreground, so do not run it while the phone is being used.
- `gradle :app:testDebugUnitTest` runs the merge rules; `tests/instrumented.sh` runs the sync against simulated Zepp, Vivo, Fit and phone data in the separate "Kadamm TEST" app. Never run `connectedAndroidTest` without `-Pstress`: it would uninstall the real app and its data.
- The app supports Android 8 (API 26) and up: after using a new Android call, run `gradle :app:lintDebug` and look for `NewApi`.
- The test phone is a Samsung SM-S721B on Android 16. Verify UI changes on it; there is no emulator.

## Releasing a change

Every round of changes gets a new version: bump `version.properties`, set `APP_VERSION` in `MainActivity.java` to match, add a `CHANGELOG.md` entry, and keep the old APKs in `releases/`. Bump the version before the first build of a round, so the previous APK isn't overwritten. `./release.sh` publishes the version as a GitHub release (asset `Kadamm-<version>.apk`), which installed apps (9.2+) offer as an update. Keep the application id and debug signing key so updates preserve installed data.

## Code map

- `MainActivity.java` — all screens (Today, History, Profile, Goals, step sources, session detail). Most of it is dense one-line methods from earlier versions; newer methods are multi-line.
- `RecorderService.java` — foreground service that records a session (GPS, step sensor, notification).
- `DaySteps.java` — all-day step totals from the hardware step counter, and the one place screens ask for a day's total (the sync's merge plus what the phone counted since).
- `SyncManager.kt` — the sync: `SyncEngine` reads every `HealthDataSource` (`HealthSources.kt`), stores it in `HealthStore.kt` (Room, `kadamm_health.db`), and `HealthView.kt` works out the changed days with the rules in `HealthMerge.kt` (pure Kotlin, unit tested) into rollups and the `kadamm_health` preferences every screen reads. `SyncWorker` (WorkManager, every 15 minutes) runs it, then `StepSyncJob.after`. New measure: add it to `Metric` (`HealthRecords.kt`), `HealthConnectSource.TYPES` and `record()`, and the manifest. New table column: raise the `HealthStore` version and add a migration.
- `StepWatch.java` — foreground service that keeps counting with the app closed and starts auto-tracked sessions.
- `DriveSync.java` — backup to the user's Google Drive app folder (scope `drive.appdata`; OAuth client "Kadamm Android" in Google Cloud project `kadamm`, published "In production" since 13 Dec 2026, tied to the package and debug signing key). `Snapshot.java` — what a backup holds and how two are merged. New SharedPreferences data must be added there, and deletions go through `Snapshot.deleted`/`deleteSessions`.
- `PRIVACY.md` (public, linked from Google's sign-in) and `MainActivity.PRIVACY` hold the same text: change both when data handling changes.
- `HealthSync.kt` / `HealthConnectActivity.kt` — Health Connect permissions, app names and consent. `MainActivity.sourcesData` fills the Data sources page (status, fixes, order, sync log).
- `Gait.java` — walk/run and moving/stopped decisions from step readings; plain Java, so recorded timelines can be replayed through it.
- `LockWidget.java` — lock-screen widgets (keyguard category). vivo's editor only lists apps signed with vivo's key (`StaticCheckSignUtils` in SystemUIPlugin), so there `StepWatch`'s lock-screen card (setting `lockSteps`) is used instead.
- `ShareStudio.java` — the share screen (map card, photo with movable pieces, sticker) and the share targets (WhatsApp, Instagram, Snapchat…); `ShareCard.java` draws the map card. A whole day is shared as one made-up session of type "Day" (`MainActivity.shareDay`).
- `Sessions.java` — the saved sessions (database `kadamm_sessions.db`; small details in memory, long lists `BIG` read on demand by `Session`, a JSONObject). `Sessions.all`/`DaySteps.sessions` is shared and read-only; save with `Sessions.save`/`Snapshot.updateSessions`. In loops use `Sessions.size(o,"route")`, never `optString("route")`, which reads the row. `tests/stress.sh` tries 20,000 sessions in a separate "Kadamm TEST" app (`check` compares the move, `adb … WrapPreview --ez storeTest true` the backup round trip).
- `SleepTracker.java` — each night from its best source; `SleepScore.java` — its score and tip, plain Java with unit tests. `RecoveryScore.java` — Recovery from HRV, resting heart rate, Sleep score and warning signs against your normal, each with its signed effect, plain Java with unit tests; `Pro.recovery` collects the readings. A part nobody measured is left out of the score.
- `SessionMetrics.java` — per-session analysis (zones, effort, splits, cadence, stride, elevation, best efforts, heart rate) and cross-session fitness; `MetricViews.java` draws its charts and badge medals. `brief()` (figures only, every session kept in memory) is for anything that loops over sessions; `of()` (with charts) only for the one being shown, as just 60 are kept and people have 2,000+ sessions. Use `DaySteps.sessionsOn` for one day's.
- `glass/` — the Compose design system for the glass redesign (plan in `UI_AUDIT.md`). `Tokens.kt` holds every colour and size (`Palette`, "Deep Ocean"; `GlassContrastTest` must pass for any change), `Theme.kt` the Outfit type, springs and idle clock. `Cards.kt`: cheap gradient glass for every card, never blur. `Blur.kt`: real blur (Haze), only for the dock, menu, sheets and dialogs, which must sit in the page (another window can't blur it). `Views.kt`: `GlassShell` is the app's frame (moving background, page, dock, side menu, `SyncCapsule`) with the old Android pages inside it; `ViewColors`/`GlassDrawable` give those pages the same colours and cards. `Popup.kt`: every confirmation, picker and bottom sheet goes through `MainActivity.dialog()`/`picker()`/`GlassPopup.sheet`, which blur the page behind (vivo ignores Android's window blur). `Home.kt` (top of Home), `Week.kt` and `Sleep.kt` are pages already moved: each is a class with state that `MainActivity` fills, put on the page with `addGlass`; the cards below on Home are still views (`glass(radius, tone)`). `Settings.kt`: pages made of settings (Settings, Notifications, Auto, Permissions, Step sources) are a `SettingsForm` built in Java (`settingsForm()` and the like) and shown again with `showForm()` after a change. `Sources.kt` is Data sources, with the order dragged by handles. `SyncCapsule.kt` holds the hand-drawn "Updated" path. `GalleryActivity` shows every component; open it with adb in the `-Pstress` app, with `--ez dark`, `--ez blur` and `--es show sheet|dialog`.
- `RouteView`, `ActivityChartView` — custom drawn views.

## Rules

- Never show estimated or made-up sensor data as real; show an unavailable state instead.
- Sources are never added together. Each 15 minutes comes from one source: the highest in the user's order (`SourceOrder`) that has data then. Days from before 12.0 (`frozenDays`) keep the totals they were shown with.

## Working rules

- Android app, tested on a physical device over USB (adb).
- Work autonomously. Do not ask questions unless blocked. Make reasonable assumptions and list them at the end.
- Read only the files needed. Use grep/glob before opening files. Never re-read unchanged files.
- Edit with small diffs, never rewrite whole files.
- Keep replies short: no explanations of obvious steps, no code echoes.
- Verify every fix on the device (adb install, logcat, screenshots) before moving on.
