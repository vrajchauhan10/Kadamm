# Kadamm UI audit (Step 0 of the glass redesign)

20 December 2026, version 12.0.0, branch `sync-engine`. No app code was changed for this audit.

**Still missing**
- **Screenshots:** from earlier today, dark theme only. The phone was free just long enough for frame times, so light theme and the screens marked "no screenshot" in section 3 still have to be captured.

## 1. The reference's visual language
Checked against the picture on 20 December. It is a third party's work, so it stays out of git and only its structure is used.
- **Depth:** deep gradient, a large glow, solid glossy shapes drifting behind and in front of translucent panels.
- **Panels:** big corners and a thin border that runs diagonally, from white at the top left into colour at the bottom right. Hardly any fill.
- **Hierarchy:** a centred number, "Steps today", then one bold line of praise. Below it one row of day rings ending in a solid round arrow, then two tiles.
- **Tiles:** icon on the left, small label above a large figure, the unit as large as the figure.
- **Dock:** a solid pill with the label first and then its icon; the other tab is an outlined circle.
- **Settings:** one capsule per row with a plain icon; units are solid white chips with a filled triangle.
- **Chart:** slim white bars on a thin baseline, highlighted bars in colour with the value right above, plain arrows around "This week".
- **Ours instead:** its cubes and cones become Kadamm's own forms (track capsule, lap ring, bead), and its purple becomes cyan to mint.

## 2. How the UI is built today
| | Now | Meaning for the redesign |
|---|---|---|
| Toolkit | Android Views made in Java code; no Compose | Haze, `SharedTransitionLayout` and `HorizontalPager` are Compose only (decision 1) |
| Size | `MainActivity.java`: 4,612 lines, 23 named pages plus session detail, about 110 `render…` methods | Has to move page by page |
| Colours | `KadammTheme.java` has 13 named colours, but there are about 100 more colour values written directly in `MainActivity` and 64 in three other drawing files | A palette swap today would miss most of them |
| Type | System font (Roboto), titles 29sp; about 220 labels at 11sp or smaller | Outfit or Nunito needed; small labels need enlarging |
| Cards | One `card()` helper: flat fill, 16dp corners, 1px line | Good: most cards change in one place |
| Dialogs | One `dialog()` helper using Android's stock dialog, plus 3 custom full dialogs | The stock ones look like another app |
| Motion | Fixed durations (46 in `MainActivity`), decelerate/overshoot curves, no springs; haptics in 2 places | All replaced |
| Reduce animations | `reducedMotion()` exists, but each animation has to ask for it | Becomes part of the design system |

## 3. Screen by screen
Screenshots are in `tests/screens/` (not in git, as they show personal data).

| Screen | What's there | Problems | Screenshot |
|---|---|---|---|
| Home | Header, goal capsule, 11 optional sections, map, start box | Very long; three equal goals compete with the step count; distance is violet; sections share one look | `v12_home`, `v12_home2`, `v12_glance` |
| History | Month arrows, 3 tiles, line chart, calendar, sessions | Closest to the target already; days without data are drawn as 0 on the line | `v12_history` |
| Menu | Profile, today, 20 rows in 5 groups, theme buttons, Start | Rows already open with a tap on any part, but the KADAMM heading does nothing; three overlapping entries (Step sources, Data sources, Connect your watch); same icon for Data sources and Storage | `v12_drawer` |
| Step sources | Sensor, Health Connect, switches, buttons | Stock switches; overlaps with Data sources | `v12_steps1` |
| Data sources | Status cards, order, guide, log | Dense text; ↑/↓ buttons | `v12_sources1` to `4`, `v12_order` |
| Profile, Goals, Notifications, Permissions, Auto, Storage, Import | Settings as cards of text, switches and buttons | No common settings row; units can't be chosen | no screenshot |
| Map, live session, session detail | OpenStreetMap drawn by `RouteView`, panel at the bottom | Panel is opaque; map tiles have their own colours | no screenshot |
| Health Connect permission screen | Own activity, coloured in code | Styled, but not from the shared components. No cause for the reported black screen was found in code | no screenshot |
| Body, Labs, Trainer, Reports, Wraps, Achievements, Routes, Places | Charts and cards | Nine separately written chart views across the app | no screenshot |
| Widgets and notifications | `RemoteViews` layouts | Android doesn't allow live blur, Compose or custom drawing there: only a tinted imitation | no screenshot |

