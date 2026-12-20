# Kadamm sync and aggregation audit (Phase 1)

20 December 2026, version 11.4.0 (commit 33e0bb3). No code was changed.

**How each finding was checked**

- **Code**: follows directly from the source lines given.
- **Phone**: seen on the USB-connected vivo V2648 (Android 17, OriginOS 7), using read-only adb commands.
- **Unverified**: likely, but still needs a test.

Kadamm's own stored data and the individual Health Connect records were not read. The installed app is a release build, so adb can't open its data, and the phone was awake, so the app wasn't opened. Record counts per source are therefore still unknown.

Files are in `app/src/main/java/com/stride/run/` unless a path is given.

## 1. Summary

1. **The Amazfit data has no route into this phone.** Neither Zepp nor Google Fit is installed, in any profile. Vivo Health is the only app that has written to Health Connect here. No code change can bring in watch data until Zepp is installed, paired and allowed to share.
2. **Watch data that arrives late is lost for good.** Several reads happen once, are marked as done even when they found nothing, and never run again. A watch that syncs through its companion app is often late, so this would still lose data once Zepp is installed.
3. **There is no source priority.** The highest daily count wins. "Watch first" only covers Kadamm's own Wear OS app, which an Amazfit can't run.
4. **Failures are invisible.** Read errors are swallowed without logging, and the "synced" time is updated even when the read failed.
5. **Screens calculate the same figure in different ways**, so some numbers don't match.

Google Fit's API is not used anywhere in the code, so there is nothing to migrate.

## 2. Architecture today

There is no Room, WorkManager, Hilt, ViewModel, Flow or DAO. The UI is Java views built in code (`MainActivity.java`, 4,516 lines). Synced data is kept as JSON text in SharedPreferences, and sessions are in SQLite.

```mermaid
flowchart TD
  ZEPP["Zepp (Amazfit)<br/>NOT INSTALLED"] -.-> HC
  FIT["Google Fit<br/>NOT INSTALLED"] -.-> HC
  VIVO["Vivo Health<br/>com.vivo.exhealth"] --> HC[("Health Connect")]
  SENSOR["Phone step counter"] --> SW["StepWatch service"]
  SENSOR --> JOB["StepSyncJob, every 15 min"]
  SENSOR --> MA["MainActivity"]
  WEAR["Kadamm on Wear OS"] --> WB["WearListener / WearBridge"]
  HC --> HS["HealthSync.sync<br/>steps, distance, calories, session heart rate"]
  HC --> WH["WatchHealth.read<br/>sleep, heart rate, SpO2, HRV..."]
  HC --> HI["HealthImport<br/>walks and runs"]
  JOB --> HS
  JOB --> HI
  MA --> HS
  MA --> HI
  HCA["HealthConnectActivity"] -->|no lock| HS
  HS --> KH[("prefs kadamm_health (JSON)")]
  WH --> KH
  HI --> KH
  WB --> KH
  SW --> DSI["DaySteps.ingest"] --> KS[("prefs kadamm_steps (JSON)")]
  HS --> DB[("kadamm_sessions.db")]
  HI --> DB
  KH --> AGG["DaySteps / Vitals / Pro / Trends<br/>calculated on each read"]
  KS --> AGG
  DB --> AGG
  AGG --> UI["Screens, widgets, notifications"]
  KH -->|read directly| UI
```

## 3. What each source gives on this phone

| Source | Installed | Can write to Health Connect | Finding |
|---|---|---|---|
| Zepp | **No** | Nothing | No Amazfit route. No Amazfit name showed up in the Bluetooth service dump either |
| Google Fit | **No** | Nothing | Not a source on this phone |
| Vivo Health (`com.vivo.exhealth`, shown as "Origin Health") | Yes, 3.1.3.85 | Steps, distance, active calories, heart rate, sleep, exercise and route, speed, elevation, body temperature (all granted) | Has written data. Which types hold records is not yet known |
| Phone step counter | Yes | Not applicable | Permission granted, `StepWatch` running |

