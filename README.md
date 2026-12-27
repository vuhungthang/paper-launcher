# Paper Launcher, version 1

A calm, original Android home screen for daily use on a Pixel 7. Personal, offline, no
INTERNET permission, no analytics, no network use. This is the **Quiet** design from
`design/` (printed-page feel, no icons, no dividers): two styles, **Mono** (pure black and
white) and **Paper** (warm), each following the system light/dark setting — four looks in
total. Default style is Mono.

Application id `app.paper.launcher`, label "Paper". Kotlin + Jetpack Compose, one `:app`
module, minSdk 31, compileSdk/targetSdk 36, JVM 17.

## Build, test, lint

Prerequisites on this machine:

- JDK 21 at `/usr/lib/jvm/java-21-openjdk` (the app compiles to JVM 17 bytecode)
- Android SDK platform 36 and build-tools 36.0.0 at
  `/home/vuhungthang/.local/share/assistor-android/sdk`
- No secrets, no local `gradle.properties`, no `local.properties` are required.

```bash
export ANDROID_HOME=/home/vuhungthang/.local/share/assistor-android/sdk
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew --no-daemon --max-workers=4 assembleDebug test lint
```

The Gradle wrapper (Gradle 8.11.1) was copied from
`/home/vuhungthang/Documents/Projects/hex-viet/android` (wrapper files only — no
`gradle.properties`, signing or keys), with the distribution URL and SHA-256 checksum
unchanged:

| File | SHA-256 |
|---|---|
| `gradlew` | `9cbbb4d68ff7fb5211c4d58f598ac9d8664c05fdcd1e5f59b7f2c3ac1ee00af0` |
| `gradlew.bat` | `0f3ed8f03b50934cb8c48b15a470d5c20a30a5385825e48b55bcc8ea3d8f8e18` |
| `gradle/wrapper/gradle-wrapper.jar` | `2db75c40782f5e8ba1fc278a5574bab070adccb2d21ca5a6e5ed840888448046` |
| `gradle/wrapper/gradle-wrapper.properties` | `145bf797299c8cfecaeac8801d5aa6f6b7678a80d5c8e12802734ab0393a411e` |

Known-working dependency versions pinned in `app/build.gradle.kts`: AGP 8.10.1,
Kotlin 2.1.20 with the Compose plugin, Compose BOM 2025.05.01, activity-compose 1.10.1,
lifecycle-viewmodel-ktx 2.8.7, JUnit 4.13.2.

## Install

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug APK is built at `app/build/outputs/apk/debug/app-debug.apk`.

## Set as the home app

1. Open **Paper** once from the app drawer (it registers both `HOME` and `LAUNCHER`).
2. Long-press empty space on the home screen → **Change default home app** opens the system
   home-app chooser. (Or use **Settings → Apps → Default apps → Home app**.)
3. Choose **Paper**.

## Get the old home screen back (if something goes wrong)

Paper is a normal home app; the system launcher is never disabled.

- From inside Paper: long-press empty space → **Change default home app** → pick the old
  launcher.
- From Android Settings: **Settings → Apps → Default apps → Home app** → pick the old
  launcher. If you can't reach Settings from the home screen, open the notification shade,
  tap the Settings gear, or open the recent apps screen and open Settings from there.
