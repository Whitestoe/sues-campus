# Changelog

[简体中文](CHANGELOG.md) | **English**

## [Unreleased]

### iOS

- Synced the Android 1.3.3 appearance refinements: background dimming now defaults to 48% and is adjustable from 24% to 100%, while redundant Appearance explanations and preview caption overlays were removed

## [1.3.3] - 2026-12-31

<!-- android-release-notes:start -->
### Added

- Permission management now shows battery optimization status and opens the system setting, refreshing immediately when returning to the app

### Improved

- Lowered the default background dimming to 48% with a 24%–100% slider, removed the Home cache-update summary, and trimmed redundant Appearance helper text
- Reminder switches now update only after settings are saved; failed saves or scheduling keep the previous setting and prompt for a retry
- Chaoxing sync now keeps existing to-dos when some courses or lists cannot be recognized, instead of replacing cached data with an unknown empty result
- Unified semantic color, radius, spacing, typography, and motion tokens across Android and iOS, correcting theme color and surface hierarchy differences
- Improved accuracy and error handling for academic parsing, campus-card refresh, Ujing sync and reminders, and parcel SMS recognition

### Fixed

- Fixed the missing action after notification or SMS permission denial: the prompt can now open app settings directly, and SMS permission status refreshes immediately
- Fixed stale Chaoxing results being written when signing out or clearing data races with background sync
- Improved Home and navigation order migration and fallback for damaged preferences so custom orders survive upgrades more reliably
<!-- android-release-notes:end -->

## [1.3.2] - 2026-12-31

<!-- android-release-notes:start -->
### Improved

- Parcel recognition now supports previously unseen carriers, pickup points, and locations: messages with clear context and campus clues are marked for confirmation and then reused, while unknown off-campus locations without campus clues are ignored
- Parcel results can be confirmed in the app, and imported pickup history is displayed more accurately

### Fixed

- Fixed grade refresh remaining stuck on "updating" after a timeout, manual browser handoff, or returning Home
- Fixed duplicate reminders for the same Ujing laundry order when an automatic refresh still reported remaining time
- Fixed insufficient text contrast when the background dim was set too low: the minimum is now 85%, with the slider and saved settings adjusted automatically
- Fixed Chaoxing sign-out leaving session state behind

### Interface

- Unified headers and actions on Appearance and Parcels: back and reset controls moved to the top bar on Appearance, and parcel history uses the grouped list style
<!-- android-release-notes:end -->

### Documentation

- Documented UI design and interaction references in the README and third-party notices, clarifying that no source code was reused

## [1.3.1] - 2026-12-29

<!-- android-release-notes:start -->
### Fixed

- Unified home widget borders and fixed card padding, duplicated countdowns, and editing-mode overlap; the Next Class widget no longer shows semester or week
- Fixed broken drag preview height, long content covering the layout toolbar, and inability to move widgets to the end; added drop highlighting and edge auto-scroll
- Expanded parcel SMS recognition for campus pickup points, shelf numbers, pickup codes, and carriers; imported historical pickups and surfaced them on Home and the Parcels page
- Renamed the Account learning button to "Sync Chaoxing" so it matches the sync screen it opens
<!-- android-release-notes:end -->

## [iOS 0.5.1] - 2026-12-29

### Fixed

- Unified the Home Campus Card widget border with the other widgets; the wide Next Class widget no longer shows semester or week
- Renamed the signed-in Chaoxing account button to "Sync Chaoxing" and added its English localization

## [1.3.0] - 2026-12-29

<!-- android-release-notes:start -->
### Added

- Home widgets now use a consistent primary/secondary card hierarchy: the Campus Card remains emphasized while other widgets use lighter flat surfaces; information is presented as label → value → metadata and wraps cleanly
- Settings, Toolbox, and Account now use grouped lists; Appearance adds phone-proportioned theme previews, a background preview, and a dimming control
- Expanded accessibility semantics, 48dp minimum touch targets, and large-text layouts
- Complete Simplified Chinese and English interfaces, including reminders, home widgets, update prompts, and image cropping

### Fixed

- Fixed background syncs writing stale results after cancellation, non-cancellable Chaoxing requests, and stale writes after signing out or switching accounts
- Fixed corrupted caches being treated as missing, partial clear-data failures being reported as complete, and academic/learning snapshots being saved without encryption
- Fixed incorrect status handling and stale data in Ujing reminders, campus-card transactions, exam states, and update checks after malformed responses, concurrent refreshes, or expired sessions
- Fixed SMS receiver storage work running on the main thread, invalid reminder-cancellation requests, and thread-safety risks in shared stores

### Improved

- Reduced page-wide clock recomposition, sampled background image decoding, and blur-related memory overhead
- Unified HTTP clients, serialized shared storage access, and standardized local-cache read results for more reliable recovery
<!-- android-release-notes:end -->