**Vivo Health declares no write permission for** SpO2, resting heart rate, HRV, stress, VO2 max, respiratory rate, weight, blood pressure, floors or total calories. Those can't come from Vivo Health through Health Connect.

**Zepp's types could not be checked.** Public sources disagree with each other, so this table needs filling in once Zepp is on the phone. Health Connect has no stress type, so Amazfit stress scores can't come through it. The stress Kadamm shows is its own calculation from heart rate.

**Kadamm's permissions:** every Health Connect read it asks for is granted, including background and history, except `READ_EXERCISE_ROUTES`. Background location, activity recognition and notifications are granted.

## 4. Findings

Severity: **Critical** means data is missing or wrong with normal use. **High** means it is wrong in common situations. **Medium** and **Low** are limited or cosmetic.

### Missing data

| # | Severity | Where | Root cause | Fix | Checked |
|---|---|---|---|---|---|
| A1 | Critical | Phone setup | Zepp isn't installed, so no watch data reaches Health Connect | Install Zepp, pair the watch, allow Health Connect sharing. Show "not installed" plainly in Integrations | Phone |
| A2 | Critical | `HealthSync.kt:274`, `:347` | Session heart rate is read once, 30 minutes after the end. `hrChecked` is set even if nothing was found | Re-read whenever new heart-rate records arrive for that time | Code |
| A3 | Critical | `HealthSync.kt:477` | Minute-level steps for a past day are skipped if already saved. Today's partial entry counts as saved, so each day freezes at its last sync. Empty days are never retried | Recalculate a day when its records change | Code |
| A4 | Critical | `HealthSync.kt:281-289` | A session's steps are read only from apps that wrote steps *today*. Just after midnight that list can be empty, so 0 is saved, and it is final if the session ended more than 6 hours ago | Use the sources present in the session's own time window | Code |
| A5 | High | `WatchHealth.kt:197`, `:210` | Heart rate older than yesterday is never re-read, and empty days are stored as finished | Same as A3 | Code |
| A6 | High | `HealthSync.kt:473-479`, `:294` | All 30 past days of minute steps are read from today's chosen app only. Days recorded by another app are saved as empty | Choose the source per day and time slot | Code |
| A7 | High | `HealthSync.kt:278`, `:414-419` | Minute steps for a session are read once, and an empty result is kept | Same as A2 | Code |
| A8 | High | `WatchHealth.kt:74`, `:90-240` | The whole result is rebuilt on each sync. If one metric's read fails, it is dropped from the saved copy, unless an older backup archive has it | Save per metric, and never replace good data with a failed read | Code |
| A9 | High | `HealthImport.kt:58` | The 3-hour timer is set before the import runs, so a failed import isn't retried for 3 hours | Set it only on success | Code |
| A10 | High | `HealthImport.kt:46-47`, `:105` | Only walking, hiking and running are imported. Cycling, swimming, gym and others are dropped silently | Store every exercise type | Code |
| A11 | Medium | `HealthImport.kt:59` | Automatic import looks back only 3 days, so a watch that syncs later is missed | Use change tokens | Code |
| A12 | Medium | `HealthImport.kt:154-158` | Routes that need consent are treated as "no route", with no message. The route permission is not granted on this phone | Ask for route access per workout and show the state | Code, Phone |
| A13 | Medium | `HealthSync.kt:237` | Distance and calories are read per app only for apps that wrote steps today | List sources separately for each metric | Code |
| A14 | Medium | `HealthSync.kt:193-197` | The list of apps comes from Health Connect's combined total. An app ranked low, or left out of Health Connect's priority list, may not appear, so Kadamm would never consider it | List apps from the records themselves | Unverified |

### Wrong totals

