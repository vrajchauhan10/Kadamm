# Changelog

## 13.4.0 (versionCode 93)
A new Profile, better-looking wraps, and a session card that stays.
- Recording: swiping away the live session card no longer hides it. It comes straight back while the walk or run is recording, so Pause and Finish are always there; once the session is finished it can be swiped away. (Only the quiet "checking for a walk" card still stays away when swiped, until it becomes a session.)
- Profile in the new glass design: your photo in a ring of your style's colours, name, email and backup capsule, with streak, badges and km explored; all-time steps, sessions, distance and moving time in one card; every page listed once in groups (Progress, Your data, Devices, App, About). Removed the duplicates: the second backup row, Activity calendar (the History tab) and Appearance (in Settings › Look and the menu).
- Wraps page in the new glass design: a larger card that moves with your finger, design chips, a light/dark switch, and your years and months as chips. Changing the design or period no longer reloads the page.
- Wraps as a story: "Play your month (or year) as a story" opens it full screen, one figure per card with progress bars at the top: the period's name letter by letter, your total counting up with tilted stickers, a dot for every day filling in, your best day as bars that grow, your streets drawing themselves, a race bib that flips in, and a summary. Tap the right side for the next card, the left for the one before, hold to pause; share any card as a picture. With reduced motion it simply fades.
- Two new wrap designs: Route (every GPS walk of the period drawn over each other, brighter where you walk most) and Bib (your total as a race number, with your name and a tear-off strip of figures).
- Wrap numbers: the longest streak shows its dates (e.g. "14 Oct – 24 Dec"), and today isn't counted as a missed day while it's still going (goal days read "91 of 92", not "91/93").
- Wrap cards: a new Headline design (your total in huge type, three tilted figures and a dot for every day, filled on goal); every design gets Kadamm's Outfit type, a fine print grain and faint map lines, in your style's colours; Receipt and Stats card now use your style instead of fixed grey and white; ups and downs use your style's good and warning colours.

## 13.3.1 (versionCode 92)
New things are marked, and every change is shown before you update. (13.3.0 was a test build only.)
- Home: today in the week row always shows the same steps as the ring (it could lag a step behind after a sync).
- The update offer shows every change in full, and scrolls when the list is long.
- Home shows the app version at the top, like every other page; touch it to check for updates.
- Your watch: Kadamm's own test copy is never taken for a watch app.
- New things are marked: a small dot in your style's colour shows the way to each change (the menu, the dock, Profile, the setting itself) and goes once you've opened it. Profile › What's new lists every change with the smaller ones under it, and "Show me" takes you there. A fresh install starts with no dots.

## 13.2.1 (versionCode 90)
Fixes, and the logo in your style.
- Kadamm no longer hits a problem when the phone turns, or changes its display or font size, while it's open (since 13.0 the side menu's resize assumed its old layout).
- Switches are clearly on or off in every style: when on, the whole switch fills with your style's colour.
- History's calendar: a streak of goal days is one even band, rounded at its first and last day, instead of half-shaded circles.
- Problem reports are also written to the phone's log, so they can be read when the phone is connected for testing.
- The Kadamm logo inside the app (header, menu, opening animation, shared pictures, reports and replay videos) takes your style's colours: teal or aqua in Abyss, coral in Tide, blue in Deep Ocean.

## 13.2.0 (versionCode 89)
New History page, and wraps in your style.
- History redesigned: the month's steps, goal days, daily average and distance; every day as a bar against your goal; a calendar where each day is a ring of its progress and goal days join into streaks; and the day you touch, with its sessions.
- Month and year wraps use the colours of the style you chose in Settings › Look, in dark and light.
- The goal confetti and the share screen use only the app's colours.

## 13.1.0 (versionCode 88)
Make Kadamm look the way you like, a fairer Recovery score, and a sleep goal you can actually reach.

**Choose your look** (Settings › Look)
- **Theme:** Light, Dark, or System to follow your phone.
- **Style:** pick the one you like. Your choice is kept, and you can change it any time.
  - **Deep Ocean:** the glass look from 13.0, with soft colour glows.
  - **Abyss:** calm, near-black navy with a bright aqua accent (in light: cool paper white with deep teal).
  - **Tide:** slate blue with a warm coral accent (in light: warm paper with burnt orange).
- **Reduce blur:** turns the frosted glass behind menus and pop-ups solid. Easier to read and lighter on the battery.
- **Map colours:** Auto, Light or Dark for your route maps.
- In Abyss and Tide the cards are clear glass, and colour is kept for your figures.
- The bottom bar is now clear glass, and the tab you're on is a glass lens, like on iPhone.
- Kadamm opens on plain black (dark) or white (light).

**Recovery you can understand**
- Uses everything your watch measures: HRV, resting heart rate and last night's Sleep score (not only hours) can raise or lower it; breathing rate, skin temperature and blood oxygen lower it when they're unusual for you.
- Each measure shows how many points it added (+) or took away (−), with what helped most and what held you back.
- "Now" lowers it more gently through an active day.

**A sleep goal you can reach**
- Tonight's need stays between 7 and 9 hours for adults: a hard day adds at most 30 minutes, a short week at most 30 more, paid back over a few nights.

**Settings in one place**
- New Settings page, in the menu and in Profile.
- Data sources: a card for each app with its status and a one-tap fix. Drag to choose which app counts first.
- Permissions shows what's missing first, now including Nearby devices.

**Fixes**
- A notification you swipe away stays away: the step-counting card until the next day (unless auto-tracking is on, which needs it), and the live session card until you pause or resume.
- The Theme chooser's arrow no longer sticks after a change.