## [iOS 0.5.0] - 2026-12-29

### Added

- New card hierarchy and clearer page information layout across Home, Schedule, Grades, Exams, Campus Card, Ujing, and Learning, while keeping the existing sidebar
- Toolbox, Account, and Appearance now use grouped lists; Appearance adds phone-proportioned theme previews plus background, blur, and widget-opacity controls
- Complete English interface: iOS now supports Simplified Chinese and English and follows the system language

### Fixed

- Fixed clipped or overlapping content at large text sizes: the schedule switches to a list at larger sizes, and grid row heights scale with text
- Fixed reminder switches and scheduling getting out of sync after notification permission changes, and academic sync re-entry or stale callbacks overwriting newer results
- Fixed corrupted versus missing local caches being conflated, partial local-data clearing being treated as successful, and stale data remaining after expired sessions
- Fixed quick-link images being decoded synchronously in views, high-frequency home clock refreshes, and incomplete WebView subframe navigation checks

### Improved

- Unified cards, typography, settings rows, and 44pt minimum touch targets; added VoiceOver labels and hints to icon buttons and course blocks
- Improved Home and quick-link refresh/image loading, plus notification scheduling, session-expiry, and local-storage error handling

## [1.2.4] - 2026-12-29

<!-- android-release-notes:start -->
### Fixed

- Fixed background syncs and academic sign-in pages continuing to run and write stale data after signing out, switching accounts, or clearing app data
- Fixed Ujing queries, laundry history, and automation tasks updating stale results or retaining an expired login state after concurrent refresh or cancellation
- Fixed main-thread local-storage reads and writes during startup and web-session cleanup that could cause jank
- Fixed laundry reminders staying out of sync with background state or surviving cleanup

### Improved

- Improved storage initialization and background task lifecycle handling for smoother startup and stronger data isolation after sign-out
<!-- android-release-notes:end -->

## [iOS 0.4.1] - 2026-12-29

### Fixed

- Fixed expired Ujing sessions or sign-out leaving stale status and in-progress laundry orders visible; expired sessions now clear the keychain session and saved laundry records and cancel related reminders
- Fixed Campus Card refresh preserving the previously cached transactions when balance refresh succeeds but transaction fetching fails; expired sessions now clearly request a new sign-in
- Fixed Ujing history and Campus Card transaction responses with missing or malformed data being treated as empty lists, preventing incorrect cache clearing
- Fixed stale data overwriting newer results during academic sync, sign-out, and demo-mode transitions, and ensured keychain deletion failures are reported

### Improved

- Improved session-expiry handling, notification snapshots, and recovery after local-storage errors for Ujing and Perfect Campus

## [1.2.3] - 2026-12-14

<!-- android-release-notes:start -->
### Fixed

- Fixed background syncs, quick-launch requests, and downloads still writing old data or overwriting newer data after signing out or clearing app data
- Fixed partial failures clearing Chaoxing caches, stale sync results overwriting newer results, and web login or redirects losing captchas and manual sign-in input
- Fixed campus card and Ujing authentication failures being misclassified, failed semesters losing existing grades, and unexpected numeric values breaking screens
- Fixed corrupted SMS pickup records being overwritten as empty data and canceled update downloads still being reported as failures
- Fixed concurrent notification scheduling overwriting requests, laundry reminders not restored after reboot, and in-flight laundry automation not canceled promptly on sign-out

### Improved

- Improved text contrast on themed containers and source colors so accent, success, warning, and error colors stay clearly distinguishable across themes
- Improved large-text layouts for schedules, home widgets, top bars, and appearance settings to prevent clipped text, with clearer accessibility state
- Improved large-text display for home customization and quick-launch tiles, added move-to-top and move-to-bottom actions, and honored the system reduce-motion setting
- Reduced memory used when decoding and saving background images, crops, and shortcut icons to lower the risk of running out of memory on large images
<!-- android-release-notes:end -->

## [iOS 0.4.0] - 2026-12-14

### Fixed

- Corrected the destinations of three built-in quick-launch shortcuts so they no longer open in-app pages; third-party apps without a reliable launch URL now show an explanation and an App Store option
- Fixed a single failed Chaoxing sub-request clearing local caches, unknown Ujing states erasing data, stale requests writing after sign-out, and concurrent notification schedules overwriting one another
- Fixed academic-sync cancellation, semester updates losing old grades, teaching-week boundaries, and local data cleanup, and strengthened keychain-save and account persistence checks

### Improved