- From a computer with adb (removes Paper's home role without uninstalling the app):

  ```bash
  adb shell cmd role remove-role-holder android.app.role.HOME app.paper.launcher
  ```

  (On older releases, `adb shell pm set-home-activity <old.launcher>/<activity>` or
  `pm clear-defaults` also work.) Paper itself has no "exit" or "disable" trap: its home
  screen always renders even if saved data is missing or damaged (see Robustness).

## Look and layout

Colors, type sizes, weights, spacing and the layout follow `design/README.md` and the
PNGs in `design/` (Quiet light/dark, all-apps light/dark, and the B/W white/black looks):

| Look | Background | Ink | Accent |
|---|---|---|---|
| Paper light | `#EFECE5` | `#292824` | `#BC593D` |
| Paper dark | `#171614` | `#EDE6DA` | `#C9954C` |
| Mono white | `#FFFFFF` | `#000000` | — |
| Mono black | `#000000` | `#FFFFFF` | — |

- Date: Newsreader, 35.1 sp (29 sp in all-apps), line-height 1.14, tracking −0.01 em;
  weekday normal weight 450 (light looks) / 400 (dark looks), month + day italic 400.
- Left margin 36.6 dp; date top 128.2 dp (home) / 100.7 dp (all-apps); handwritten mark
  42.7 × 16.8 dp, 19.8 dp under the date.
- Home favorites: text-only Inter 20.6 sp, 50.3 dp minimum row height, up to six, bottom
  anchored in the thumb zone (row height/gap matches the 561.6 dp list top on the 412 ×
  915.6 dp reference screen when six favorites are present).
- All-apps: date compact, then a quiet inline search, list rows 54.9 dp minimum / Inter
  21.4 sp; alphabet strip 44.2 dp wide, top 90 dp, height 735.6 dp on the reference screen,
  letters 11.4 dp (fixed-size controls, not affected by font scaling), selected letter
  16 dp/16.8 dp bold with a faint right-edge thumb disc, accent in Paper, ink in Mono.
- Paper grain is a single cached, tiled noise bitmap at ~3–4% alpha drawn once behind
  content (cheap; absent in Mono). B/W modes have no tint or grain.
- Edge to edge: window draws behind system bars; status/navigation bar icon appearance
  follows the look (dark icons on the two light looks, light icons on the two dark looks).
  Status bar/cutout and navigation-bar/cutout insets are respected; content starts at
  100–128 dp from the top, well clear of the camera hole, and bottoms clear the gesture
  bar. In landscape the display-cutout insets shift content and the alphabet strip inward.
- Body text contrast (WCAG): 12.51:1 Paper light, 14.58:1 Paper dark, 21:1 B/W; secondary
  text uses 72% ink (≥5.1:1 in all four looks — covered by `ContrastTest`). Dark amber
  accent is 6.79:1. The unselected alphabet letters and faded neighbour rows keep the
  design's lower opacities as non-body scrubber chrome; the selected letter is full
  opacity (or accent).

## Requirements 1–12: how they are met

1. **Home app.** `MainActivity` declares `MAIN` + `HOME` + `DEFAULT` (and `LAUNCHER`,
   singleTask, stateNotNeeded). Pressing Home delivers a new home intent → `onNewIntent` →
   `goHome()` clears all-apps, search, menus and panels. A `BackHandler` is always enabled:
   Back closes the topmost overlay/all-apps/search, and on plain home it consumes and does
   nothing.
2. **Home screen.** Weekday + month/day from `java.time` with the current `Locale`,
   updated on each minute boundary, on `TIME_TICK`, `TIME_CHANGED`, `TIMEZONE_CHANGED`
   (clears cached default zone), `DATE_CHANGED`, `LOCALE_CHANGED`, and on resume. Mark is
   a Compose vector path from the design SVG. Favorites are text only, no icons/dividers.
   No unread dot.
3. **Favorites.** First successful app load seeds up to six defaults from installed
   launcher activities in the main profile (`DefaultFavorites`: Phone, Messages, Camera,
   Maps, Music, Notes or close equivalents by package/label, never the launcher itself,
   never work-profile apps). Add/remove/replace/reorder via long-press empty space, or
   add/remove via any app's long-press menu. Max six, no duplicates. Persistence:
   versioned Base64 line file written atomically (`tmp` + fsync + atomic move) to both
   `files/paper/favorites.v1` and `favorites.v1.bak`; load falls back to the backup and
   heals, and never throws on missing/damaged data (falls back to empty/uninitialized and
   re-seeds defaults from installed apps). Uninstalled favorites disappear (`removed`);
   favorites whose package is installed but not currently launchable (disabled, updating,
   profile paused/unavailable) stay stored and hidden, and reappear when available.
   Package-replace broadcast (`EXTRA_REPLACING`) and a short removal grace period protect
   updates from purging a favorite. Favorites in a work profile store the profile's user
   serial and launch in that profile.
4. **Edge alphabet.** A 52 dp-wide right-edge touch zone starts a scrub gesture; the first
   touch opens all apps and fades the alphabet in (160 ms). Sliding selects letters by
   vertical position with a light `CLOCK_TICK` haptic on every change (no VIBRATE
   permission needed). The all-apps list is one continuous sorted list grouped by section;
   selecting a letter scrolls to that section (showing the previous letter's last row faded
   above and following letters below). Releasing leaves the all-apps list open and fades the
   alphabet out. Letters with no apps scroll to the nearest following (or previous)
   section without error. Sorting/grouping normalizes Unicode: case folded, diacritics
   stripped, Vietnamese Đ/đ → d (and Ø→o, Ł→l, ß→ss, Æ→ae, Œ→oe); accented Latin sorts
   under its base letter. Digits, symbols and non-Latin names go to a `#` group placed
   first in the list and also added to the alphabet strip as `#` when present, so they are
   reachable by scroll, search and scrub.
5. **Gesture navigation.** Chosen approach: (a) request system gesture exclusion for the
   right-edge alphabet strip with `View.setSystemGestureExclusionRects`, (b) keep a
   52 dp-wide touch zone so touches starting just inside the reserved edge (outside the
   system back inset) reach the launcher, (c) consume Back on the home screen so an
   accidental back gesture there cannot leave the user without a home screen, and
   (d) release/cancel the scrub cleanly if the system cancels the stream.
   Limits (Android applies a 200 dp cap on the vertical extent of exclusion rects per
   edge): the system can still claim an inward swipe from the outer ~24 dp edge outside
   the honoured exclusion region; in that case the scrub ends at the last selected letter
   and the all-apps list stays open. Starting the gesture a few dp inward within the same
   52 dp strip works without exclusion. System home/quick-switch gestures from the bottom
   are not excluded (as required by Android).
6. **All apps and search.** Swipe up on the home background opens all apps (the date
   block is also an accessible "Open all apps" button). Search is an inline field below
   the compact date; matching ignores case, accents and extra whitespace
   (`TextNormalizer`). The list is driven by `LauncherApps` for all profiles returned by
   `LauncherApps.getProfiles()`; work-profile apps are listed (with "work profile" in
   their accessibility description) and launched with `LauncherApps.startMainActivity` using
   that profile's `UserHandle`. Paper filters out its own package. `LauncherApps.Callback`,
   package add/remove/replace/change broadcasts, profile broadcasts, locale changes and
   `onResume` reload the list off the main thread, without a restart.
7. **Long press.** Every favorite row and all-apps row uses `combinedClickable` and opens a
   quiet bottom panel with: **App info** (`LauncherApps.startAppDetailsActivity`, correct
   profile), **Uninstall** (`Intent.ACTION_DELETE` with `package:` URI → system's own
   confirmation; hidden with a caption for system apps, and for work-profile apps where
   the safe path is App info inside the work profile), and **Add to favorites** /
   **Remove from favorites** (disabled with "(full)" and a quiet message at six).
8. **Styles.** Mono and Paper, default Mono. Both follow `isSystemInDarkTheme()` (four
   looks). Long-press empty space on home opens one panel containing only: the Mono/Paper
   switch (applies immediately and is persisted with `commit()` off the main thread), the
   favorite editor (up/down reorder, Replace, Remove, Add with searchable app picker,
   unavailable favorites labelled and removable), and **Change default home app**
   (`Settings.ACTION_HOME_SETTINGS` with a fallback to `Settings.ACTION_SETTINGS`). No
   other settings exist.
9. **Look.** Follows `design/README.md` and the PNGs (see Look and layout above).
   Newsreader and Inter are bundled as variable TTFs with their OFL texts in
   `assets/licenses/`. Edge to edge with readable system bar icons in all four looks;
   content and the alphabet strip respect cutout, status bar and navigation-bar insets.
10. **Motion.** All transitions use `tween(160 ms, FastOutSlowInEasing)` with no spring or
    bounce (home ↔ all-apps crossfade; alphabet fade). The system "Remove animations"
    setting is read from `Settings.Global.ANIMATOR_DURATION_SCALE` and observed with a
    `ContentObserver`; at 0 the duration becomes 0 and fades are instant. Scrub scrolling
    is immediate.
11. **Robustness.** App launch, app info, uninstall start and settings start are all
    wrapped; failures show a quiet in-app message (live region for TalkBack) and refresh
    the list. No package, file or settings query runs on the main thread (favorites/style
    load and save, app list load, installed-presence checks, animation-scale reads all run
    on `Dispatchers.IO`; favorites writes are serialized with a `Mutex`). Home composes
    immediately and shows saved favorites as soon as the small file read completes while
    the app list loads separately. Rotation keeps state in the ViewModel and responsive
    `BoxWithConstraints` layouts; at 200% font scaling text sizes scale, rows grow and
    wrap long names instead of truncating, home favorites/all-apps/menus/panels/pickers all
    scroll, the alphabet strip caps its own size to the available height, and compact
    heights reduce top spacing.
12. **Accessibility.** Minimum 48 dp touch targets throughout (favorite rows 50.3 dp,
    all-apps rows 54.9 dp, alphabet touch zone 52 dp wide, search/clear/panel/picker/menu
    actions ≥48 dp). TalkBack can open every app and favorite (rows are buttons with
    "Open …" / "Options for …" labels), reach all apps without the edge gesture (date
    button + "Open all apps" custom action on the home node; the alphabet strip is hidden
    from accessibility while the list itself is scrollable), open the home options panel
    via a custom "Home options" action, and use long-press actions through
    `combinedClickable`'s long-click action. Body text contrast is ≥4.5:1 in all looks.

## Permissions, package visibility and the uninstall fact-check

The app's own manifest requests exactly one permission:

- `android.permission.REQUEST_DELETE_PACKAGES` — protection level **normal** (API 26+).
  It is declared because Uninstall is a listed v1 feature and launches the system
  uninstaller for another package.

Fact-check of the previous note that "uninstall needs no permission": the official
reference for `REQUEST_DELETE_PACKAGES` is protection level normal and states that apps
targeting API 28 (P) or higher **must hold it** to use `Intent.ACTION_UNINSTALL_PACKAGE` or
`PackageInstaller.uninstall(VersionedPackage, IntentSender)`; `ACTION_UNINSTALL_PACKAGE`
documents the same requirement. The `Intent.ACTION_DELETE` reference does not explicitly
list the permission, but declaring this normal permission is correct for targetSdk 36 and
covers the system uninstaller path. Sources:
<https://developer.android.com/reference/android/Manifest.permission#REQUEST_DELETE_PACKAGES>,
<https://developer.android.com/reference/android/content/Intent#ACTION_UNINSTALL_PACKAGE>,
<https://developer.android.com/reference/android/content/Intent#ACTION_DELETE>.

No `QUERY_ALL_PACKAGES`, notification access, storage, camera, contacts, accessibility
service or INTERNET permission is declared. `<queries>` declares `MAIN`/`LAUNCHER` (so
launcher apps are visible to the package query) and `ACTION_DELETE` with `package:` scheme
(so the system uninstaller resolves). The merged manifest additionally contains
`app.paper.launcher.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, a signature-level
self-permission injected by `androidx.core` 1.13.1 for its receiver helpers; it is not a
user-facing or normal runtime permission and is not requested by Paper's code. The merged
manifest also contains `androidx.profileinstaller`'s standard receiver (protected by
`android.permission.DUMP`, exported) and startup provider from Compose's transitive
dependencies; they are part of the AndroidX baseline-profile installer and do not request
any additional permission.

## Fonts and licenses

Android cannot load woff2, so the official Google Fonts repository TTF files were
downloaded, bundled and their OFL texts included in the APK (`assets/licenses/`):

| Bundled file | Source URL | SHA-256 |
|---|---|---|
| `res/font/inter_vf.ttf` (Inter variable `opsz,wght`) | <https://raw.githubusercontent.com/google/fonts/main/ofl/inter/Inter%5Bopsz%2Cwght%5D.ttf> | `29160a80ff49ddcab2c97711247e08b1fab27a484a329ce8b813d820dc559031` |
| `res/font/newsreader_vf.ttf` (Newsreader variable `wght,opsz`) | <https://raw.githubusercontent.com/google/fonts/main/ofl/newsreader/Newsreader%5Bopsz%2Cwght%5D.ttf> | `8a08d13f8a6c0d51be379a60af84f945f65369a67e509ee3c3bdcc421254d7c1` |
| `res/font/newsreader_italic_vf.ttf` (Newsreader Italic variable) | <https://raw.githubusercontent.com/google/fonts/main/ofl/newsreader/Newsreader-Italic%5Bopsz%2Cwght%5D.ttf> | `796668611f80b64d5adf182fde3b6f29ed83b4e7cbec7b96937e84ac01364792` |
| `assets/licenses/OFL-Inter.txt` | <https://raw.githubusercontent.com/google/fonts/main/ofl/inter/OFL.txt> | `5b9321a4298cfeb6b34354164a1c3afc3db114569984c502b9b35d988fd58c57` |
| `assets/licenses/OFL-Newsreader.txt` | <https://raw.githubusercontent.com/google/fonts/main/ofl/newsreader/OFL.txt> | `fdfad38143ec470553cae82a1e45320bdd1b9ec70415d37bd0171051d8a4ded8` |

Both families are SIL Open Font License 1.1. Weights 400/450/500/600/700 are selected via
the variable weight axis; optical sizing is set to 27 for Inter and 44 for Newsreader to
approximate the browser's automatic optical sizing at the design's 27–28 px and 46 px sizes.

## Robustness and data safety

- **Favorites file format** (`FavoritesCodec`, versioned `paper-favorites-v1`): header line,
  `initialized=0|1`, one `favorite=<urlsafe-base64 package>|<base64 activity>|<base64
  label>|<userSerial>|<0|1 system>` line each. Any malformed line/header/base64/number
  makes the whole copy invalid; decode never throws. Duplicate keys are dropped and the
  list is capped at six.
- **Atomic + dual copy**: writes go to a temp file, `fd.sync()`, then atomic move
  (`Files.move(..., ATOMIC_MOVE)` with fallback) to the primary and again to the backup.
  Reads try primary then backup; recovery from backup also heals primary. Storage errors
  are caught.
- **Uninstall vs update**: if a saved favorite is not in the launchable list, the app
  checks whether its package is still installed for that profile. Installed-but-not-
  launchable (disabled/updating/paused profile) and packages currently in a
  `PACKAGE_REMOVED(EXTRA_REPLACING=true)` window are hidden but retained. A favorite whose
  package is gone is hidden immediately and purged after a grace period (2.5 s if the app
  had been seen in this process, 15 s if first seen missing, e.g. process started
  mid-update), unless an add/update event restores it first.
- **Launch failure**: `LauncherApps.startMainActivity` failures are caught; a quiet
  message ("Couldn't open <name>") appears for ~2.6 s and the list refreshes; nothing
  crashes and the home screen remains usable.
- **No blocking main-thread work**: see requirement 11.

## Architecture and files

```
app/src/main/java/app/paper/launcher/
  MainActivity.kt                 edge-to-edge activity, home-intent reset, ViewModel wiring
  model/AppEntry.kt               AppKey, AppEntry, Favorite (plain data, no Android types)
  core/                           pure Kotlin, JVM unit-tested:
    TextNormalizer.kt               lowercase + Unicode decomposition + special Latin map
    AppAlphabet.kt                  base letter, sort, sections, `#` handling, strip letters,
                                    target-section selection, LetterStripGeometry
    AppSearch.kt                    case/accent/whitespace-insensitive label filter
    DefaultFavorites.kt             first-run defaults from installed main-profile apps
    FavoriteListOps.kt              add/remove/replace/move/toggle, max six, dedupe
    FavoritesCodec.kt               versioned Base64 line format, strict decode
    FavoritesRepository.kt          primary/backup fallback + healing + safe save
    FavoritesReconciler.kt          visible / hidden (installed or updating) / removed
    StyleSetting.kt                 Mono/Paper + DateFormatting + Motion
    Contrast.kt                     WCAG contrast helpers
  platform/
    LauncherAppsRepository.kt       LauncherApps profiles, app list, presence, launch, app info
    FileFavoriteStorage.kt          atomic dual-file storage
  ui/
    LauncherViewModel.kt            state, IO coroutines, callbacks/broadcasts, actions
    PaperTheme.kt                   four looks, variable font families, text styles
    PaperApp.kt                     edge-to-edge, system bars, date ticker, back handling, overlays
    Components.kt                   insets, mark, grain, date header, action buttons, search, message
    HomeScreen.kt                   home layout, gestures (swipe up / long press empty space)
    AllAppsScreen.kt                compact date, search, grouped LazyColumn, scroll-to-letter
    AlphabetOverlay.kt              edge touch zone, gesture exclusion, haptics, fading strip
    Overlays.kt                     context menu, home options panel, favorite picker
```

`app/src/test/java/app/paper/launcher/` contains 57 JUnit tests (see below).
`design/` and `SPEC.md` are unchanged from the base commit.

## Tests

`./gradlew test` runs the same unit tests for debug and release variants (57 tests per
variant, JUnit 4):

- `AppAlphabetTest` (8): normalization incl. Vietnamese Đ/Ø/ß, sorting, section grouping
  and order, digits/symbols/non-Latin `#` group, strip letters, nearest-section fallback,
  letter-strip geometry and clamping.
- `AppSearchTest` (7): case-insensitive, accents ignored (Vietnamese, French), non-Latin,
  blank query, whitespace collapsing, no-match.
- `DefaultFavoritesTest` (6): Pixel-like defaults in order, never uninstalled apps, missing
  categories, close equivalents and localized labels, ignores work profile/own package,
  no duplicates.
- `FavoritesCodecTest` (8): round-trip incl. Unicode/empty label/work profile/system flag,
  empty list, 13 damaged variants, truncation, CRLF, dedupe/cap at six, initialized flag.
- `FavoritesRepositoryTest` (8): missing storage, save/load, damaged primary falls back and
  heals, both damaged empty, missing primary, throwing reads/writes, clamp six.
- `FavoritesReconcilerTest` (7) + `FavoriteListOpsTest` (4): available refresh, uninstalled
  removal, temporarily unavailable hidden, updating hidden and restored, updating wins
  over not-installed, work serial matching; list add/remove/replace/reorder/toggle/max.
- `DateFormattingTest` (4), `StyleSettingTest` (1), `MotionTest` (1), `ContrastTest` (3).

## Not verified without a device

Per the assignment, no emulator/device was started, stopped or connected during this build.
The following are covered by code review, unit tests and lint only and should be checked on
the Pixel 7 in the later device step:

- Real rendering of the four looks against the design PNGs (font optical sizing,
  variable-weight appearance, letter placement, spacing and Paper grain visibility).
- Gesture navigation behaviour and the exact behaviour of the 200 dp system gesture
  exclusion cap on the Pixel 7, including how many edge positions work from the outer edge
  vs a few dp inward.
- Actual haptic tick feel (`CLOCK_TICK`), TalkBack traversal and focus order, 200% font
  scaling and rotation/small-screen/multi-window layouts, and cutout insets in landscape.
- Live package install/remove/update broadcasts, work-profile launch into the right profile
  (and work-profile app info), the system uninstall confirmation flow, and the
  `ACTION_HOME_SETTINGS` chooser.
- Real process death/reboot/app-update persistence of favorites and style, and the
  date rollover at midnight/time-zone/locale change on device.
- Whether a work-profile app's Uninstall is better routed via App info than hidden; current
  implementation hides direct uninstall for work apps and points to App info (the system
  uninstaller launched from the personal user would target the personal copy).

## Optional ideas (not built in v1)

- Monochrome themed-icon polish, a user-drawn custom mark editor, an "all apps" swipe-up
  affordance hint on first run, and user-selectable alphabet strip widths for very small
  screens.