### Nav, pills and chips
- **Bottom nav:** a full-width bar, not floating. The selected tab has a grey rounded rectangle that jumps rather than slides. Each whole third is clickable.
- **Pills:** at least four kinds (version, "Kadamm insight", chart value, back), each made separately.

## 4. Contrast of the new palette
WCAG AA needs 4.5 for normal text and 3.0 for large text and icons. Calculated with a 14% white card.

| On a card at… | White 95% | White 65% | Steps | Goals | Calories | Water | Heart | Sleep |
|---|---|---|---|---|---|---|---|---|
| top of screen | 10.6 | 5.9 | 6.4 | 6.0 | 4.3 | 5.4 | 3.2 | 4.6 |
| middle | 7.4 | 4.5 | 4.4 | 4.2 | 3.0 | 3.7 | **2.2** | 3.1 |
| bottom | 5.5 | **3.5** | 3.3 | 3.1 | **2.2** | **2.7** | **1.6** | **2.3** |
| bottom, over a 20% aqua glow | **4.2** | **2.8** | **2.4** | **2.3** | **1.6** | **2.1** | **1.2** | **1.7** |

- **Dark fix:** a dark navy scrim inside each card under the white glass, stronger lower on the screen. Numbers stay white; the metric colour goes on icons, rings and bars. Glows stay away from text.
- **White pill:** cyan on white is 1.8, so the pill's icon gradient needs deeper cyan and teal, with a navy label.
- **Light theme:** your accents reach only 1.6 to 3.3 on #E8F7F9. Proposed deeper versions, all 4.9 or more: steps #0E7490, goals #047857, calories #BE123C, water #0369A1, heart #9F1239, sleep #1D4ED8.
- **Similar colours:** steps, water and sleep are all blue, and calories and heart are both pink-red. Each metric always gets an icon and a label, never colour alone.

## 4b. "Before" speed
vivo V2648, release build 12.0.0, dark theme, from `dumpsys gfxinfo`. One run each.

| | Frames | Janky | Median | 90% | 99% |
|---|---|---|---|---|---|
| Scrolling Home | 1,299 | 7 (0.54%) | 11 ms | 22 ms | 22 ms |
| Swiping between tabs | 433 | 11 (2.54%) | 5 ms | 10 ms | 21 ms |

Cold start: 660, 573 and 530 ms. Menu opening wasn't measured. The current flat UI is already smooth, so the redesign has to hold these numbers with glass, glows and motion added.

### Changed in the design system (Step 1)
`GlassContrastTest` checks every pair at its worst place. To pass in dark: secondary text is 74% white instead of 65%, glows are at most 11%, and cards have a 76% navy scrim under the glass.

## 5. Where the brief conflicts with the app
1. **"UI reads only from the Room rollups."** The rollups don't hold sessions, goals, sleep stages, stress, today's steps since the last sync, or the kept totals of days before 12.0. Reading only them would change past totals and make today's count lag; adding them would mean changing the sync you want untouched.
2. **Water:** Kadamm has no way to enter it. It can show only what another app shares, and otherwise an empty state.
3. **Number count-up:** only the animation may pass through other numbers; it always ends on the real one, and never counts up from nothing when there is no data.
4. **Widgets:** get the colours and shape, not real glass (section 3).
5. **Idle drift uses battery** while the screen is on. It should stop when the app is hidden, in battery saver, with reduced animations, and during a recording.

## 6. Proposed order
1. Capture the missing screenshots; check section 1 against the reference.
2. Tokens, glass components, background. Dock. All unmoved pages get the new colours at once, so the app never looks half done.
3. Home, History and steps; then sources, permissions and settings; then map, live and session; then the rest.
4. Motion, widgets, then "after" frame times, contrast checks and screenshots in both themes.

Each step is its own commit and leaves a working app.

## 7. Decisions (all agreed as recommended, 20 December)
1. **Move the UI to Jetpack Compose?** Recommended: yes, page by page, with old pages hosted inside the new shell until their turn. This replaces the earlier decision to keep the Java screens, which was made for the sync work. Staying with Views is possible, but without Haze or those transitions: each would be an imitation written by hand.
2. **Where screens read data.** Recommended: Room rollups for hourly, daily and weekly metrics, and the existing `DaySteps` and `Sessions` for the items in section 5.1. The sync stays untouched.
3. **Contrast changes** from section 4 (scrims and deeper light-theme colours). Recommended: yes.
4. **Font.** Recommended: Outfit, as its round figures suit a 56sp number. It would be bundled in the app.