- Home widgets and quick-launch tiles can now be reordered with drop and spring-back animations and haptic feedback, while respecting Reduce Motion
- Navigation pages can be shown, hidden, reordered, and reset, so personal entries can match the user's workflow
- Aligned twelve themes' derived colors, state colors, and text contrast with Android, and extended Dynamic Type across widgets, lists, buttons, and utility screens
- Added XCTest unit tests and an iOS test workflow, and release builds now run tests before producing the unsigned IPA

## [iOS 0.3.11] - 2026-12-14

### Fixed Perfect Campus failing before sending the SMS code

- The key-exchange response is now read and decrypted as plain-text Base64 instead of being parsed as JSON, which caused "unrecognized data" when tapping Send
- The login bootstrap now matches Android so the SMS code and sign-in steps can proceed

## [iOS 0.3.10] - 2026-12-14

### Fixed missing even-week classes and skipped next class

- Odd/even week markers are now evaluated per comma-separated section, so `1~5(单),6~16周` no longer hides all even weeks in 6–16 (including week 14)
- This one rule also drives the current-week timetable, whole-semester view, home next-class card and course notifications; existing cached schedules recover without a resync

## [iOS 0.3.9] - 2026-12-14

### Dynamic type support + screenshot-based visual checks

- All typography now follows the system text size via `UIFontMetrics` (equivalent to Android sp/`fontScale`), so larger text settings scale widgets, lists and buttons
- Widget header rows grow with the font size; home widget heights increase accordingly so content does not collide when text is enlarged
- Quick-link tiles grow with the font size (equivalent to Android `fontExtra`), avoiding clipping at accessibility sizes
- Screenshot pipeline now also captures accessibility text sizes and iPhone SE (small screen) for adaptive-layout regression checks

## [iOS 0.3.8] - 2026-12-13

### Appearance page aligned with Android + remaining performance work

- Appearance header now matches Android (Reset / Appearance / Done); preview height aligned (two widgets at 132pt)
- Background blur slider unit is dp, matching the Android copy
- Theme colors are cached instead of rebuilding palettes and dynamic UIColors on every render
- Background image is written off the main thread
- The account page chains "academic settings → academic sync" via onDismiss instead of a 0.35s delay
- Quick links "Add website" now uses the same card size as entries (icon container, 13pt label); the "Custom sites" section title is always shown

## [iOS 0.3.7] - 2026-12-13

### Stability hardening before release

- Demo data can no longer leak into real caches; a corrupted local snapshot is backed up before reset
- Signing out of Chaoxing/Ujing/campus card clears the previously shown name, phone and data
- An empty array no longer counts as a completed sync: schedule, grades and exams show a sync prompt instead of empty data
- Leaving the academic sync screen cancels the run; stale polling callbacks are dropped by generation number
- A failed exam page no longer discards the course and history data already read
- Chaoxing no longer clears the cache when every sub-request fails; a missing campus-card balance is an error instead of ¥0
- Notification scheduling is serialized; permission is requested only while a reminder switch is on
- Same course with different rooms is no longer merged into one cell; transparent widget images keep their alpha
- Smaller fixes: permission status display, credential-save failure message, sidebar hit area, home edit-mode exit

## [iOS 0.3.6] - 2026-12-13

### Academic sync flow fixes

- After a successful academic login the sync continues automatically; users no longer
  have to tap "Load academic data" a second time
- When the academic session expires the saved account is used to sign in again; without a
  saved account the app now says "open the page and sign in", instead of the misleading
  "academic page returned no data"
- The sync watchdog was raised from 180 s to 420 s so the serial multi-semester pass
  (5 semesters x timetable/exams/scores) is not killed prematurely
- Verified with a real account: current semester, 4 courses in week 13, 6 courses for the
  semester, weighted GPA 3.310 over 54 grades and 25 finished exams all match the Android device

## [iOS 0.3.5] - 2026-12-13

### Drawer and typography follow the real Android device further

- The phone drawer now starts below the top bar and uses the Android `sidebarWidth` token
  (144dp on a 360dp screen, roughly 37% of the width), and has
  24pt rounded corners with a shadow on the trailing side, so it no longer covers the
  status bar; sidebar rows are 36pt high with 8pt corners and 14pt labels, header title 24pt
- Removed the top-right refresh button (the Android top bar has no such entry; refresh is
  pull-to-refresh only)
- Page intro cards now use Android sizes: 24pt title, 12pt status, 11pt detail, 10pt footnote;
  regular page cards use 18pt titles and 12pt badges (home widgets keep the 13/9 widget scale)
- Account rebuilt to match Android: academic account = status + "Configure account" sheet;
  Chaoxing = name + switch/sign-out; Perfect Campus = connect/relogin/disconnect;
  Uclean = masked phone + relogin/sign-out; local data on its own card
- Chaoxing page header shows the Chaoxing user name once signed in (same `userLogin4Uname.do`
  endpoint as Android); section titles are 20pt