| # | Severity | Where | Root cause | Fix | Checked |
|---|---|---|---|---|---|
| B1 | Critical | `HealthSync.kt:72-77`, `DaySteps.java:419-423` | The highest whole-day count wins. If the watch saw the morning and the phone the afternoon, half the day is lost. If one app over-counts, it always wins | Choose by priority per time slot | Code |
| B2 | High | `DaySteps.java:401-421` | "Watch first" uses only `watchDays`, sent by Kadamm's Wear OS app. Amazfit data through Zepp gets no preference | Priority list with Zepp first | Code |
| B3 | High | `DaySteps.java:343`, `:422` | Vehicle steps are removed from the phone's count only. An app that also counted them is higher and wins, which cancels the "Leave out steps in vehicles" setting | Apply vehicle periods to the merged result | Code |
| B4 | High | `HealthSync.kt:75` | Google Fit's combined total wins when it is up to 40% above the best other app, so a day can be over-counted by up to 40% | Never rank Fit above an original source | Code |
| B5 | High | `HealthImport.kt:87-94` | Import keeps the larger daily figure from today's chosen app, and can restore an inflated total that `HealthSync` had corrected | One writer for daily totals | Code |
| B6 | Medium | `WatchHealth.kt:134`, `:200-204` | Resting heart rate, SpO2, weight and others take the median of every app's readings mixed together. Minute heart rate averages all apps | One source per slot. Weight uses the latest reading | Code |
| B7 | Medium | `HealthImport.kt:114-119` | When two apps hold the same workout, the one that starts first is kept, even if the other has the route and heart rate | Match workouts, then choose by priority | Code |
| B8 | Medium | `DaySteps.java:469-474` | Active calories use the higher of Kadamm's estimate and the measured figure, so an estimate can replace a measurement | Use measured when present, and label estimates | Code |
| B9 | Medium | `HealthSync.kt:228` | Days are only added or replaced. Records deleted in the source app stay in Kadamm | Handle deletions from change tokens | Code |

### Screens that don't match what was synced

| # | Severity | Where | Root cause | Fix | Checked |
|---|---|---|---|---|---|
| C1 | High | `HealthSync.kt:122-123`, `Pro.java:342` | The "synced" time is saved even when the read threw an error | Keep last success and last error per source | Code |
| C2 | High | `MainActivity.java:615`, `DaySteps.java:433` | Goals shows move minutes from sessions only. The widgets use the higher of sessions and Health Connect | One stored total for all screens | Code |
| C3 | High | `MainActivity.java:537` | Measured distance is kept for today only. Past days without a session show steps × stride length | Store daily distance and calories | Code |
| C4 | Medium | `MainActivity.java:2400`, `:2406` | The check for "did anything change" leaves out distance, calories and active minutes, so a sync that changed only those doesn't redraw the page | Screens observe the database | Code |
| C5 | Medium | `HealthConnectActivity.kt:95-100`, `MainActivity.java:1826-1828` | Vivo Health is missing from the "Open app" list and the Import sources, although it is the only active source here | Add it | Code |

### Reliability

| # | Severity | Where | Root cause | Fix | Checked |
|---|---|---|---|---|---|
| D1 | High | `HealthSync.kt`, `WatchHealth.kt`, `HealthImport.kt` | Errors are caught and ignored throughout. These three files contain one log line in total | Structured log and a debug screen | Code |
| D2 | High | `HealthConnectActivity.kt:168`, `HealthSync.kt:113-114`, `MainActivity.java:2404-2406` | The connection screen skips the "already running" check, the check itself isn't atomic, and import runs alongside sync. All rewrite the same JSON, so one can undo another | One sync queue and database transactions | Code |
| D3 | Medium | `HealthSync.kt:261`, `:291`, `Sessions.java:182` | Sync copies 30 days of sessions, reads for a while, then writes whole sessions back. A rename or edit made meanwhile is lost | Update only the changed fields | Code |
| D4 | Medium | `StepSyncJob.java:27`, `:33` | No retry or backoff, and a job stopped by Android isn't rescheduled before its next period | WorkManager with backoff | Code |
| D5 | Medium | `HealthSync.kt:295`, `:124` | Background access is recorded only by the steps sync. With Health Connect steps switched off, a new grant is never noticed | Ask Health Connect directly | Code |
| D6 | Medium | Phone | Android killed Kadamm for low memory at least 16 times on 19 December between 14:51 and 19:40, mostly while its foreground service ran (about 100 MB each) | Reduce memory, and make sync safe to interrupt | Phone |
| D7 | Medium | `HealthSync.kt`, `WatchHealth.kt` | No change tokens. Each sync re-reads up to 30 days, every minute while the main pages are open | Change tokens with a 30-day fallback | Code |
| D8 | Low | `HealthSync.kt:481`, `WatchHealth.kt:202` | Minutes are counted from midnight up to 1,440. On clock-change days, hours shift by one and the 25th hour is dropped | Use local time with the record's offset | Code |
| D9 | Low | `HealthSync.kt:141`, `DaySteps.java:74` | After travel, Health Connect days are regrouped in the new time zone, but phone and session days are not | Store the offset with each record | Code |