## 13.0.0 (versionCode 87)
Glass redesign in Jetpack Compose.
- Design system: one palette file ("Deep Ocean", dark and light), the Outfit font and the shared glass components.
- A moving background behind every page, and a floating glass dock whose pill slides between Home, History and Profile. The pages themselves have the new colours, font and glass cards; their new layouts follow.
- Glass side menu with every row clickable, also the KADAMM heading.
- Confirmations, warnings, lists, date and time pickers and bottom sheets are glass over a blurred page. A button that deletes or discards is red.
- Syncing shows: a circle drops in from the top with a bounce, fills as you pull and spins until the sync has ended. Then it gets its tick and its line writes "Updated".
- New sign-in pages on the same background.
- New Home: steps in one big ring, the week as small rings, calories and distance, and today's goals, with your own sections below. The arrow after the week opens the new Week page, a chart with arrows to earlier weeks.
- New Sleep page (menu, Home's Sleep tile and Body): a score in a ring, arrows and a calendar for other nights, one tip you can vote on, the stages through the night (touch to read a moment), what made the score, seven nights, and tonight's need. The score uses only what was measured: without stages or enough nights, those parts are left out.
- Sleep times can be added for any night, not only the last one.
- Older phones: fixed crashes when recording on Android 8 to 11, at start-up tasks on Android 8, and when making a replay video on Android 8 and 9.

## 12.0.0 (versionCode 86)
New sync. Every reading is stored on the phone and every screen shows the same figures made from it.
- **Steps from several sources are put together by time:** each 15 minutes comes from one source, the highest in your order that has data then. Before, a day showed only the highest single total, so a morning on the watch and an evening on the phone lost one of them. Nothing is counted twice. Days from before this version keep their totals.
- **Data sources page** (menu): each app's status with a fix button, your own order of sources, guides for Zepp and Vivo Health, and the details of the last syncs.
- **Late data arrives on its day:** steps, sleep, heart rate and workouts a watch hands over within 30 days are picked up by themselves, as are corrections and deletions.
- **Pull down to sync** on Home, History, Health, Body and Data sources, and Home shows which source the last sync was from.
- A failed sync now says so, keeps what it had, and tries again by itself.
- Also reads blood glucose, body fat, height, water, food, resting energy, elevation, speed and power when an app shares them.
- With steps from other apps turned off, their distance and calories are left out too; a watch's are still used.
- A deleted imported workout no longer comes back.

## 11.4.0 (versionCode 85)
Built for years of history. Tried with 20,000 made-up sessions (57 MB, 3,078 days): 11.3.1 ran out of memory and couldn't open; 11.4.0 opens in about 0.55 s.
- **Sessions live in a database**, one row each, instead of one long text that was read and rewritten whole every time. Saving or changing a session writes only that one. Routes, heart rate and timelines are stored compressed and read when a session is opened.
- **Your sessions move over by themselves** the first time 11.4.0 opens, in one step that either completes or leaves everything as it was. A copy of the old file stays in the app.
- **Backups of any length:** saving and restoring (Google and file) go through sessions one at a time. The backup file is the same as before, so older backups restore and older versions can read new ones. Saving a backup file no longer holds up the screen.
- **Home uses far less graphics memory:** the moving goal capsule filled up to 600 MB while Home opened; now 13 MB.
- Figures across the whole history are worked out once per change and reused; "Places you walk" updates in the background.

## 11.3.1 (versionCode 84)
Kadamm no longer freezes with a long history. Measured on a phone with 2,022 sessions:
- **Opening takes under half a second** instead of 1.3 s, and the 4–5 second freezes that followed (twice on every opening, and again when changing tabs) are gone. Figures that look across all sessions (fitness, coach, trainer, badges) kept re-reading every session from storage, on the screen's own thread; they are now kept in memory in a compact form.
- **Opening uses about 15 times less processor work**, and an idle Home screen no longer redraws every second.
- **Android can now compile the app.** Earlier versions were packaged in a way that kept Android running them in its slow mode.
- Maps read a route once instead of on every drawn frame, and keep a limited number of map pictures in memory.
- The 15-minute background check no longer risks Android stopping Kadamm for not answering.

## 11.3.0 (versionCode 83)

- New share screen for a session or a whole day, with three kinds of picture: the map card; your own photo (taken now or from the gallery) with your numbers, route and a day ticket on it, each of which you can drag, pinch and switch on or off; and a see-through sticker to put on any story.
- Share straight to WhatsApp, Instagram (story, or its post and message screen), Snapchat and Facebook where installed, save to the gallery, copy the sticker, or use any other app. The report, replay video and other share sheets offer the same apps.
- Sharing a whole day now makes its own picture with every route on one map and the day's totals. It used to be a screen capture that could cut the page off or fail.
- No more "steps · it becomes a session at 100" notification popping up and counting every time you walk a little. The check is silent and unchanging, and the session card appears only once it is a session.
- The steps card shows only while the phone is locked. Swipe it, or a session's card, away and it stays away (until tomorrow, or until you pause or resume).
- The "You stopped walking" countdown appears only in the last 2 minutes before a session finishes by itself.

## 11.2.0 (versionCode 82)

- Today's steps on the lock screen: a silent card with your count, goal and a progress bar, updated as you walk. Switch it on in Auto-tracking settings. It steps aside while a session's own card is showing.
- Lock-screen widgets (a small ring, and a wide one with the goal) for phones that let any app add them. vivo doesn't: its row under the clock only accepts vivo's own apps.
- A walk no longer starts out as "Run". Phones hand over the first steps of a walk in a late bundle, which looked like running. Sessions now begin as a walk and become a run, back to the start, after 20 seconds of real running cadence.
- A run chosen once (a run plan, the Cooper test, or on the watch) no longer makes later sessions start as a run.
- GPS drift with the phone lying still no longer adds distance to a session without steps.
- Walking and running are told apart from steadier readings: cadence over 20 seconds between step reports, checked against GPS speed.
- No more "You're moving" / "You're not moving" switching back and forth. Some phones report steps only every 10-15 seconds; "stopped" now needs 25 seconds without a step. The pop-ups are gone; the live card shows it.
- Moving time includes the walking between those late reports.
- "GPS signal weak" appears only after 20 seconds without a good fix.

## 11.1.0 (versionCode 81)

- New welcome page: Continue with Google first, then email or guest. Accounts already on the phone are one tap away, and email log-in has its own page with labelled fields.
- Your profile picture shows whether your data is safe: a green ring and tick when everything is in Google, red with "!" when it isn't. The same status is on Profile and in Storage & backup.
- Backing up and restoring now end with a clear result: what was saved or brought back, how much, and in which account. If it fails, it says why and offers to try again.
- Nothing is uploaded twice: backing up again without changes says "Already backed up". Leaving the app soon after a backup no longer skips the next one; it runs 10 minutes after the last.
- Switch account and Log out are the same size.
- Privacy policy, in the app (welcome page and Profile) and as PRIVACY.md.
- Sessions rebuilt from an old record say so, and that they have no map.

## 11.0.1 (versionCode 80)

- Google sign-in works: Kadamm is registered with Google. Checked on a phone by logging out, emptying it and signing in again.
- Kadamm now really backs up by itself (Android refused the background job because a permission was missing).
- Today's challenges come back from the backup too, instead of a newly picked set.

## 11.0.0 (versionCode 79)

- Google backup: connect a Google account (welcome page, or Profile > Google backup) and everything Kadamm knows is kept in a private folder in your own Google Drive: sessions with maps, daily steps, badges, streaks, challenges, sleep, watch measurements, lab results, routes, goals and settings.
- Connecting the same account on a new phone brings it all back. Kadamm backs up after each session, when you leave the app and through the day.
- Backups are joined, never replaced: nothing is lost when both phones have data, things you deleted stay deleted, and an emptied phone can't overwrite a full backup. A copy of the last 7 changed days is kept too.
- The backup file in Storage now holds everything (it used to miss badges, challenges, sleep, lab results, blood pressure and watch history), and restoring adds to what's on the phone.
- Daily totals and watch measurements brought from another phone stay, even when Health Connect on this phone doesn't have those days.
- A Health Connect read that finishes after a session was saved no longer writes the older list over it.

## 10.7.0 (versionCode 78)

- Today's count no longer stands still while Kadamm is closed. Some phones' step counters (vivo's, for one) only report when a step is taken, so the reading every 15 minutes often got nothing. Kadamm now keeps listening, with a small silent notification. It can be switched off under Auto-tracking when auto-recording is off.
- Auto-tracking:
  - Opening Kadamm no longer starts a session while you sit still. Android re-sends its last "walking" event when the app opens, and Kadamm took it for a new walk.
  - A session starts after about 30 steps in a row, with Kadamm open or closed, and includes those first steps and their time.
- More accurate sessions:
  - The wait before an automatic finish is no longer part of the session's time.
  - "Mixed" needs at least a minute of both walking and running. Short misread stretches count as the main kind, and running is only detected after 10 seconds.
  - Steps before the first GPS fix now have a distance, from your stride length, noted on the session.
  - Live indoor distance uses your stride length setting (it always used 72 cm).
  - Walking calories rise smoothly with pace instead of jumping at set speeds.
- Goals shows the same distance as Home.

## 10.6.3 (versionCode 77)

- Steps the phone had already counted since it started today are now included on the first reading after install.
- Vivo Health is named in step sources.
- A measured distance that covers only a small part of the day's steps is no longer shown as the day's distance; the marked estimate is used instead.

## 10.6.2 (versionCode 76)

- The same safety net on every phone, whatever its maker (Samsung, OPPO/ColorOS, Xiaomi, vivo and others) or Android version:
  - An error while tapping or drawing a screen no longer closes Kadamm. It goes back to Home and says so.
  - A page that can't be drawn shows "This page couldn't load", with Go to Home, instead of closing the app.
  - Every problem is saved as a report with the phone's make, model and Android version (nothing personal). Home offers it once to share, so a problem on one maker's phones can be found and fixed.
- Tested on an OPPO phone (ColorOS 16, Android 16): fresh install, sign-up, Home, History, Profile, Body, Wraps and Achievements in light and dark, with 12,000 random taps and swipes and no crash.

## 10.6.1 (versionCode 75)

- Walks without your phone:
  - When you leave the phone behind and your watch records a walk on its own (Galaxy Watch, Fitbit, Garmin and others detect walks), the walk becomes a Kadamm session when it reaches Health Connect, with its map when the watch recorded GPS. It's labelled "Walk without the phone".
  - It counts as "without the phone" when this phone's step counter took under a quarter of the walk's steps during it. Walks detected while the phone was with you (Google Fit does this all day) still need Import history, so nothing is counted twice.
  - Workouts you start on the watch come in as before.
  - Each one sends a notification with its steps, distance, time and whether it has a map, with View and Share.
- Weather on every session: the temperature, feels-like, sky, humidity and wind at the session's time and place, from Open-Meteo (free, no account). It is asked with the location rounded to about 1 km and the date, nothing else. It shows on the session page, with a note when heat, cold, wind or rain likely made the session harder. It's filled in the background after each session, and for sessions from the last year, a few at a time. Sessions with no location (indoor, no GPS) use the phone's last known one.
- Health alerts:
  - New: temperature (37.8 °C or more, a fever from 38.5 °C), skin temperature 1 °C or more above your normal, daytime blood oxygen below 92 %, and low blood pressure (below 90/60), alongside high blood pressure, overnight blood oxygen, recovery, resting heart rate, HRV, breathing rate, short sleep, sleep consistency, stress, load and the wind-down reminder.
  - Each check runs on its own, so a problem reading one measure no longer stops every alert.

## 10.6.0 (versionCode 74)

- Session notification:
  - Finish works and the session doesn't come straight back. After you finish (from the notification or the app), auto-tracking waits 20 minutes, or until you've walked 500 more steps, before starting another session. After a session finishes by itself, it waits 10 minutes or 300 steps. Before, a single "walking" signal from Android restarted it at once, so the notification kept coming back.
  - It no longer freezes with the screen off. With the screen off, Android held step-counter readings back for minutes, so the session looked still: the notification stopped moving and the walk was auto-finished, then the next walk began again at 1 step. While recording, Kadamm now keeps the processor awake (a partial wake lock, released when the session ends or pauses) and asks the sensor for held-back steps every 10 seconds. Before auto-finishing it asks once more and waits 3 seconds.
  - Steps taken while Android had stopped the recording still count when it resumes: the session remembers the step counter's value at its start.
- Your watch first:
  - Kadamm's watch app now also sends the watch's own step count, every 15 minutes, along with heart rate. While the watch reports, it is Today's source ("YOUR WATCH"), even when the phone stays behind.
  - The phone is used when the watch hasn't reported for 3 hours, or when the phone counted over 1.5x more (the watch was put on late).
  - Past days the watch counted follow the same rule.
  - Step sources lists "Your watch" with when it last reported, and marks which source is shown.
- Workouts recorded on a watch come in by themselves. Every 3 hours, the last 3 days of walks and runs in Health Connect are imported with their GPS route, steps, distance and heart rate, never while you're recording. Only workouts someone started (on a watch or in an app) or that carry a route are taken automatically. Walks an app detects by itself (Google Fit does this all day) still need Import history. Workouts already imported, or overlapping a Kadamm session, are skipped.
- Distance and calories from your watch: Health Connect's measured distance and active calories for today are used whether or not "Use Health Connect steps" is on. They're also read when steps are off, which they weren't before, so distance didn't update.
- Floors from the watch's barometer: Kadamm's watch app compares air pressure between its 15-minute readings. A rise counts as floors only when it's at least 3 m, you walked at least 16 steps per 3 m, and it's no more than 15 m (a bigger jump in 15 minutes is most likely a lift). Floors shows the highest of Health Connect, sessions and the watch, never their sum, and says "Your watch's barometer" when it's the source.
- Sleep: one night, one source, the same way every time. A night with real stages (deep, light, REM) beats one without, a watch's own app beats Google Fit's copy, then the longer night wins.
- Body: tapping a tile on the Body page goes to "What Kadamm captures", which says where each measure comes from, instead of reopening the page you're on. That reopen rebuilt the page mid-tap and crashed on some phones (ColorOS).
  - Opening any page now always waits for the next frame.
  - Page fades animate only the visible screen, never a whole page many screens tall (a graphics layer that size could fail on some phones).

## 10.5.8 (versionCode 73)

- Faster everywhere, measured on a 120-session history:
  - Session analysis, places explored and personal records are saved to the app's cache, so they aren't worked out again on every start. On a cold start: records 3.1 s → 13 ms, places explored 4.7 s → 73 ms, badges 1.9 s → 0.22 s (badges keep their two figures per session in one small file).
  - Analysis starts right after the first screen (not 1.5 s later), and Home draws the trainer card once it's ready.
  - Dates are turned into day keys and back without building a date formatter each time: the "by bedtime" forecast went from 463 ms to 61 ms, and every screen that walks your days gains from it.
  - The Kadamm insight card no longer re-reads the whole session history on every Home build (289 ms → 8 ms); the weekly report job doesn't either.
  - Saved step totals, hours and Health Connect minute data are parsed once and reused until they change.
- No white screen and no wait when switching apps:
  - The opening animation (logo and growing circle on a light background) plays only on a fresh start, at most every 6 hours, and never when Android brings Kadamm back after closing it in the background.
  - Coming back from another app rebuilds the page only when a permission, battery setting or Health Connect access actually changed there. Before, Home was rebuilt on every return while "Set up access" showed.
  - Switching tabs reuses Home as it was even after you've taken more steps. The step count and ring already update every second, and Home was being rebuilt for each new step.
- Floors: when no app shares floors with Health Connect (Samsung Health and Google Fit don't), the Floors tile says so, and that Kadamm sessions count floors with the phone's barometer, instead of "none counted yet".

## 10.5.7 (versionCode 72)

- Wraps: a seventh design, Stats card.
  - It shows your top activity (walking or running), your profile photo (or initials) on a badge, and four figures: steps, distance, goal days and time moving, each with its change against the period before.
  - It also shows chips for your streak, active days and climbing, a thought, and a ribbon in Kadamm's colours.
- Every design now compares with the period before:
  - Night line, Editorial and Capsule: a strip with steps, distance, goal days and sessions, each with its change.
  - Bento: the change on the steps, goal days and distance tiles.
  - Receipt: a "vs" block for steps, distance and goal days.
  - Poster: the change on its tiles, and a line for steps and goal days.
  - Stats card: next to each figure.
- A month or year still in progress is compared with the same days of the one before ("vs 1–15 Nov", or "vs 1 Nov" on the first day), not with the whole of it, so 1 December no longer shows −99%. Thoughts say "the same days of November" too.
- Night line on a month's first day says the line starts tomorrow instead of leaving an empty space.

## 10.5.6 (versionCode 71)

- Steps the phone counts from road vibration in a car, bus, train or on a bike are left out of your day. Counting is otherwise unchanged from 10.5.0.
  - Trips come from Android's activity recognition (getting into and out of a vehicle or onto a bike), whether or not auto-tracking is on. Each trip starts 2 minutes before Android noticed it, because it notices late.
  - Only steps inside a trip, and slower than walking pace (60 a minute), are left out. Walking at 60+ steps a minute counts even during a trip and ends the trip there, so a trip Android never closes can't swallow a walk. A trip with no end closes by itself after 3 hours.
  - Step sources lists today's trips with the steps left out, and "I was walking" counts a trip's steps again. "Leave out steps in vehicles" can be turned off on the Step sources page.
  - Trips and minute steps saved by the unreleased 10.5.1–10.5.4 builds are used once: on 30 November, 693 steps from two evening car trips are left out, and on 1 December 781 from the morning ride. The 9:26 am walk counts in full.
  - Health Connect step totals (when you use them) come from other apps and can still include vehicle steps.

## 10.5.5 (versionCode 70)

- Step counting is back to the 10.5.0 rule: the phone's step counter counts every step it records, and the day shows the most complete source, never a sum.
- The step checker added in the unreleased 10.5.1–10.5.4 builds is removed. It marked whole mornings of walking as a vehicle trip and dropped them (on 1 December it kept 215 of 3,524 steps). The phone's own count was never deleted, so those days show their real totals again.
- Unreleased 10.5.1–10.5.4 changes (live session "checked steps", the "This wasn't walking" list, performance tweaks) are set aside with it.

## 10.5.0 (versionCode 65)

- Faster:
  - Home is built once when the app opens, not three times.
  - Home is no longer rebuilt every minute while you're on it. A Health Connect sync now redraws only when something it brought in has changed. Its "synced at" time alone used to trigger a full rebuild, which made scrolling stutter for people with a lot of history.
- Wraps: any month or year as a story-sized picture (1080 × 1920) to share or save, from Profile › Progress, the menu or Reports.
  - Six designs, each in Light and Dark on a soft multi-colour wash (Kadamm's blue with purple, teal, orange, green and pink):
    - Night line: your days as one line in a colour sweep, the goal dotted across, the best day marked.
    - Editorial: one headline fact on a soft colour panel.
    - Capsule: each week (or month) as a capsule like the logo's.
    - Bento: pastel tiles of different sizes, the step count leading.
    - Receipt: the period itemised like a till receipt, with a barcode drawn from your own days.
    - Poster: the month or year in big colour type, a bar for each day or month, and its records.
  - Every month, and every year, opens with a different design, so each wrap looks new. You can swipe the card sideways or pick another design, and your choice for that period is kept. Scrolling up and down over the card scrolls the page.
  - Each design has its own thought written from your numbers, so the cards don't repeat one line. A year has its own lines ("You turned 0 into 442,249 steps. Next year, start from here.").
  - "What went well" and the figures are real: steps, goal days (counted from your first day with steps, so a year started in October isn't measured from January), streak, distance, sessions, best day or month, when you walk, climbing and time moving.
  - The page lists your wraps by year: each year's wrap, then its months.
  - Cards arrive with a little motion, sliding in from the side you swiped.
  - "crafted by V" on every card.
- Wrap notifications: on the 1st (from 9 am, until the 3rd), last month's wrap arrives as a notification with its picture (in that month's design) and a Share button. On 1 January, last year's wrap arrives too. Each is sent once.
- Notifications open where they belong. With Kadamm already running, Android used to bring it forward and drop the page, so every notification landed on Home. Now every notification, update offer, live session card and widget opens its own page. The sitting reminder scrolls Home to Sitting breaks.
- Switching tabs is instant. Home, History and Profile stay built: tapping or swiping to one you've already opened shows it as it was, and it's only rebuilt when its data has changed. Swiping moves the screen-sized view as one layer instead of redrawing the whole page every frame (90 % of frames now take 7 ms, down from 18 ms).
- "Set up access" no longer stays on Home once everything is allowed. A watch app that's allowed but hasn't sent data yet is waiting, not missing access; the watch card and Connect your watch show that. The card also has "Hide" (for a week).
- Achievements:
  - Earned now: badges you've just earned are at the top. Tapping the badge banner on Home goes there.
  - Your badges: a compact grid of 8 with "Show all".
  - Still to earn: back in tiers (Easy, Medium, Hard, Extreme), each showing how many you've earned, closest first.
  - The banner names the new badges.
- 30 new badges (75 in all):
  - Goal getter, 3 km session, 25K week, Hill starter.
  - 15K day, Two-week streak, Goal regular, 200K month, 7 km session, Climber, Fifty sessions, 75K week, Goal habit, 90 minutes.
  - 25K day, 60-day streak, Goal machine, 300K month, 250 km club, Hill day, 15 km session, 400K month, 45-day streak, 125K week.
  - Year-long streak, 1,000 km club, Ten million, 30 km session, 150K week, High altitude.

## 10.4.0 (versionCode 64)

- Organised by what you're doing. The menu is now Track (Today, History, Routes, Places), Health (Body, Lab results, Kadamm Trainer), Progress (Reports, Achievements, Goals), Data & devices (Step sources, Connect your watch, Import history, Storage & backup) and App settings (Permissions, Notifications, Auto-tracking, Share). Profile uses the same groups, so every setting has one place.
- Achievements: "Your badges" lists the badges you've earned, highest tier first. It shows 6 with "Show all". Tapping "★ N badges" on Profile goes there. The four tier rows and In progress are now one "Still to earn" row, closest first, so the page is much shorter.
- Fewer descriptions: filler subtitles are gone. On Permissions, an allowed item says what it's doing now (for example "Counting: 9,168 steps on this phone today") instead of why it's needed.
- Sitting breaks:
  - Fixed walks shown as sitting. After a gap with no step reading (phone asleep), Kadamm assumed the steps came at the end of the gap and called the rest a sit. A sit now ends at the last reading that showed you still.
  - Sits saved by the old rule aren't used any more. On the day you update, the card says from what time sits are measured with the corrected rule.
  - No sit can overlap a Kadamm session.
  - "Sitting now" counts only time a reading confirms.
- Fixed "2 new badges" on every open. When Home opened before session analysis was ready, badges that need it (WHO week, Double dose) looked unearned. They were then forgotten as seen and announced again. They're now only forgotten when checked with full data. The banner names the new badges, and Achievements marks them NEW, listed first.
- Step sources: "How today's total is worked out" lists the phone sensor, Health Connect (with each app's count) and Kadamm sessions. It marks the one shown: the highest single count, never a sum. Sessions are explained as already inside the bigger count.
- Sync now:
  - Reads the phone sensor and then Health Connect, and says what Today shows and where it came from.
  - With no step source allowed, it says so and offers to allow one.
  - With Health Connect steps turned off, it no longer says "not connected" or "no steps shared".

## 10.3.3 (versionCode 63)

- Reports: the pace curve is gone. New for each week, month or custom range, against the period before:
  - Consistency: active days (5,000+ steps), goal days, the longest goal streak in the period, how much your days vary, and weekday against weekend averages.
  - Your body: average sleep, resting heart rate, HRV, stress and floors, and your weight with its change over the period (only what has data).
  - Sessions: how many, the longest, the mix of session types, and aerobic efficiency against the period before.
- Every card on Reports has a share button (steps, intensity minutes, fitness and form, training load, peak-30 cadence, when you move, walking quality and the new ones): the card goes out as a picture, as it looks.
- Shared cards no longer include the ⓘ info button.

## 10.3.2 (versionCode 62)

- Steps are no longer doubled once Google Fit syncs with Health Connect. Google Fit writes its own merged total (the phone's steps plus other apps' again), which reached 1.6–1.9× the real count on past days, and Kadamm took it as the most complete source. Google Fit now counts only when no other source has the day, or when it's within 40 % of the best other source (a watch can rightly count more than a phone left on a desk). The same rule applies to today, past days, each session's steps, distance and calories. Once, after updating, the last year is read again (where Health Connect allows), so days doubled long ago are corrected too, and sessions synced since are read again. Achievements follow the corrected totals: a badge earned only from doubled days (30K day, 20K day, Half a million) is no longer shown as earned, and is celebrated properly when you really reach it.

## 10.3.1 (versionCode 61)

- Watches that sync through their own app (NoiseFit, realme Link, Fire-Boltt, boAt, Da Fit, Mi Fitness, Zepp and any other app that works with Health Connect): when that app isn't allowed to write into Health Connect, so the watch's data stays inside it, the watch card now says so, lists what it would bring (heart rate, sleep, blood oxygen, HRV and so on) and has "Allow <app>", which opens Health Connect (only Health Connect's own screen, never another app that answers the same request) with the steps to allow it, and "Open <app>" to sync the watch. Only apps that write sleep (watch and band apps) are listed, by their real names. When a watch is paired but no app on the phone can share its data, the card says so. The list refreshes whenever Kadamm reopens. Measures that app could share are no longer hidden as unsupported; they say "Allow <app> in Health Connect".
- "Set up access" at the top of Home and Body: only what's still missing, numbered, each with one button: Kadamm reading Health Connect, your watch app sharing (or syncing once it's allowed), physical activity, nearby devices, notifications, location and running in the background. When a watch is paired, only its own app is mentioned (Twist 2 → NoiseFit, Amazfit → Zepp, Galaxy Watch → Samsung Health and so on). It disappears once everything is allowed and replaces the separate background-sync card.
- Connect your watch: a guided screen (from "Set up access", or "Connect your watch, step by step" on the watch card) that checks each link from wrist to Kadamm and shows the one thing to do next: the watch and its app, Kadamm reading Health Connect, the watch app allowed to share, and its data actually arriving. While it waits for data it checks Health Connect every 15 seconds, with "Open <app>", "Check again" and "Update <app>" buttons and what else can stop an app from sharing. When everything works it lists the measures now arriving.
- Google Fit as a bridge: watch apps that send their data to Google Fit but not to Health Connect (NoiseFit and others) can now reach Kadamm through the Google Fit app's "Sync Fit with Health Connect". The Connect your watch guide offers it with Open Google Fit and Allow buttons, counts data relayed by Google Fit as your watch's, and says "connected, waiting for your watch's readings" until heart rate, sleep or blood oxygen actually arrive, instead of "All set".
- Readings dated in the future are ignored (a night "ending" later today, heart rate or other readings ahead of the clock), so shifted times from an app relaying through Google Fit never show as real.
- Calling watches that pair as a Bluetooth headset (Noise, boAt, Fire-Boltt and others) are recognised as watches; earbuds and car kits are not. A watch connected over Bluetooth that isn't sharing any data says so ("no data shared yet") instead of looking fine.
- Floors from Kadamm's barometer sessions count only climbs on foot: rises of 1 m or more at a walking or stair rate (0.02–0.5 m/s over the middle of the rise) while taking steps, 3 m a floor. Slow pressure changes from the weather and lifts no longer add floors. Floors from Health Connect (phone or watch) are unchanged and the higher count is still used, never the sum.
- Updates install the newest version directly: Update asks GitHub again just before downloading, so a version published since the last check is installed instead of the one in between. Checks are fresh for an hour.

## 10.3.0 (versionCode 60)

- Lab results (in the menu and on the Body page): add your blood test (or any lab) results by hand, by date. Pick tests from a full list (blood sugar, lipids, blood count, liver, kidney, thyroid, vitamins, iron, electrolytes, inflammation, hormones and more) or type any other test, then its value, unit and, if you like, the range printed on your report. Reports can be edited or deleted. The Health reports page shows the latest report (in range, outside range, no range), every test with its change since the last report and a chart over time, a table of what Kadamm measured in the 30 days up to each test (steps, session time, floors, sleep, resting heart rate, HRV, breathing, blood oxygen, stress, strain, movement load, weight, blood pressure, VO₂max, fitness, aerobic efficiency), and which of those moved with each test: Pearson's correlation with 3+ reports, the change side by side with 2. Home shows the latest report in one card (hide it in Edit Home). Nothing is diagnosed or suggested; everything stays on the phone.
- Health reports show each test against your report's own range and the typical adult range (American Diabetes Association for blood sugar, NCEP ATP III for lipids, Endocrine Society for vitamin D, common lab references for the rest; women's values when Profile says female). The typical range is used only when you didn't enter your report's range, and is marked "typical".
- "Since your last report": from a week after your latest report, how your measures have changed since (steps, session time, floors, sleep, resting heart rate, HRV, stress, blood pressure, weight, fitness and more), in green when the change is the healthier direction. It keeps updating as new data arrives, on the Health reports page and on Home's report card.
- Health report notifications (Notifications › Health report updates, on by default): after saving a report, how its tests compare with the last one; and at most once a week, the clear changes since your latest report, good and worth watching.
- Share a health report as a PDF: A4 pages with the Kadamm logo, the latest report test by test (result, range, status, previous result and change), each test over time, Kadamm's measures around each test and what moved with the results, signed "crafted by V". Save it to Download/Kadamm or send it.
- Health reports can be deleted straight from the list, with a confirmation. The PDF starts with all your measures today and lists every measure around each test, with the reason when one has no data; daily measures now need 3 days of data in the 30, not 7.
- Clearer names: "Health data" is now "Body" (what your watch and phone measure every day) and blood tests live in "Lab results", with their own test-tube icon.
- Sessions: "Show 7 more days" resets to the last 7 days when you leave the Sessions page.
- Session report: every session of 5+ minutes gets a report: its type (easy, recovery, brisk or tempo, intervals, long, run-walk), what went well, what held you back, a comparison with your similar sessions, its load, heart-rate recovery and what to do next. The coach mentions your latest session's report on Home.
- Heart and pace, per session (heart rate from a watch): aerobic efficiency (metres per heartbeat), cardiac drift (Friel's aerobic decoupling, on steady sessions of 20+ minutes) and heart-rate recovery (beats dropped 1 and 2 minutes after you stop, read from Health Connect for the 5 minutes after each session).
- Your body has a Training section: aerobic efficiency over 90 days with the 14-day change, drift and recovery, session types over 28 days, and training monotony (Foster) over the last 7 days. The coach warns when every day carries the same load, and its 4-week report includes efficiency and monotony.
- Floors: from Health Connect (phone or watch) or Kadamm's barometer sessions (3 m a floor), whichever is higher, never added. On Home (today and the 7-day average) and as a measure in Your body. Kadamm now asks Health Connect for floors climbed.

## 10.2.1 (versionCode 59)

- Sharing sends pictures, not text: Daily goals, Your body today, This week, the goal streak, the History calendar, personal records, the coach's weekly review, challenge results and the day summary each go out as a picture of the card exactly as it looks in the app (light or dark), with the Kadamm logo and "crafted by V" below. Buttons and links are left out of the picture. The share sheet previews the picture before you send it.
- Your body today and the History calendar have a share button; This week does too.
- The share sheet shows WhatsApp's own icon.
- Tapping the goal streak opens the calendar in History. The streak chain shows the date under each day.
- Session map: the replay strip ("Walking · 0.04 km · 0:42") sits at the top right, clear of the Route / Pace / Grade switch. After a replay, or when you pause one, Route, Pace and Grade work again and the full coloured route comes back; pausing keeps the replay where it stopped.
- Replay video: short walks are no longer blown up. The map zooms to street level at most, so the route and the streets around it are both in view.

## 10.2.0 (versionCode 58)

- Edit Home: a link at the bottom of Home lets you choose which sections show there (Your body today, Coach, Trainer, plan, steps by hour, step spread, movement quality, sitting breaks, today at a glance, live route map, this week, reports, new badges). Steps and starting an activity always show; "Show all" brings everything back.
- Your body today: the 3 big circles at the top (Recovery, Strain and Sleep by default) can be any 3 measures you pick, from "Choose what shows here › The 3 big circles at the top"; "Default" restores them. The measures below can show as circles or tiles: one tap on "Tiles · Circles" switches. Each circle fills against its own scale (Stress and Sleep consistency out of 100, heart rate against your max heart rate, blood oxygen 80–100 %, VO₂max out of 60, and so on); a measure with no data shows an empty circle.
- The camera pulse check is removed: heart rate, resting heart rate and HRV now come only from your watch (through Health Connect or Kadamm on Wear OS). Kadamm no longer asks for the camera.
- The "crafted by V" mark is no longer plain text in the code, and the app checks that it's the official build signed with the maker's key: a copy rebuilt from the source says "Unofficial build" in the menu and can't install over the official app.

## 10.1.1 (versionCode 57)

- Recovery updates through the day: "Recovery now" starts from this morning's Recovery and goes down as today's Strain (or Movement load) and Stress add up, recalculated with every sync. Home's ring shows it ("65 % · 68 % this morning"), the Recovery card shows what's been spent, and the coach's line shows both. Morning Recovery still comes from last night and sets the coach's targets.
- After a sync, the Trainer page redraws too, so every screen that shows a linked measure (Recovery, Strain, Stress, sleep, coach) updates together.
- No more grey square when moving between pages: buttons no longer cast Android's default shadow, which stayed visible while the page faded.

## 10.1.0 (versionCode 56)

- Health data is tidier: the watch card shows the watch, how it's connected, when it last synced, and one line ("13 of 14 measures available") that opens the full list. "What Kadamm captures" is collapsed until you tap it.
- The Health Connect screen is written for every brand, not only Samsung Health: it explains Health Connect in one line, offers an "Open" button for each health app actually on your phone (Zepp, Samsung Health, Fitbit, Garmin, Google Fit and others), and opens Health Connect's own settings. Samsung-only wording elsewhere is now general, and long descriptions are shorter.
- Sitting breaks: "sitting now" and the sitting reminder also use Health Connect's latest minute steps (from your watch, when it shares them), not only this phone's sensor, so walking with the phone on a desk no longer counts as sitting. The card says where its data comes from.
- Checked: the coach's Recovery line uses the same synced Recovery and Strain as the Health data page.

## 10.0.4 (versionCode 55)

- Stress is calibrated for real days: a minute counts as still only under 30 % of your heart-rate reserve and in an hour with under 250 steps, and calm sitting (up to 8 % of reserve above resting) scores 0. It works with watches that read heart rate every few minutes (12 readings over 2+ hours are enough).
- Google Fit no longer counts as a watch app when deciding what your watch can share: it only relays other apps' data. Body temperature is now hidden for watches whose app doesn't share it.
- Health alerts: a notification when a measure moves well outside your own normal, with what to do: red Recovery, resting heart rate up 7+ bpm, low HRV, blood oxygen under 90 % overnight, breathing rate up, a short night, sleep times that vary a lot (weekly), high Stress, today's load reached, high blood pressure, and a wind-down reminder 45 minutes before your bedtime. At most 3 a day, never at night except the wind-down reminder, each kind as its own notification. The Health data page lists today's alerts under "Needs attention". Switch them off in Notifications › Health alerts.
- Personal sleep need instead of a fixed 8 hours: 8 h for adults (9 h under 18, 7 h 30 m from 65), plus up to 45 minutes after a hard day and up to an hour to repay a short week. Sleep shows "met your need" or how far short, Recovery scores sleep against it, and the Sleep card says tonight's need and when to be in bed for it.
- Sleep consistency fixed: a night that a watch app saved in two parts (one ending before midnight) was read as a night ending in the evening, which made the score 0 %. Nights now belong to the morning they end on, and naps under 3 hours don't count.
- The coach says when sleep is the thing to work on: a short night against your need, or bedtimes that vary a lot, with tonight's bedtime.
- Recovery marks HRV and resting heart rate "(yesterday)" when last night's haven't synced yet.
- The Health data page asks to let Kadamm run in the background when Android is pausing it (with phone-specific advice for OPPO, OnePlus, Xiaomi, Samsung and others), so watch data keeps syncing while Kadamm is closed.
- Stress levels show as shares of still time, and data you added yourself is labelled "You (Kadamm)".
- "Choose what shows here" no longer offers the measures already shown as rings, and says when more than 6 are picked.

## 10.0.3 (versionCode 54)

- Strain and Stress no longer wait for your age: without one, the maximum heart rate is the highest your watch recorded in the last 30 days (when it reached 150+). Your age, or a maximum you set, still takes priority.
- Measures your watch can't provide are hidden: Kadamm checks which measures the watch's app (Zepp, Samsung Health, Fitbit, Garmin and others) is allowed to share into Health Connect, and leaves out the rest on Home, in "Choose what shows here" and on Health data, with one line saying what isn't shared.
- ECG is removed: Health Connect has no ECG data type, so no watch can share it with Kadamm.

## 10.0.2 (versionCode 53)

- Widgets fit any size: every line in the Steps, Daily goals and Week widgets shrinks to fit the widget's width and height instead of running off it, the lines share the widget's height, and the Week widget's chart and ring scale to the space left.
- Session list rows (day title, session count, km · time · steps) shrink to fit narrow screens instead of ending in "…", and so does every stat grid in the app.
- Calendar day numbers scale to the cell width.
- On screens under 400 dp, the back button is a round "‹" instead of a cut-off label.

## 10.0.1 (versionCode 52)

- Fixes a crash on Home on mornings when Recovery is green (the coach's message had a broken percent sign).
- HRV and breathing rate now use readings taken while asleep (inside that night's sleep) when the watch records them all day, so Recovery compares night with night. HRV says "while asleep" when it does.
- Lowest blood oxygen is the 5th percentile of the night's readings (10+ needed), so one movement artefact doesn't show as a low.
- When the same night arrives from the watch's app and from Google Fit, the watch app's night is kept and named as the source.
- Long values (like "8h 34m") shrink to fit inside the rings.

## 10.0 (versionCode 51)

- Your watch, any brand: Profile and Home show which watch is connected (Wear OS, Bluetooth or through Health Connect), when its data last arrived, and which measures it shares. The new Health data page lists every measure with where it came from, how many readings arrived in the last 30 days, and how to turn on what's missing.
- Near-real-time sync: while Home, Profile or Health data is open, Kadamm re-reads Health Connect every minute and shows live heart rate from Kadamm on the watch every 2 seconds. Kadamm on a Wear OS watch streams heart rate while it's open and, with all-day heart rate switched on, takes a reading every 15 minutes in the background.
- Read from Health Connect: sleep with light, deep and REM stages, all-day heart rate, resting heart rate, HRV, breathing rate, blood oxygen (average and lowest), skin and body temperature, blood pressure, VO₂max and weight. These are read whatever the step source.
- New watch measures: Recovery (0–100 % from HRV, resting heart rate, sleep and breathing against your own 30-day normal), Strain (0–21 from heart rate, Banister TRIMP), Stress (heart rate while still), heart-rate zones, a sleep stage chart, and VO₂max from heart rate (Uth–Sørensen).
- Without a watch: Movement load (0–21 from steps), sleep from Google's Sleep API or the longest screen-off stretch overnight (labelled as an estimate), sleep consistency over 14 nights, the Cooper 12-minute test (stops itself at 12:00), and a 60-second pulse check with the camera and flash for heart rate and HRV. A morning pulse check feeds Recovery when no watch measures HRV.
- Your own entries: add last night's sleep, blood pressure and weight. They're also saved to Health Connect when allowed, so other apps see them.
- ECG isn't available: Health Connect has no ECG type, so recordings stay in the watch's own app. Kadamm says so instead of estimating.
- One name, one number: VO₂max is one figure everywhere (watch, Cooper test, heart rate, then walks, in that order). Fitness age uses it, a session's running score is now called VDOT, the coach's "recovery day" is now an "easy day" (and comes after a red Recovery too), and the Trainer's fitness chart is "Fitness forecast".
- Choose which measures show on Home (up to 6).
- Coach Kadamm follows your Recovery: green days raise targets 5 %, red days ease them and keep the challenges gentle. The coach card shows today's Recovery and the load that suits it (WHOOP's ranges on the 0–21 Strain or Movement load scale: green 14–18, yellow 10–14, red 5–9), says "rest now" once you're past it, and after all three challenges either sends you to rest or, on a green day with room left, suggests an easy walk.
- Steps on the right day: when Android pauses Kadamm for hours (some phones do this overnight), the steps counted in that gap used to land in the hour of the next reading, so yesterday evening's steps could show up as this morning's. They're now placed using Health Connect's hour-by-hour record, or spread over the gap's waking hours and marked as approximate. A one-time repair moves wrongly placed steps from the last four days, only where Health Connect's hours show when they were really taken. Totals never change; only the day and hour.
- Narrow screens: on phones under 400 dp wide, the top bar shows a dot instead of "Steps live", so the profile picture always fits.
- Updates: the update dialog shows plain "What's new" bullets instead of release-page code, with Update and Later. Tapping the version next to the Kadamm logo opens the update card on Profile and checks for a new version.

## 9.7 (versionCode 50)

- Pace consistency score: every walk of 1 km or more gets a score out of 100 for how evenly you held your pace, measured over each 250 m. It shows your pacing pattern (even, negative split, slowed towards the end, or fast start then faded), first and last thirds, surges, a bar per 250 m, and your usual score. The Trainer page tracks the score over your last 20 walks.
- Step spread: Home shows how evenly today's steps are spread over waking hours (7 am to 10 pm), scored 0 to 10, with active hours, the longest quiet stretch and the busiest hour's share. The Trainer page shows the last four weeks and compares weekdays with weekends.
- Goal forecast: where today, this week, this month and this year are heading, worked out only from your own history. Each forecast gives a likely range, the date you'll pass the goal, the steps a day you'd need if you're short, and the expected number of goal days. Today's forecast uses what you usually walk after this hour and gives the chance of reaching your goal. A month chart shows the days so far against the forecast and the goal. The forecast reports its own accuracy against the last four weeks, and days under 500 steps (phone not counting) are left out. The year counts from your first day of step data.
- Calories and weight: active calories a day, week by week, with the last 28 days' fat equivalent, and body weight from Health Connect (scales, Samsung Health and others) or logged in Kadamm. It shows the weight trend in kg per week and, after five weeks, how your active weeks and weight change move together. Logging a weight also updates the weight used for calories.
- Health Connect now asks to read weight. Grant it under Health Connect permissions to bring in scale readings.

## 9.6 (versionCode 49)

- Kadamm for Wear OS: a watch app for any Wear OS 3+ watch (Galaxy Watch, Pixel Watch and others), released as Kadamm-Wear-9.6.apk. It shows today's steps ring, streak and the coach's three challenges, and lets you start a walk or run, pause and finish from your wrist; the session records on the phone with GPS. While a session runs, the watch shows time, distance, steps, pace and heart rate, and its heart rate is saved with the session.
- Watch data from any brand through Health Connect: sleep, resting heart rate and VO2max (Samsung Health, Fitbit, Zepp, Garmin and others), shown in a new "Your watch" card on the Trainer page.
- Weekly challenges: three every Monday, from steps, goal days, WHO's 150 brisk minutes, walks and perfect days, fitted to your usual week. Win all three for a weekly trophy.
- Weekly review from the coach on Sunday evening (notification and card): steps against the week before, goal days, brisk minutes, best day, challenges, and next week's focus. It's shareable, and last week's review shows on Monday and Tuesday.
- Smart nudges: a reminder when your usual walking hour passes quietly, and "so close" when a challenge is 85 % done.
- Recovery days: after more than twice your usual effort, the next day's targets ease and the hard challenges are left out.
- Streak protection: between 8 and 10:30 pm, a warning when your streak is at risk, with the steps and minutes needed.
- Challenge a friend: create a code (for example KDM-S70000-7: 70,000 steps in 7 days) and share it. A friend enters it and sees their progress, then sends back their result. Nothing goes to a server.
- Fitness age: from your watch's VO2max, or estimated from walks with heart rate (labelled as an estimate).
- Sleep and steps: how your sleep differs after active days and quiet days (needs 8+ nights from a watch).
- Records over time: each of the last six months' biggest day, longest walk and fastest pace, with all-time bests highlighted.
- Tapping the tab you're on (or double-tapping any tab) scrolls back to the top.

## 9.5 (versionCode 48)

- Day summary matches the day: it opens with the whole day's steps (the same total as Home), split into steps in sessions and steps from everyday walking, plus whole-day distance and active calories. Session totals are labelled as such.
- New "Session by session" table in the day summary: steps, km, effort and pace for each session, with the day's top session highlighted in every column. Tap a row to open that session.
- Coach Kadamm: the Trainer now has a coach with a face, a greeting and a message written from your own numbers. There are three new challenges every day, drawn from 11 kinds (steps, distance, beat yesterday, brisk minutes, no long sits, a long walk, an early walk, an evening walk, two walks, active hours, cadence), and none repeats from the day before. Targets come from your last four weeks and rise 5 % after a perfect day, or ease after a weak one.
- Finish all three challenges and the coach congratulates you with confetti. There's a morning notification with the day's challenges and a thank-you notification when all are done.
- Coach's report: step trend, consistency, day-to-day swing, weekly rhythm, when you move, walking speed and cadence trends, effort mix and challenge success, over the last 4 weeks.
- Home's trainer card is now a larger coach card showing today's three challenges.

## 9.4 (versionCode 47)

- Steps through the day shows the same total as the top of Home. Day totals and the hourly record now treat a reading after more than 6 hours (overnight) the same way, so they add up alike; a note explains any steps Health Connect hasn't placed in an hour yet.
- Home's Daily goals card shows today's steps as one large number above the goal rows.
- Widgets: the step count is the big main number (larger in the steps ring, and a new large line in the daily goals widget).

## 9.3 (versionCode 46)

- Automatic sessions start the moment Android detects walking, with a visible notification from the first step: "Walking detected · 42 steps · it becomes a session at 100" (updating every 2 seconds), then the normal live session; the mini bar shows too. After you stop, the notification reads "You stopped walking · finishes in 2:40 unless you move again". Recordings under 100 steps still aren't saved. Replaces 9.2's quiet check, which Android delayed until hundreds of steps had passed.
- Widgets update in close to real time: every 5 seconds during a session and while Kadamm is open, and every 5 minutes otherwise while a Kadamm widget is placed (one quick step-counter reading).
- Day summary: totals (total time, moving time, sessions, steps, calories, climb, effort, intensity, distance) and averages (pace, cadence, time, distance, steps and effort per session) shown separately; short recordings under 100 steps and rides are left out (and said so); marked "So far today" until your chosen summary time, then "Final summary". The notification uses the same totals and averages.

## 9.2 (versionCode 45)

- No notification before 100 steps: when Android notices walking, Kadamm quietly checks the step counter every 75 seconds (up to 6 minutes) with nothing on screen, and only starts the session once you pass 100 steps, back-dated to when you started and keeping those steps.
- Sitting breaks reads plainly: where you are now ("Sitting for 42 min" or "Moving now"), one sentence about the day, three labelled numbers, and a list of each sit with its times and length.
- Updates for everyone (like Aalap): Kadamm checks its GitHub releases, offers a newer version on opening (once a day), on Profile and by notification every 3 days, downloads it, checks it's Kadamm, newer and signed with the same key, and opens Android's installer; all data stays. `release.sh` publishes a version as a GitHub release.

## 9.1 (versionCode 44)

- Kadamm Trainer (Trainer.java; Profile → Kadamm Trainer and a Home card): six stages from Starter to 10K runner, worked out from the last three weeks with a checklist for the next one; today's workout with a pace range from your pace zones, the reason, and Start; a 7-day plan per stage, ticked from your sessions, eased when you're tired (form below −20 or load above 1.5) and nudged up when fresh; a 4-week fitness forecast with and without the plan; week-steps and month-challenge projections; coach's notes from your data.
- The capsule's waves roll for 12 seconds when Home opens or a goal value changes, then settle, so the screen goes idle (better for battery and for screen readers). Google Fit and Zepp are now visible to Kadamm, so Import shows them as installed.
- Import history (HealthImport.kt): walks and runs from Samsung Health, Zepp, Google Fit and other apps through Health Connect, 30 days to 2 years back (past data permission beyond 30 days), with distance, steps, calories, heart rate and route when shared; marked with their source, skipping anything overlapping a Kadamm session; daily steps filled in for the calendar (larger figure kept); "Remove imported sessions" undoes it. New Health Connect permissions: exercise, exercise routes, past data.

## 9.0 (versionCode 43)

- A recording becomes a session only at 100 steps: until then an automatic one runs quietly (a minimised "Checking for a walk · 71 of 100 steps" notification, no live card, no mini bar), and one you start shows "71 of 100 steps to count" on the live screen and notification.
- After an automatic recording is dropped for having no steps, new automatic starts are ignored for 10 minutes unless you take 30+ steps, so a phone that keeps "seeing" walking doesn't keep switching the GPS on.
- Day summary: days with two or more sessions get a "Day summary" entry on top of their sessions, opening a full page: every route on one map, totals and averages (distance, moving time, steps, calories, pace, cadence, climb, effort, intensity), relative effort against your recent active days, intensity and pace zones summed across sessions, best of the day (fastest pace, longest, most steps, highest cadence, biggest effort, most climbing, fastest 1 km) linked to the session, the sessions, Share, and the notification time. The nightly notification opens it.

## 8.9 (versionCode 42)

- History's outer page is just the calendar, the month chart, the day's details and one stacked "Your sessions" card; Home no longer has a sessions card.
- "Your sessions" opens the Sessions page: tidy-up (if any), then every day as a stack; opening a day shows its Day summary (all metrics added up and averaged, with Share) and its sessions. The nightly session summary notification opens it there.
- The capsule's waves are longer and roll in a slow swell (16-second cycle) at the same capsule size.
- A pace slower than 30 min per km (2 km/h) shows "—", since it isn't a real walking pace.
- Sitting breaks on Home: breaks taken (getting up after 30+ still minutes), sits over an hour, the longest sit (including one in progress), "still for" now, and a 7 am–11 pm timeline; from Health Connect minute steps when on, else Kadamm's own readings. The sitting reminder now counts from your last walk (10+ steps) and keeps reminding after the step goal is met. Movement quality shows Active hours (hours with 250+ steps) instead of longest sitting.

## 8.8 (versionCode 41)

- Home's Daily goals card is now a liquid capsule (GoalCapsule) in place of the rings: steps (teal, up to 60 %), brisk minutes (coral, up to 25 %) and distance (indigo, up to 15 %) stack as wavy layers that drift while on screen, with the day's % under the capsule and bubbles at 100 %. Beside it, each goal shows its value, its share (+35 %), a bar and what's still to go; the line below spells the total out.
- New "Kadamm daily goals" home-screen widget with the same capsule and the three goals.

## 8.7 (versionCode 40)

- Home's goal card is now three rings: steps (blue), brisk minutes (green) and distance (amber), each against its own goal, gliding to new values; a ring past its goal keeps going in a deeper shade, and closing all three says "a perfect day". Goals has a new Brisk minutes goal (default 30) used by the ring and Today's plan.

## 8.6 (versionCode 39)

- Smart sessions (SessionRules): a session needs 100 steps to be saved (shorter ones still count toward the day); vehicle stretches (15 km/h+ with almost no steps) are cut from any session and pure rides dropped; an automatic session with no steps after 2 minutes is discarded and getting into a vehicle closes it; stepping in place (treadmill, shop) is counted as indoor walking, and a session that is mostly that becomes an indoor session.
- Auto-close replaces waiting on Pause: any session (paused or not) closes after 2, 3, 5 or 10 idle minutes (default 3), changeable on the live screen with a countdown; Finish is always visible.
- Health Connect can be switched off: "Use Health Connect steps" and "Heart rate from a watch" switches; with steps off Kadamm counts only with the phone sensor and sessions.
- Every settings change asks to confirm: goal cards hold changes until Save, choices and theme ask first, switches revert on Cancel.
- Home: tab renamed Home, header "Today's insights"; new "Steps through the day" dot-matrix chart (Kadamm's own hourly counting, Health Connect when fuller), tap or slide to read an hour.
- Readable numbers: pace shows "—" under 50 m or slower than 60 min/km; every ⓘ has a "How to read it" guide for its units.
- Elevation's gradient is now a "Terrain" hill drawing (climb, plateau, descent) instead of a donut.
- Sessions by day moved into History (Home's "Your sessions" opens it); an open day shows a Day summary (totals and averages) with Share; nightly "Today's sessions" notification at a chosen time (default 11 pm) with View and Share; History offers to tidy up old sessions under 100 steps or rides (asks first).
- Lighter in the background: the 1-second screen refresh stops when Kadamm isn't on screen, the recorder writes the route only when it changes (every 3 s at most), the barometer samples at 1 Hz batched, and the analysis cache is capped.

## 8.5 (versionCode 38)

- Today keeps Recent activity to one "Your sessions" card with two neutral cards stacked under it (latest day, its sessions and distance, and the total) with a new layers icon; it opens a Sessions page where every day is listed as an expandable stack, 7 days at a time.
- A session with no distance shows "— /km" instead of "0:00 /km".
- Day stacks on the Sessions page use neutral cards and outlines instead of blue tints.

## 8.4 (versionCode 37)

- Recent activity on Today is grouped by day as stacked cards: Today, Yesterday, then weekday or date. Each shows a date tile, how many sessions were automatic or manual, the day's distance, time and steps, the longest route with a session-count badge, and one peeking card behind it per extra session. Tap a day to fan it open into its sessions (each tagged AUTO or MANUAL) and tap one for its details; open days stay open after Back. "Show 3 more days" adds older days, "Show fewer" goes back.

## 8.3 (versionCode 36)

- Back and swipe-down return to the screen you came from (Profile → Achievements → Back lands on Profile), at the same scroll position; sub-pages show a "‹ Profile" pill.
- Session map: Route / Pace / Grade modes. Pace colours each stretch from your slow (green) to fast (red) 30-second speed and pins this walk's top-3 all-time efforts; Grade colours uphill, flat and downhill (barometer sessions).
- Pace zones: six zones (recovery to anaerobic) around your threshold pace, the best pace you've held for 30 minutes.
- Grade-adjusted pace chart (your pace against flat-ground pace) for barometer sessions; elevation as an area chart with gain, loss, average, min, max and range, in metres above sea level (Android geoid model).
- Cadence and stride dot charts for older sessions too, from Samsung Health's minute steps through Health Connect; gait steadiness (stride variability).
- Today: a coach-style daily plan (60 % step goal, 40 % brisk minutes) with weekly completion bars, and Movement quality: peak-30 cadence, brisk minutes, longest sitting stretch and steps by hour.
- Reports: training load (acute:chronic ratio), peak-30 cadence trend, a weekday × hour "when you move" heatmap, and a pace curve (best pace for 1–60 minutes, all time against the last 90 days). WHO intensity minutes now take each day's larger of session minutes and all-day brisk minutes.
- Badges redesigned: hero with your top medal and tier progress strip, a streak card with a flame, in-progress, personal-best and per-tier shelves, and medals with ribbons.
- Fixes: intensity-zone time was halved for minute-level step data; the analysis warm-up now waits until the app is on screen.

## 8.2 (versionCode 35)

- Session analysis, modelled on premium trackers and computed only from what the phone recorded: an overview with a slow-to-fast scale and nine numbers; a "Kadamm Intelligence" summary; relative effort against your 3-week average, with fitness change; five intensity zones (from cadence, GPS speed or the session average) and WHO intensity minutes; pace with grade-adjusted pace and consistency; details per km with cadence and climb; cadence and stride charts; heart rate and heart-rate zones when a watch writes to Health Connect; elevation with a gradient donut; best efforts (400 m to half marathon) with all-time ranks; matched sessions; walking speed as a health marker; VO₂max (VDOT) and race predictions for runs. Every card has an ⓘ that explains the formula.
- Recording now stores session steps on each GPS point, a 5-second step timeline (indoor too) and barometric altitude, so new sessions get cadence, stride and gradient over time.
- Health Connect: optional heart-rate permission; each session's heart rate is imported automatically. Goals has a new Age setting for maximum heart rate.
- Badges: 45 badges in four tiers (easy, medium, hard, extreme) drawn as medals, with an in-progress strip, tier counts and a detail sheet.
- Reports: a Health & fitness section with intensity minutes against the WHO's 150 a week, the zone mix, fitness/fatigue/form with a 60-day chart, and walking speed and cadence against the period before.
- Profile: a fitness snapshot (fitness, form, this week's intensity minutes, 30-day walking speed and cadence).
- History: Month at a glance redrawn: the line stops at today, goal days get green dots, labelled goal line, peak and today markers, and daily average, goal days and best day under it.
- Smoother: the session history is parsed once and cached (it was re-parsed every second), Places, records and the profile photo are cached, analysis is warmed in the background, page transitions run on hardware layers after layout, and the goal celebration and confetti draw less per frame. Measured on the test phone while switching tabs: janky frames 3.1 % → 1.0 %, 99th-percentile frame 200 ms → 16 ms.

## 8.1 (versionCode 34)

- Route replay: a session's map has Play, a scrub slider and 1×/2×/4× speed. The route draws itself along the streets in GPS time (slow stretches play slower), blue while walking and red while running, with a moving marker and a caption: walking or running, distance and time so far.
- Share replay video: a 14-second 720 × 1280 MP4 of the replay with the numbers counting up and a "Finished" frame, in the app's current theme (no dark/light question). Encoded on the phone in a few seconds; send it on WhatsApp, to any app, or save it to Movies/Kadamm.
- Kilometre dots in their own colours (km 1 green, km 2 yellow, km 3 pink…), with a legend in the map's corner naming each one; during a replay each dot and legend row lights up as you pass it.
- Start is a green round pin and stop a green square pin; the big ring with the total kilometres is gone.
- Share sheets for images and videos add "Save" to the gallery.
- Replay at 1× is a third slower (13.5 s for the whole route instead of 9 s).
- Share image and replay video give the map about four-fifths of the frame; title, date and the numbers sit in one compact band underneath.

## 8.0 (versionCode 33) — major release

- Goal celebration: the first time Kadamm is on screen after you reach your step goal, a full-screen confetti shower with a trophy card ("10,000 steps!", steps beyond the goal, your streak) and Share / Keep going. Once a day, on any screen, including the live map and while the mini bar shows.
- Live mini bar: minimising the live screen (down arrow or swipe down) slides it into a bar above the tabs, like a music player: walking or running, time, distance, steps to your goal with a progress line, and Pause/Resume. Tap the bar and the map grows back up out of it.
- Profile redesigned: you first (photo with a camera badge, name with an edit button, email, member since, streak, badges and explored km), then all-time totals, personal records, shortcuts (Places, Achievements, Goals, Calendar, Share Kadamm), account and appearance.
- Edit your name and add a profile photo (cropped to a circle); the photo also shows in the menu and on Today's header.
- Accounts now live in a SQLite database on the phone (kadamm.db). Several accounts can share a phone; your existing account moved over with the same password. New: change password, switch or add account.
- Login page: accounts already on the phone to tap and log in, a show/hide password toggle, and a strength meter when signing up.
- Places you walk: "Streets you've walked" names the streets you've covered with the ground covered on each and the area it's in. Names come from Android's geocoder, looked up once per 100 m and kept on the phone.
- Route maps: the "1 km / 2 km" labels are gone. Each kilometre is a small ringed dot on the line, and a finished route ends in a green ring counter showing its total kilometres (session maps, the share image and previews). The live map keeps the dots and shows your position instead of the counter.
- Share images are full 9:16 frames (1080 × 1920): the session map fills the top two-thirds with a large distance, time and pace below; reports get the same frame. Both carry the crafted by V mark.

## 7.6 (versionCode 32)

- Places you walk (menu, and Profile): every route you've recorded on one map, opening on the area you walk most, with "Show all" for the rest. Streets count once, in 25 m squares, so only new ground grows it: unique km, how much of your walking was on new ground, new streets this week and month, and an explorer level with the km to the next one. Vehicle rides are left out.
- History calendar redesigned: goal days are green capsules that join into one bar when they follow each other (a streak reads as a chain), other days are dark pills with a small progress bar, and the line under the calendar adds the month's longest chain. Above it, "Month at a glance" draws the month as a landscape with the goal as a dashed horizon; peaks above it are green, and touching it shows any day's steps.

## 7.5 (versionCode 31)

- Share anywhere: one share sheet with WhatsApp (and WhatsApp Business when installed), More apps and Copy. It opens from a share button on Today's step card, the goal streak card and Personal records, each with a ready-written summary of your numbers.
- Share Kadamm: from the menu or Profile, send the app itself (the installed APK) to a friend on WhatsApp or any app, with a short note on how to install it.
- Session and report images: the preview now has WhatsApp, Save to Photos (Pictures/Kadamm, Android 10+) and More apps buttons instead of a single Share button.
- The report image and its caption use the same whole-period distance as the Reports screen.

## 7.4 (versionCode 30)

- Calories fixed: Today showed Health Connect's total calories, which includes your resting metabolism (over 1,000 kcal by midday sitting still). Kadamm now shows active calories only: session estimates plus everyday steps at about 0.5 kcal per kg per km, or Health Connect's active figure when it is higher. The same number is used on Today, the widgets and the drawer.
- Distance is now the whole day everywhere (Today, Goals, drawer, widgets, History): Health Connect's measured distance, or sessions plus everyday steps at your stride length, marked "est. from steps". History's day card shows real session calories instead of 65 kcal per km.
- Today at a glance redesigned: gradient tiles with a small chart each (distance and calories against targets, active time against your move goal, session minutes for 7 days, a walk/run split bar, streak against your best, and a 7-day bar chart for the daily average). The daily average now covers the last 7 finished days, so today's partial count no longer drags it down. The separate distance-target card is folded into the Distance tile.
- Goal streak card: a 14-day chain where linked ticks are your streak, today's open day dashed, longest streak, goal days, next badge, and what today needs.
- Start: one Start button always asks Outdoor or Indoor in a bottom sheet; walking or running is detected automatically. While a session runs, Walking/Running chips let you correct the type.
- Maps: no more direction arrows or 0.2/0.4 km labels. Routes have a gradient line, a green start pin, and a small dot at each whole kilometre ("1 km" pills on large maps), measured on the recorded track so laps are counted and pills never overlap.
- Reports: touch or drag across the bars to see a bubble with the day and its exact steps. A week or month still in progress is compared with the same number of days of the one before; goal days and the daily average count only days that have happened. Distance shows the step-based estimate alongside session distance.
- History: the calendar is a bubble chart. A dashed ring is your goal; the bubble grows with your steps; a finished day is a solid green bubble with a tick, with a halo at 150%.
- Profile: personal records are a trophy shelf of medal cards, with two new records (longest streak, best week). Vehicle rides (15+ km/h with few steps) no longer count for records.
- Notifications: reminders and goal alerts carry a step ring with your percentage, today's steps against the goal, and View today / Start a walk buttons (Open report for the weekly report).
- Home-screen widgets: gradient progress ring with "% of goal", goal line and gradient bars on the week widget, and the corrected distance, calories and move minutes.
- Swipe down to close: pull any page other than Today, History and Profile down from the top to go back; pull the live screen or the start sheet down to close it.
- crafted by V: the maker's mark from Aalap (Great Vibes and Parisienne) sits at the bottom of every page and in the menu.
- Opening a page now always starts at its top.

## 7.3 (versionCode 29)

- Auto-tracking (menu > Auto-tracking, or from the Track card): Android's activity recognition starts a session with the map when you begin walking or running, even with Kadamm closed. Needs location "Allow all the time" for the route. Automatic sessions are marked "Auto"; ones under 3 minutes, 200 m and 300 steps are dropped.
- Sessions finish by themselves after 3, 5 or 10 minutes without movement (or Off), whether started automatically or by you. Paused sessions are left alone.
- Now Bar: on Android 16 the live session is posted as a Live Update (standard ongoing notification with a running timer, goal progress and the distance as its chip) and asks to be promoted, which is what One UI shows in the Now Bar.
- Kadamm insight: the summary opens with one or two conversational sentences written from your numbers, comparing today with your usual same weekday, projecting when you'll reach your goal and mentioning your streak, e.g. "Nice going, Vraj. You're ahead of your usual Wednesday. At this pace you'll get there around 7:40 pm." Still generated on the phone, with no AI service.
- Maps: kilometre markers (every 1 km, 500 m or 200 m depending on length) and direction arrows along the route; a Map: Auto / Light / Dark switch on the session map and the full-screen map.
- Storage & backup (menu): what's stored on the phone, clear the map cache and share images, delete any month's sessions and daily steps, and save or restore a full backup file in any location you pick.
- Fixed: a scroll that started on the dashboard map could open the full-screen map.

## 7.2 (versionCode 28)

- Sessions under 100 m explain why there is no route line or pace and elevation charts, instead of showing an empty map and nothing below it.

## 7.1 (versionCode 27)

- Route lines are easier to see on every map: thicker blue (walk) and red (run) lines with a stronger outline, bigger start and finish markers, and clearer dashed GPS gaps. The share image is tuned to match.
- Tracking readiness is now one compact card: "Ready to track" or what needs fixing, with small GPS, Steps, Alerts, Battery and Health status pills. Tap it to open Permissions.
- Sessions that barely moved (under 100 m) no longer show empty pace and elevation charts.

## 7.0 (versionCode 26) — major release

Kadamm 7 adds everything from 6.4 to 6.7 (background Health Connect sync, reports with custom ranges, achievements and challenges, the large week widget, non-repeating notifications, the daily summary and its notification card) and:

- Maps no longer look broken: GPS gaps are bridged with a thin dashed line, so a route reads as one path.
- Dark maps are redrawn: an inverted, cool-toned map where roads and buildings stand out on black, with a soft glow under the route.
- Share image: a bolder route and bigger start and finish markers, scaled for the 1080-pixel image, with a longer fade into the stats.
- Pace and elevation charts are easier to read: taller, three labelled gridlines, the line coloured blue for walking and red for running, a dashed average line, a shaded area under elevation, and distance marks at start, middle and end. Above each chart: average, fastest and distance for pace; gain, lowest and highest for elevation.
- Kadamm summary is short: a one- or two-word headline and at most three rows (steps against goal, steps to go or streak, and today's sessions or how today compares with your usual day).
- Track an activity is redesigned: four clear choices (outdoor walk, outdoor run, indoor walk, indoor run) with icons and one big Start button that names what it starts. Live numbers and Live screen / Finish / Discard appear only while a session runs.
- Activity overview removed from Today (Reports covers it); a Reports link takes its place.
- New Permissions page (menu, and from Tracking readiness): unrestricted battery for background tracking (with the Samsung battery settings shortcut), precise location, physical activity, notifications and Health Connect, each showing Allowed or Needed with a button to fix it.
- Sessions that look like a vehicle ride (15+ km/h with very few steps) get a note on their summary explaining the speed and the gaps.

## 6.7 (versionCode 25)

- The daily summary notification is now a designed card: collapsed it shows the headline and your steps; expanded it adds a goal progress bar and one row per point with its own coloured icon, the same as the Today card. Buttons: "View today", and "Start a walk" when the goal isn't reached yet.
- Summary time: quick picks for 7, 8, 9 and 10 pm next to the time picker in Notifications.

## 6.6 (versionCode 24)

- Notifications never repeat in a day: each kind has several phrasings, and a phrasing already sent today isn't used again until tomorrow. "Time to move" comes at most three times a day, each worded differently.
- Daily summary: a few plain sentences about your day, written on the phone from your real numbers (steps against your goal and your recent average, sessions, distance, active minutes, streak and what's left). Shown on Today as a short headline ("Over halfway", "Goal done") with one row per point and a small coloured icon each, not a paragraph; the notification lists the same points one per line. Also sent as a once-a-day notification at a time you choose (default 9 pm, switch in Notifications). It runs offline and uses no AI service.

## 6.5 (versionCode 23)

- Custom reports: besides Week and Month, choose "Last N" days (up to 90), weeks (up to 26) or months (up to 12), or pick a start and end date. Each report compares with the same number of days just before it; ranges over two months show weekly bars. The shared image is titled to match ("My last 2 weeks in Kadamm").

## 6.4 (versionCode 22)

- Health Connect background sync: Kadamm can now ask for Android's background-read permission, so Samsung Health's count reaches the widgets and reminders every 15 minutes even while Kadamm is closed.
- Reports (menu > Reports): week or month, with previous periods. Total steps with the change against the period before, a daily bar chart against your goal, distance, active time, goal days, sessions, daily average and best day. Share it as an image (light or dark). A "Weekly report" notification arrives on Monday morning (switch in Notifications).
- Achievements (menu > Achievements): 16 badges (10K and 20K days, 7- and 30-day streaks, goal days, first run, 5 and 10 km sessions, 50/100/500 km totals, 25 and 100 sessions, early bird, night owl), each showing its progress until earned. New badges get a banner on Today and confetti. Challenges with targets you choose: monthly steps, monthly distance and goal days this week.
- Large home-screen widget (4×2): both rings, today's steps, goal, distance, calories and minutes, and this week's step bars.
- "Almost there" is now called "Close to your goal (evening)", with a plain explanation: from the evening time you set, if you are within the chosen number of steps of your goal, a nudge to finish it.

## 6.3 (versionCode 21)

- Rotating the phone no longer rebuilds the screen: the page, scroll position, open menu, live session screen and anything typed stay as they were.
- "Preview notifications" in Notifications sends one sample of each Kadamm notification (live session card, goal reached, progress, time to move, almost there), each titled "Preview", so you can see them before a real one arrives.

## 6.2 (versionCode 20)

- Reminder times are configurable in Notifications. "Time to move": the hours it may remind you (from/until, can span midnight) and how long without steps first (30 min to 2 h). "Almost there": the evening time and how close to the goal (1,000 to 5,000 steps left). Defaults are the automatic times (8 am to 9 pm after 60 minutes; 7 pm at 2,000 steps), with "Reset to automatic".

## 6.1 (versionCode 19)

- Notification settings (menu > Notifications): shows whether notifications are allowed, with an Allow button (Android's permission prompt, or the app's notification settings if it was declined before). Choose what Kadamm sends: details of the live session on the lock screen, daily goal reached, 60% progress, "Time to move" and the evening "Almost there". The reminder switches moved here from Goals & targets.
- Opening animation follows the phone's light or dark mode: it starts on the same colour and logo as Android's own splash screen (white with the blue logo, or black with the black logo), the logo shows as a circle, and the blue circle grows out of it. The app's window colours match too, so there is no white or black flash.

## 6.0 (versionCode 18) — major release

Kadamm 6 brings together everything since 5.2: matched Health Connect steps, the live session screen and lock-screen notification, sharing, the track logo and theme, the ring calendar, walk/run detection, explorable maps, local accounts, and these new features:

- Pace and elevation charts on the session summary, with walking stretches shaded blue and running stretches red. Route points now carry time and altitude, so charts appear for sessions recorded from 6.0 on.
- Personal records on Profile: fastest 1 km and 5 km, longest distance, longest session and most steps in a day. Each opens the session it came from. A new record gets a highlighted card and a burst of confetti the first time you open that session.
- Route library: save a session as a named route ("Morning lap"). Later sessions that follow it (same start and end within 60 m, distance within 15%, same shape) are listed as attempts with your time against your best, on the session summary and on the new Routes page (in the menu), where routes can be renamed or deleted.
- Reminders, with switches in Goals & targets: "Time to move" after an hour without steps (8 am to 9 pm, at most every two hours), and "Almost there" after 7 pm when 2,000 steps or fewer are left. Never during a session.

## 5.5 (versionCode 17)

- New live-session notification: a timer that ticks on its own, distance and pace when collapsed; expanded, it adds steps, active calories, speed, today's steps and a goal progress bar, with Pause/Resume and Finish buttons and a status line (GPS accuracy, paused, indoor). It uses the Kadamm track icon in the status bar.
- The notification is public on the lock screen, so the session can be followed without unlocking. Tapping it opens the live session screen on top of the lock screen; the rest of the app still needs the phone unlocked.
- Notifications use a new silent "Live session" channel at default importance so Samsung shows them in full on the lock screen.

## 5.4 (versionCode 16)

- Health Connect sync now also brings in active minutes for the whole day (minutes with 60+ steps), shown on the Active time tile and counted toward the move-minutes ring, alongside steps, distance and calories.
- Each Kadamm session from the last 30 days is matched against Health Connect: the steps and active calories it recorded during that session's time window are shown on the session summary.
- Session calories are now worked out from pace, time and your body weight (standard MET values for walking and running, active calories only), instead of a flat 65 kcal per km. Treadmill-corrected sessions are recalculated. Body weight can be set in Goals & targets (default 70 kg).

## 5.3 (versionCode 15)

- The whole app now uses the logo palette: black, white and blue (light blue for move minutes). Dashboard tiles and the calendar use shades of blue instead of many colours.
- Routes are smoothed before drawing: GPS wobble is averaged out and the line simplified to 2 m, so walking the same path many times shows one clean line instead of a thick blob. Thinner route line; the start is a dark dot, the finish a blue one.
- Local sign-up and log-in: name, email and password, kept only on this phone (the password is stored as a salted PBKDF2 hash, never in plain text). Shown on first launch, with "Continue as guest". Your name and initials appear on Profile and in the menu; log out from Profile.
- Opening animation: the logo appears, then a blue circle grows out of it to fill the screen and opens onto the dashboard. Also plays after signing up or logging in, and is skipped when the system turns animations off.
- Maps can be explored: drag to move, pinch or double-tap to zoom on the session summary and live screens, with a button to fit the whole route again. The dashboard map stays still so the page scrolls; tap it for a full-screen map. Light maps are toned down so the route stands out.
- Walking and running are split automatically from step cadence (about 150+ steps a minute is running, under ~125 walking) together with sustained GPS speed, and need four agreeing readings before switching. This now works indoors too. Routes draw walking in blue and running in red, with a walk/run key on the summary and on share images.
- Status colours are back: live, connected and goal reached show in green. Each "Today at a glance" tile has its own soft colour (blue distance, orange calories, green active time, purple sessions, teal walking, pink running, amber streak, indigo average).
- Proper vector icons replace text symbols in the bottom bar, glance tiles, menu, goal cards, header settings, menu close and the live map's follow button.
- Redesigned calendar: month summary (steps, goal days, distance), each day drawn as a small ring that fills toward the goal and turns solid blue when reached, a dot for days with sessions, today outlined, streak line, and a selected-day card with steps, progress, distance, active time, calories and sessions.
- The logo follows the theme: white track on brand blue in light mode, and on black with a blue dot in dark mode. The in-app logo follows Kadamm's Light/Dark/System setting, the share image matches its Light/Dark choice, and the app icon switches with the phone's dark mode. White track on brand blue, larger in the header with the wordmark and a version pill.
- New Kadamm logo: a running track with a blue dot marking where you are on it, in black, white and blue. Used for the launcher icon (including themed icons), the app header, the menu and share images.
- Share images come in Light and Dark; the preview lets you switch before sharing.
- Redesigned menu: logo header, profile card, today's progress with a small ring, Activity and Settings sections with counts, a Light/Dark/System switch, a Start activity button, and a full slide-in animation.

## 5.2 (versionCode 14)

- Daily steps now match Samsung Health. Health Connect was adding Samsung Health and the phone's own step tracker together (13 Oct showed 28,425 instead of 15,789). Kadamm reads each source separately and uses the most complete one, for today, past days, distance and calories. It syncs every time the app opens, and the phone sensor keeps the number rising between syncs.
- Kadamm session steps and calories are shown as part of the day ("In Kadamm sessions: …"), never added on top.
- Heart rate and sleep removed from the dashboard and from the permissions requested. Active calories are read when allowed.
- New live session screen in Kadamm's black, white and blue map theme: full-screen greyscale map with a blue route, time, average pace, distance, steps, calories and speed, a large Pause button, then Resume and Finish. It opens on Start, and again whenever the app is reopened during a session.
- Share now creates an image in the same theme: route map, Kadamm logo, and distance, time, pace, steps, calories and elevation, with a preview before sharing.
- Sessions keep running in the background: a refused restart no longer ends the session, an interrupted session is resumed for up to 90 minutes, and Kadamm asks once to be exempt from battery optimisation. Tracking readiness shows the background status.
- Redesigned Goals & targets: today's progress against each goal, colour-coded goal cards with − / + steppers, tinted sliders and presets. Move-minute and stride goals included.
- Dashboard tiles each have their own colour and icon.
- Back from Goals, History, Profile or the step-sources page returns to Today instead of closing the app; back closes the live screen and the menu first.
- New Kadamm logo (two footprints mid-stride) as the launcher icon and in the app header.

## 5.1 (versionCode 13)

- Fixed the app appearing frozen: if Android killed the recorder while a session was active, the saved state stayed "active" forever, so the timer never moved and Pause/Finish did nothing. On launch Kadamm now resumes a session interrupted in the last 10 minutes and saves an older one to History. A system restart of the recorder no longer starts a blank session.
- Fixed outdoor walking distance staying at 0.00 km: the movement reference was reset on every GPS fix, so a walker never crossed the 4 m threshold.
- GPS: only fixes within 20 m accuracy are used, positions are Kalman-smoothed, sustained accurate movement counts without step evidence, and elevation gain, current speed and moving time are recorded. A prompt appears when Location is off.
- Health Connect also reads distance, calories burned, heart rate and sleep (each optional), shows them on the dashboard, and has a Sync now control with last-synced time. Consent and rationale screens follow the app theme; dialogs match Light/Dark.
- New palette (blue, green, orange), a second ring for move minutes with its own goal, heart-rate and sleep cards.
- Drawer redesigned: full-width 52 dp rows with ripple and an active indicator; the Kadamm wordmark is a 48 dp button.
- Main tabs follow the finger when swiping and slide between pages; buttons and rows have press feedback.
- Home-screen widget with the step and move-minute rings.
- StrictMode (network and slow calls on the main thread) is enabled in debug builds.
- `tests/e2e.py` runs on-device checks for launch, drawer, swipe, health screens, sync, permission states, widget and recording.

## 5.0 (versionCode 12)

- Kadamm now counts steps all day on its own, using the phone's hardware step counter. Daily steps no longer depend on Samsung Health sharing with Health Connect. A background job reads the counter every 15 minutes, so the total stays current while the app is closed and survives a reboot.
- Today's total is the most complete of the phone counter and Health Connect (never their sum), with Kadamm session steps filling session windows. The dashboard, calendar, weekly chart, streaks and the live notification all read the same figure.
- Health Connect now refreshes silently each time Kadamm opens and every two minutes while it is on screen, and imports up to 30 past daily totals for the calendar. The connection screen shows which apps supplied the steps.
- New Today screen: greeting header with a step-source chip, an animated goal ring (cyan, violet, amber, then green at 100%), percent complete, steps remaining, and a Start activity button, followed by a bento grid of distance, active time, calories, sessions, walking, running, streak and 7-day average.
- "Daily goal achieved" and "You're making progress" notifications, each at most once a day.
- Weekly chart shows full-day steps against a dashed goal line. Streaks count current, longest and total goal days, and an unfinished today never breaks a streak.
- Saved sessions can be renamed, shared as text, and deleted.
- The map shows your surroundings before you start instead of an empty grid, and route lines scale with screen density.
- Fixed: outdoor distance stayed at 0 when Physical activity permission was denied, because an unreadable step sensor was still used to confirm movement.
- Fixed: starting an indoor session without Physical activity permission could crash on Android 14 and later.
- Fixed: Tracking readiness always reported Health Connect as "Not connected".
- Fixed: calendar dates were hard to read on coloured days; day colours are now tinted.
- The Health Connect screen now follows the Light/Dark theme.

## 4.0.3 (versionCode 11)

- Declared Samsung Health package visibility so the Health Connect setup button can open Samsung Health on Android 11 and later.

## 4.0.2 (versionCode 10)

- Daily step progress now combines the latest Health Connect steps outside Kadamm session intervals with saved and live Kadamm session steps.
- The live tracking notification now shows today's total and remaining steps to the configured goal.
- Health Connect explains when Samsung Health has not shared today's steps, links back to Samsung Health, and refreshes when the user returns.
- Active session intervals are excluded during Health Connect aggregation to avoid double-counting session steps.

## 4.0.1 (versionCode 9)

- Added Health Connect's required privacy-rationale activity and Android 14+ permission-usage alias, with an on-device explanation of step-data use.
- Verified the step access request opens the Android Health Connect consent screen on Samsung Android 16.

## 4.0 (versionCode 8)

- Added configurable daily step and distance targets, live distance-goal progress, and indoor stride calibration.
- Added Indoor / treadmill sessions that use phone step sensors for distance estimates without requiring GPS; users can correct estimated distance against treadmill display after saving.
- Added Android Health Connect READ_STEPS permission and a connection/sync screen. Local-day step totals exclude Kadamm session time windows before combining verified session steps.
- Added live session details and Pause/Resume/Finish actions to the persistent tracking notification.
- Added indoor/outdoor mode labels, Android 14+ health/location foreground-service types, and session start/end timestamps.
- Updated the in-app version label to v4.0.


## 3.0 (versionCode 7)

- Added a discreet v3.0 label beside the Kadamm wordmark.
- Added a 10,000-step session-tracking goal, daily metrics, weekly step/distance chart, calorie estimates, and goal streaks.
- Added GPS accuracy/loss feedback, map follow control, route point filtering, sustained-speed walk/run classification, and manual type correction.
- Added discard confirmation, saved walk/run breakdowns, richer session summaries, and activity intensity colors in the calendar.
- Clearly labels step data as Kadamm session-only until Android Health Connect integration is connected; no estimated distance-to-step conversion is used.

## 2.2 (versionCode 6)

- Corrected swipe order: swipe left through Today, History, and Profile; swipe right to return.
- Added visible walking and not-walking status based on GPS movement and step-sensor changes, with on-screen notifications when movement changes.

## 2.1 (versionCode 5)

- Added a profile and today's walking summary drawer from the Kadamm header.
- Added horizontal swipes between Today and History and enlarged bottom navigation icons.
- Applied Android system-bar insets so the header and navigation clear status and gesture bars.
- Calendar cells now emphasize today; long-press a date to see its session count.

## 2.0 (versionCode 4)

- Added shared semantic theme tokens and Light, Dark, and System appearance settings.
- Added activity summaries and distance charts for 7-day, 30-day, 12-month, and all-time ranges.
- Added GPS permission and step-sensor readiness indicators using the device's actual capabilities.
- Refined accessible focus states and theme-aware maps, cards, and navigation.
- Preserved native GPS recording, step tracking, session history, and route summaries.

## 1.1.0 (versionCode 3)

- Renamed the app to Kadamm and refreshed the native dark interface.
- Added today’s walking session and distance totals, Walk/Run selection, and bottom navigation.
- Added a calendar-based session history and a local guest profile.
- Completed activities now save a route and show distance, elapsed time, average speed, pace, and steps.
- Fixed the stop action so Android does not start a new location foreground service while finishing.

## 1.0.1 (versionCode 2)

- Refined route card sizing on phone screens.

## 1.0.0 (versionCode 1)

- Initial native Android run/walk tracker.
- GPS distance and elapsed-time tracking with pause and resume.
- Android step sensor support with distance-based fallback.
- Local guest profile and route visualization.
## 2.2 (versionCode 6)

- Corrected horizontal navigation: swipe left from Today to History to Profile; swipe right to go back.
- Added live walking detection from GPS movement and step sensor activity, with on-screen status and movement notifications.