- Uclean statistics card shows only the selected category (monthly spend + record count);
  segmented buttons are 48pt high with 14pt labels
- Home Chaoxing card badge now shows the task type (Assignment/Check-in/Exam) like Android

## [iOS 0.3.4] - 2026-12-13

### Aligned page-by-page with real Android device screenshots

- Sidebar order now matches Android: Home / Campus card / Timetable / Exams / Grades / Chaoxing /
  U净 / Quick links / Toolbox / Account; “课程表” renamed “课表”; phone drawer width is 60% of
  the screen, matching the Android drawer ratio
- Grades: three-decimal GPA (`formatGpa`), “已评学分” wording, “本学期/所选学期” label, an
  empty-term card (“xxx 暂无成绩”), and a full-card “还没有成绩缓存” hint when nothing is cached
- Exams: pending / finished / no-data empty states now use the exact Android strings
- Chaoxing: header shows the standalone-session note plus “更新于 MM-dd HH:mm”; the login button
  only appears when there is no cache at all
- Timetable: summary line adds “第 N 周 · N 门课程 · sync time”; course blocks show start and end
  time on two lines again, as on Android
- Home: default widget order is campus card / Chaoxing / U净 / next class / exams; the Chaoxing
  card now shows the nearest homework (countdown badge + title + course + deadline); the next-class
  card adds “学期 · 第 N 周”, period range and teacher; the Android-less refresh button is gone
- Campus card: update time uses “MM-dd HH:mm”, matching Android `formatMonthDayTime`

### Notes

- This round used `adb` screenshots from a real device (1260x2800, Android build 1.2.2); Android
  was not modified
- The device disconnected mid-way, so U净 / Quick links / Toolbox / Account were aligned from
  source only

## [iOS 0.3.3] - 2026-12-13

### Visual alignment (page-by-page against Android via simulator screenshots)

- Removed duplicated in-content page titles; pages now use the Android-style header card
  (19sp title + 11sp status + 9sp detail)
- `SectionCard` now always fills the available width, fixing shrunk cards on campus card,
  U净, exams and Chaoxing pages
- Grades: student card + single-line "term / GPA / credits" + 13sp score rows (evaluated in
  primary color, pending in notice color)
- Exams: left-aligned filter chips (`ExamFilterRow`) + 16sp exam cards + empty-state card;
  removed the per-page term filter that Android does not have
- Campus card: status card + a single content card (42sp balance, card number, updated time,
  monthly transactions, category summary, all records); cached data stays visible when the
  session expired, and the in-page login form was removed (login lives on the account page)
- U净: status card + three equal-width kind buttons + three-column monthly stats + running
  order countdown + record list
- Chaoxing: one card per section (16sp title + item count + 7pt dot rows), matching
  `LearningSection`
- Account: dropped accent bars and corner badges; titles 18sp semibold, status 12sp, detail
  10sp, all buttons 44pt (filled / outlined / danger tint), and removed the "About" card
  Android does not have
- Timetable: course-block time is now a single `HH:mm-HH:mm` line instead of three lines

### Notes

- iOS only; Android remains the baseline and is unchanged
- Added the `ios-screenshots` workflow: every push to main renders all 11 pages in light and
  dark mode on a macOS simulator and force-updates the `shots` branch for side-by-side review

## [iOS 0.3.2] - 2026-12-10

### Home and appearance