## 5. Checked and not a problem

- **Units** are converted correctly (metres, kilocalories, milliseconds).
- **Background sync runs on this phone.** The 15-minute job last succeeded at 11:42, and Kadamm is exempt from battery optimisation.
- **Health Connect limits** are not being reached: about 79,980 of the daily reads remained.
- **Sleep** already picks one source per night, preferring one with stages.
- **Sidebar rows** are already clickable across their full width (`MainActivity.java:243-249`).
- **Permission screens** set their colours from the theme (`HealthConnectActivity.kt:52-57`). The black screen was not reproduced in code, so a screenshot would help.
- **Launch freeze:** 11.4.0 changed this, and its changelog reports opening in under half a second. Not measured again here. Launch still draws the first page on the main thread.

## 6. Google Fit

- The code has no Google Fit API dependency or call.
- Google closed sign-ups on 1 May 2024 and supports the APIs only until the end of 2026, which is days away ([FAQ](https://developer.android.com/health-and-fitness/health-connect/migration/fit/faq), [migration guide](https://developer.android.com/health-and-fitness/health-connect/migration/fit)).
- **Recommendation:** don't build `GoogleFitSource`. If the Fit app is installed later, its records can arrive through Health Connect and be handled as a low-priority source.

## 7. Plan for Phase 2

Each step is its own commit, and the app builds after each one.

1. **Logging and a debug screen:** records, last sync and last error per source. This also fills the gaps in section 3.
2. **Room database** beside the sessions database: records, cursors, rollups and sync status. Existing JSON is copied in and kept, so nothing is wiped. Backup (`Snapshot.java`) is extended to match.
3. **Metric registry and adapters** for Health Connect and the phone sensor. Zepp, Vivo Health and Fit are told apart by package name, not by separate adapters.
4. **Incremental sync** with change tokens, and a full re-read when a token expires.
5. **Merge and rollups:** priority per time slot, with tests for overlaps, late data and clock changes.
6. **WorkManager and one `SyncManager`**, replacing the overlapping triggers.
7. **Compare old and new totals** on the phone before any screen switches over.
8. **Move screens and widgets** to the rollups (Phase 3).

Room and WorkManager are not in the project's offline build cache, so the first build needs one download.

## 8. Decisions needed

1. **Is this the phone the Amazfit is paired with?** If so, install Zepp and allow Health Connect sharing. Without it, the watch scenarios can only be tested with simulated data.
2. **Step rule.** `CLAUDE.md` says to take the most complete count. Your brief asks for priority per time slot. Recommended: priority per slot, using the next source only where the preferred one has no record. Past totals may change, so recorded goal results would need protecting.
3. **Google Fit adapter.** Recommended: skip it (section 6).
4. **Hilt and a full layer rewrite.** Recommended: use Room, WorkManager and Flow for sync, but skip Hilt and keep the Java screens. The bugs are in sync and merging, and rewriting a 4,516-line screen class adds risk without fixing them.