- Fixed the large empty gaps between home widgets: the card background now fills the whole
  cell (matching Android `AtomicWidgetSurface`'s `fillMaxSize`); previously it only covered
  its intrinsic content height and left the remainder as blank space between rows
- Card shadows no longer use an iOS-only y offset (2/6/12 → 0), matching Compose's flat shadow
- Page spacing (16/12/8/24) and corner radii (12/8/16/4) now come from design tokens,
  reducing style drift from Android
- The timetable's 8/10/7pt micro type is collected into `TimetableMetrics` constants

### Features

- Account page gained an "About" card showing version and build (it was previously impossible
  to tell which build was installed on device)
- Notification scheduling is capped at 56 of the 64 iOS pending-notification slots, keeping the
  nearest reminders and re-scheduling whenever the app returns to the foreground

### Notes

- iOS only; Android remains the baseline and is unchanged

## [iOS 0.3.1] - 2026-12-10

### Real-device fixes

- Timetable column misalignment: each row computed its conflict column width from the
  period index instead of the weekday, so the header and rows disagreed. Columns are now
  sized per weekday, share the screen width when there is no conflict (matching Android's
  weight layout), and scroll horizontally only when a conflicting column is widened
- Timetable hint no longer claims courses "rotate every 4 seconds"; they render side by side
- Missing courses: the current semester now prefers the academic API's structured
  `activities` (weekIndexes/weekday/startUnit) and falls back to text parsing; the dedup key
  also includes teacher, end period and start time so different teachers are not collapsed
- Sync result and system log now include parse diagnostics (structured count, text line
  count, dropped lines and samples) for verifying missing courses on device
- Campus card errors no longer surface raw English system messages: network, timeout,
  interception and parse failures each get a Chinese hint; parse failures log the first 160
  characters of the response for diagnosis

### Notes

- iOS only; Android remains the baseline and is unchanged
- If the academic endpoint returns an interception page, retry on campus network/VPN; the
  diagnostic log stays on device and is never uploaded

## [iOS 0.3.0] - 2026-12-10

### Functional parity with Android

- Course detail now shows credits, total hours, course type, exam mode, opening department
  and teaching format, parsed from academic print-data (`activities` / `lessonSearchVms`);
  historical semesters get the same fields
- Rolls up the 0.2.9 parity items: exams are no longer split by semester, overlapping
  timetable courses render side by side with horizontal scrolling, the grades page has a
  student info card, and the campus card shows the last four digits

### Notes

- iOS-only change; Android remains the baseline and is untouched
- Language switching stays out of scope for this version

## [iOS 0.2.9] - 2026-12-10

### Functional parity with Android

- Removed the exam page's semester switcher (exams are never split by semester on Android)
- Overlapping timetable courses now render side by side, widening their day column; the grid scrolls horizontally
- Grades page shows a student info card (name, student number, major, class) parsed from the academic print-data
- Campus card shows the last four digits of the card number

### Notes

- iOS-only change; Android remains the baseline and is untouched

## [iOS 0.2.8] - 2026-12-10

### Functional parity with Android

- The Chaoxing status card shows the last fetch time (matching Android's fetch-time row) and clears it on sign-out

## [iOS 0.2.7] - 2026-12-10

### Functional parity with Android

- Timetable course blocks now use a five-color palette keyed by a hash of the course name (same rule as Android `CourseVisuals.kt`), so a course keeps its color in the grid and detail sheet

## [iOS 0.2.6] - 2026-12-10

### Functional parity with Android

- Fix the reminder-scheduler compile error introduced in 0.2.5 (`snapshot.courses` field name), restoring reminders
- Toolbox sections now follow Android order: reminders → appearance → permissions → …
- Ujing gains a monthly-stats card with amount and count per category (washer / dryer / water)
- Reminder switches now default to off (the previous `@AppStorage` defaults overrode the scheduler defaults)

## [iOS 0.2.5] - 2026-12-10

### Functional parity with Android

- Local notifications rewritten to match Android's three schedulers: all four switches default off; courses 15 minutes ahead (next 14 days, up to 80); exams and Chaoxing exams 2 hours ahead; Chaoxing homework at its deadline; Ujing at the estimated finish time; the iOS-only sign-in reminder is removed
- Chaoxing page gains a connection card (connected / not signed in, explanation, "go to account" button); the account page gains "sign out of Chaoxing", which clears the web session and cached tasks
- Grades default to the current semester only, GPA uses two decimals, and ungraded rows show "not graded"
- Exams page gains the "N upcoming exams" summary row
- Schedule course blocks show the start-end time line and a single-line course name so the 58pt cell is not clipped
- The default home layout drops the grades card (Android defaults to five widgets) and the empty state becomes the "no modules yet" guidance card
- Quick Links gains built-in "Perfect Campus / Qi-An-Xin VPN / Ujing" entries (matching Android's built-in entries); the Ujing page gains a login-status card and a bind entry; the Chaoxing countdown refreshes every 30 seconds
- The academic sync web view is hidden at 1×1 by default like Android's background fetch, with a "show page" toggle in the toolbar

### Notes

- iOS-only changes; Android remains the behavioral baseline

## [iOS 0.2.4] - 2026-12-10

### Functional parity with Android

- Schedule week fallback: when the semester start date cannot be parsed, the server-reported teaching week is used; if both are missing the screen shows "week unknown" and switches to the whole semester instead of pretending it is week 1
- Learning tasks now follow Android grouping: homework / exams / sign-in sections, with sign-in items in progress pinned on top

### Notes

- iOS-only changes; Android remains the behavioral baseline

## [iOS 0.2.3] - 2026-12-10

### Functional parity with Android

- Added a campus-card page: balance, monthly count, category totals, and full transaction history, with Perfect Campus SMS login and refresh; the home campus-card widget now opens it
- Quick links VPN branch now retries every 3s for up to 30s and opens the page once the probe succeeds; added "Open QiAnXin VPN" and "Retry" actions, foreground re-probe, and an App Store hint on failure
- Reminder settings gained per-category switches (course/exam/learning/laundry) that reschedule local notifications immediately
- Fixed the outdated "manually paste cookie" note in the toolbox

### Notes

- iOS-only changes; Android remains the behavioral baseline

## [iOS 0.2.2] - 2026-12-10

### Design parity with Android

- Added shared design tokens in `shared/design-tokens.json`, generating both Swift and Kotlin constants via `tools/generate-design-tokens.ps1`
- Sidebar now matches Android: grouped rows, 13pt text, 44pt row height, 840pt breakpoint, no icon column or duplicate version footer
- Home grid no longer stretches the last rows; wide cards use a 60/40 top-aligned split; all 12 widgets were re-aligned with the Android widget sources
- Academic sync gained the WebKit viewport fix, cancel semantics, a 45s heartbeat watchdog, partial-success saves, and a campus-network probe
- Electricity and delivery widgets are intentionally out of scope for iOS

### Notes

- Android-only system integrations (automatic VPN, notification listening) remain removed on iOS, with guidance to use the official apps

## [1.2.2] - 2026-12-09

<!-- android-release-notes:start -->
### Added

- Added an in-app language setting (System default / 简体中文 / English) under Appearance settings

### Removed

- Removed the Android home-screen widgets, the widget settings screen, and their entry hints

### Fixed

- Fixed the feedback category buttons being hard to tell apart when selected in the graphite theme
- Fixed the academic login page not showing image captchas
- Fixed the academic sync page staying untappable after a failure until the timeout
- Fixed learning notifications not triggering while the app is in English
- Fixed the electricity query waiting five minutes when Perfect Campus is not installed
- Fixed the academic page closing on a load error and losing what the user had typed
- Fixed the Chaoxing homework-entry scan hanging when a page never responds
- Fixed electricity parsing for labels sharing a line with the value and room numbers with letters
- Fixed notification-triggered Chaoxing sync canceling an in-flight sync
- Fixed the crop-background screen still showing Chinese in English mode
<!-- android-release-notes:end -->

### iOS (0.2.1)

- Added the in-app language setting (Simplified Chinese / Traditional Chinese / English)
- Fixed demo data being persisted over real courses, scores, and campus card data
- Fixed periods 13-15 missing from the schedule and the next class picking a later course
- Fixed reporting a successful save when persistence failed, repeated notification prompts, and Ujing losing all data when one order request fails
- Fixed a crash on launch when a palette color was written incorrectly

### Documentation

- Updated the home-card, language-setting, and version references in the README and privacy notice

## [1.2.1] - 2026-12-09

<!-- android-release-notes:start -->
### Added

- English UI: the app now follows the system language and switches between Chinese and English across the home screen, toolbox, academic pages, campus card, settings, and notifications

### Improved

- Home cards refresh immediately after sign-in state, feature toggles, room binding, or accessibility changes instead of waiting for the next poll
- Desktop widgets gain two-column and information-rich large layouts with colors and copy aligned with in-app widgets

### Fixed

- Desktop widgets no longer disappear after an upgrade or become impossible to add again
- Academic sync no longer fails outright when QiAnXin VPN is connected but the campus network is not ready; it now rechecks availability and explains the state
- Learning SMS reminders and dorm electricity automation no longer miss Chinese on-screen labels in the English UI
- "Already up to date" in the update check no longer falls back to Chinese
<!-- android-release-notes:end -->

### iOS

- Added historical-semester schedules, with archived terms available to view and switch between
- Exams are grouped by semester and grades can be filtered by semester
- Fixed sync staying on "Syncing" after an academic page failed to load
- Fixed old reminders still firing after notification permission was denied
- Semester parameters in academic sync are now URL-encoded correctly

### Docs

- Updated version numbers and download links in the README, iOS install, and iOS release documents
- Added release notes for 1.2.1 and iOS 0.2.0

## [1.2.0] - 2026-12-08

<!-- android-release-notes:start -->
### Added

- Light and dark variants for all six themes, with system-following or in-app display modes
- Live-preview selection, compact and full-width layouts, free dragging, empty-area placement, and removal for home widgets
- Image backgrounds, background blur, widget glass opacity, and fixed-ratio cropping for backgrounds and website icons
- Desktop widget previews with consistent information hierarchy between in-app and home-screen widgets

### Improved

- A narrower sidebar that enters from left to right and exits to the left, preserving more room on small screens
- Unified theme colors across button states, quick links, dialogs, the sidebar, and top-right actions
- Graphite now uses neutral graphite tones without blue selection frames, buttons, update prompts, or action text
- Consistent drag-lift feedback, widget rotation, page transitions, and reduced-motion support
- Better text fitting, icon sizing, and widget content density across screen widths, landscape, and large fonts

### Fixed

- Home update prompts now open the update dialog directly after entering the toolbox
- Expense category totals on the campus card are readable over light image backgrounds
- Navigation reorder items no longer turn into dark blocks with excessive shadows
- Dialog containers now follow the active theme
- U净 selection buttons, quick links, and layout actions no longer retain blue accents
<!-- android-release-notes:end -->

### iOS

- Added the six-theme system, component glass opacity, background blur, and in-app background/icon cropping
- Moved home layout actions to a bottom add/finish bar and hid navigation and refresh controls while editing
- Replaced text-only home component choices with live previews that distinguish compact and full-width layouts
- Added square cropping for custom website icons and moved VPN markers below website names
- The schedule now defaults to the current week, supports a whole-semester
  view, and rotates overlapping courses with details
- Background crops now match the current display ratio, and schedule rotation uses a transition animation
- The home Chaoxing compact widget uses the same card slide transition
- Quick link surfaces now follow the widget glass opacity setting

### Documentation

- Reorganized both READMEs around badges, platform support, download matrices, feature tables, and document navigation
- Removed internal research, page-design specifications, and handoff requirements
- Updated the iOS installation guide with official LiveContainer + SideStore links and an Agent-assisted checklist
- Added a bilingual documentation index and aligned README, release, and contribution navigation

## [1.1.3] - 2026-12-07

<!-- android-release-notes:start -->
### Added

- Background cropping now uses a fixed crop frame matched to the device display ratio

### Improved

- Overlapping schedule courses rotate with a four-second card slide transition
- The home Chaoxing compact widget uses the same rotation timing and transition
- The full image can be moved, pinched, or adjusted with the zoom slider inside the crop frame

### Fixed

- Removed blank areas that appeared after moving the image inside the crop frame
- Fixed quick link surfaces not following the widget opacity setting
<!-- android-release-notes:end -->

## [1.1.2] - 2026-12-04

<!-- android-release-notes:start -->
### Added

- A “Current week / Whole semester” switch in the schedule, defaulting to the current week
- Rotating display for overlapping courses, with details available for the visible course

### Improved

- The whole-semester view retains courses from completed weeks
- Course details show the course code, and rotating cells show the current position

### Fixed

- Schedule records with the same course code are merged into one course with combined rooms
- Records with different course codes remain separate even when their names match
<!-- android-release-notes:end -->

## [1.1.1] - 2026-12-03

<!-- android-release-notes:start -->
### Added

- Home atomic modules can be added, removed, dragged, and arranged independently
- Android home-screen widgets for the next class, exams, Chaoxing, and campus card
- Six themes: Graphite, Warm Sand, Indigo, Ocean, Iris, and Clay
- Adjustable component transparency, image backgrounds, and background blur
- In-app cropping for background images and custom website icons
- Unified permission management and grouped reminder and test-feature controls
- Custom website names, URLs, VPN requirements, icons, and ordering

### Improved

- Modular home dashboard with compact and full-width layouts
- Collapsible, reorderable sidebar navigation
- Clearer schedule, grade, exam, and Chaoxing layouts
- Consistent sizes and colors for normal, primary, and destructive actions
- Unified icon sizes for built-in apps, custom sites, and the add action
- Independent refreshes for academic and Chaoxing data

### Fixed

- Text falling back to black on dark theme surfaces
- Theme inconsistencies between widget previews, app cards, and desktop widgets
- Crop-page crashes, missing confirmation controls, and fullscreen overlap
- Missing cropping and incorrect VPN placement for custom website icons
- Delivery test navigation appearing before the test feature is enabled
- Inconsistent styling for exit, disconnect, and destructive actions
<!-- android-release-notes:end -->

## [1.1.0] - 2026-12-03

<!-- android-release-notes:start -->
### Improvements

- Update downloads now resume after network interruptions
- The app retries with fixed public Release mirrors and exponential backoff when GitHub is unreachable
- Updates verify file size, SHA-256, package name, and APK signing certificate before installation
<!-- android-release-notes:end -->

## [1.0.5] - 2026-12-02

<!-- android-release-notes:start -->
### Fixes

- Permission card descriptions now expand with system font and display scaling instead of being clipped
- Moved the Chaoxing event monitor test switch above navigation and ordering settings
- Android update details now exclude releases and changes for other platforms
<!-- android-release-notes:end -->

## [1.0.4] - 2026-12-02

### Added

- Unified permission management in the toolbox for notifications, SMS,
  accessibility, notification access, update installation, and exact alarms
- Feedback in the toolbox with problem, suggestion, and data-error categories
  that opens a prefilled GitHub Issue
- Matching notification permission management and feedback entry points on iOS

### Improvements

- Toolbox features are ordered by expected use frequency, with updates and
  feedback at the end
- Account sections are ordered for faster access to academic, Chaoxing,
  Perfect Campus, U净, VPN, and local-data management
- Shortened account, accessibility, electricity, Chaoxing, U净, and
  data-clearing descriptions

### Documentation and licensing

- Root README is now English with a separate Chinese `README.zh-CN.md`
- Added complete GPL, MIT, and Apache-2.0 license texts
- Documented upstream sources and revisions for both Kotlin and Swift code
- Expanded the privacy notice to Android and iOS
- Added release policies, contribution guidance, a code of conduct, and
  issue/pull-request templates
- Release assets include license bundles and build-commit metadata
- iOS releases now use immutable `ios-v*` tags
- Chaoxing monitor state is revalidated after returning to the app

### Fixes

- Clearing iOS data also removes WebKit data, notifications, the device
  identifier, and pending reminders
- VPN status checks now use the active network
- Tightened WebView navigation, file access, and mixed-content policies
- Empty Chaoxing notifications no longer trigger refreshes
- Technical source, license, and build metadata is hidden from update details
- Removed plaintext HTTP exceptions for academic domains

## [1.0.3] - 2026-12-02

### Improvements

- Academic refresh and campus-network shortcuts test direct availability before
  starting a VPN connection

### Fixes

- Improved returning to the app after an electricity query
- Prevented automatic return actions from closing the app

## [1.0.2] - 2026-12-01

### Fixes

- Existing custom shortcuts can now be edited
- Custom names are limited to two lines
- Icon size adapts to card width, with the VPN marker fixed at the top-left

## [1.0.1] - 2026-12-01

### Improvements

- Update progress and completion notifications return to the app and open the
  update dialog
- Chaoxing task rows show one explicit white time value and one blue live
  countdown without duplicate gray details

## [1.0.0] - 2026-12-01

### Improvements

- Chaoxing task deadlines, start times, and end times are separated from the
  live remaining-time countdown

## [0.28.18] - 2026-12-01

### Improvements

- U净 refreshes once in the background after its countdown ends and continues
  waiting if the order is still active
- Removed home pull-to-refresh and periodic home refresh; each feature page now
  owns its data updates

## [0.28.17] - 2026-12-01

### Added

- Replaced website shortcuts with a unified Quick Access page containing Perfect
  Campus, Qianxin VPN, U净, and custom websites
- Added a management mode with long-press reorder and live position swapping
- Delete controls appear only in management mode and support removing custom
  websites one by one

### Improvements

- Renamed the accessibility service to “SUES Campus Automation” to reflect VPN
  and Perfect Campus automation

## [0.28.16] - 2026-12-01

### Added

- Added a standalone website shortcuts page with names, URLs, and custom icons
- Uses three icons per row and falls back to the first character of the name
- Each website can request VPN access before opening

### Fixes

- Chaoxing task countdowns now update continuously
- The U净 button in the toolbox now uses the same half-width layout as the
  entries above it

## [0.28.15] - 2026-12-01

### Fixes

- Fixed stale percentages and progress bars in background update notifications
- Incomplete update files are deleted immediately on cancellation or failure,
  with interrupted leftovers retained for no more than 24 hours
- Clearing local data now stops update work and removes update files, check
  records, and notifications

## [0.28.14] - 2026-12-01

### Improvements

- Academic refresh restores automatic VPN navigation when disconnected and
  reports failure after 30 seconds
- Notes for every skipped version are combined in a fixed-height scrolling
  window
- The update-check entry point remains in the toolbox; home version notices
  navigate to it

## [0.28.13] - 2026-11-30

### Fixes

- Removed the duplicated “Update details” title in the update dialog
- Release bodies no longer generate a duplicate update heading
- Removed the duplicate “Cancel download” action
- Update downloads now run through WorkManager and continue in the background
  with notification progress

## [0.28.12] - 2026-11-30

### Improvements

- Unified colors for account titles, status, descriptions, and actions
- Invalid Perfect Campus sessions no longer appear as successful
- Unified primary, secondary, destructive, and close button styles

## [0.28.11] - 2026-11-30

### Fixes

- Removed the duplicate close button from the “already up to date” dialog
- Unified close, cancel, later, and complete button colors and styles

## [0.28.10] - 2026-11-30

### Improvements

- All event reminders are disabled by default for new users, including U净
  laundry-completion reminders
- GitHub Release update details are now concise, user-facing descriptions

## [0.28.9] - 2026-11-30

### Added

- The home screen shows an available-version notice that navigates to update
  checking

## [0.28.8] - 2026-11-30

### Added

- First-run guidance for Android restricted settings and accessibility access

## [0.28.7] - 2026-11-30

### Fixes and improvements

- Added feedback and automatic dialog dismissal when U净 login succeeds
- Fixed incomplete and unscrollable landscape navigation
- Added restricted-setting guidance and reminders after returning from Settings
- Academic refresh no longer forces a VPN check or navigation
- The toolbox supports manual update checks and version summaries
