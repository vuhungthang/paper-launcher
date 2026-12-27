# Paper Launcher, version 1

A calm, original Android home screen for daily use on a Pixel 7. Personal, offline, no
INTERNET permission, no analytics, no network use. This is the **Quiet** design from
`design/` (printed-page feel, no icons, no dividers): two styles, **Mono** (pure black and
white) and **Paper** (warm), each following the system light/dark setting — four looks in
total. Default style is Mono.

Application id `app.paper.launcher`, label "Paper". Kotlin + Jetpack Compose, one `:app`
module, minSdk 31, compileSdk/targetSdk 36, JVM 17.

## Build, test, lint

Prerequisites:

- `JAVA_HOME` pointing at JDK 21 (the app compiles to JVM 17 bytecode).
- `ANDROID_HOME` pointing at an Android SDK with platform 36 and build-tools 36.0.0.
- No secrets, no `local.properties`, no machine-specific `gradle.properties`.

```bash
export ANDROID_HOME="<path to Android SDK>"
export JAVA_HOME="<path to JDK 21>"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew --no-daemon --max-workers=4 assembleDebug test lint
```

The Gradle wrapper (Gradle 8.11.1) was copied from a local `hex-viet/android` project
(wrapper files only — no `gradle.properties`, signing or keys). The distribution URL and
SHA-256 checksum in `gradle-wrapper.properties` are the official Gradle 8.11.1 values; the
wrapper was checked with `sha256sum` and by running the builds:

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

Paper has no "exit" or "disable" trap: its home screen always renders even if saved data
is missing or damaged (see Robustness).

## Look and layout

Colors, type sizes, weights, spacing and the layout follow `design/README.md` and the
PNGs in `design/` (Quiet light/dark, all-apps light/dark, and the B/W white/black looks):

| Look | Background | Ink | Accent |
|---|---|---|---|
| Paper light | `#EFECE5` | `#292824` | `#BC593D` |
| Paper dark | `#171614` | `#EDE6DA` | `#C9954C` |
| Mono white | `#FFFFFF` | `#000000` | — |
| Mono black | `#000000` | `#FFFFFF` | — |

- All sizes use the design conversion `design CSS px × 412/540 = dp`: left margin 36.6 dp;
  date 35.1 dp (home) / 29.0 dp (all-apps), line-height 1.14, tracking −0.01 em; date top
  128.2 dp (home) / 100.7 dp (all-apps); handwritten mark 42.7 × 16.8 dp, 19.8 dp under
  the date. Design values are encoded as sp at font scale 1 (they scale with the system
  font size per accessibility).
- Lighter weights in dark looks: date 450 light / 400 dark; app names 500 Paper-light and
  Mono-white, 450 Paper-dark, 400 Mono-black; tracking −0.01 em on light looks and
  +0.002 em on dark / B/W-black looks.
- Home favorites: text-only Inter 20.6 dp, 50.3 dp minimum row height, up to six, bottom
  anchored in the thumb zone (561.6 dp list top on the 412 × 915.6 dp reference screen
  with six favorites).
- All-apps: compact date, quiet inline search, list rows 54.9 dp minimum / Inter 21.4 dp,
  list starts ~289.8 dp from the top on the reference screen; alphabet strip 44.2 dp wide,
  top 90 dp, height 735.6 dp on the reference screen, letters 11.4 dp (fixed-size controls,
  capped to fit the available height), selected letter 16 dp/16.8 dp bold with a faint
  right-edge thumb disc: accent in Paper, ink + larger + bolder in Mono.
- No unread dot in version 1. No fake status bar, camera hole or gesture bar is drawn:
  Paper draws edge-to-edge with the real insets, and status/navigation bar icon appearance
  follows the look (dark icons on the two light looks, light icons on the two dark looks).
  Content starts at 100–128 dp from the top, clear of the camera hole, and bottoms clear
  the gesture bar. In landscape cutout/navigation insets shift content and the alphabet
  strip inward.
- Paper grain is a single cached, tiled noise bitmap at ~3–4% alpha drawn once behind
  content (cheap; absent in Mono). B/W modes have no tint or grain.
- Body text contrast (WCAG): 12.51:1 Paper light, 14.58:1 Paper dark, 21:1 B/W; secondary
  text uses 72% ink (≥5.1:1 in all four looks, covered by `ContrastTest`). The dark amber
  accent is 6.79:1. Unselected alphabet letters and faded neighbour rows keep the design's
  lower opacities as non-body scrubber chrome; the selected letter is full opacity (or
  accent).

## Requirements 1–12: how they are met

1. **Home app.** `MainActivity` declares `MAIN` + `HOME` + `DEFAULT` and `MAIN` +
   `LAUNCHER` (singleTask, stateNotNeeded, `enableOnBackInvokedCallback="true"`, so
   predictive back is not disabled). Pressing Home delivers a new home intent →
   `onNewIntent` → `goHome()` clears all-apps, search, menus and panels, including when
   returning from the system settings screen. One activity hosts everything. A
   `BackHandler` is always enabled: Back closes the topmost overlay/picker/options/all-apps
   or search step and on plain home consumes and does nothing.
2. **Home screen.** Weekday + month/day come from `java.time` with the current `Locale`,
   updated at every minute boundary, on `TIME_TICK`, `TIME_CHANGED`, `TIMEZONE_CHANGED`
   (clears the cached default zone), `DATE_CHANGED`, `LOCALE_CHANGED`, and on resume
   (so background/midnight rolls update without restarting the app). Mark is a Compose
   vector path from the design SVG. Favorites are text only, no icons/dividers. No unread
   dot.
3. **Favorites.** First run seeds up to six defaults from installed launcher activities in
   the main profile. Resolution is layered: Android role/default intents and launcher
   categories are resolved on the device first (`LauncherApps.resolveActivity` /
   `PackageManager.resolveActivity` for dialer role/intents and call, SMS default package,
   messaging category + `smsto:`, camera still-image/capture, maps category + `geo:`, music
   category + play-from-search, note create intent), then static package and localized
   label hints as a fallback (`DefaultFavorites`). Zero defaults is valid when nothing
   matches; never shows uninstalled apps, never the launcher itself, never work-profile
   apps. Add/remove/replace/reorder via long-press empty space, or add/remove via any app's
   long-press menu. Max six, no duplicates. Identity is package + activity + user serial.
   Persistence: versioned Base64 line file written atomically (`tmp` + fsync + atomic
   move) to both `files/paper/favorites.v1` and `favorites.v1.bak`. The reader is tolerant:
   wrong-type/empty/truncated-header files are invalid and fall back to the backup then to
   empty/uninitialized (home still opens and defaults can re-seed); malformed or unknown
   entry lines and wrong field types inside a valid file are skipped while readable valid
   entries survive; duplicates are dropped; more than six is capped; files without an
   initialized flag but with readable favorites are preserved as initialized. A full backup
   fallback also happens when a damaged primary lost all readable favorites.
4. **Edge alphabet.** A 52 dp right-edge touch zone starts a scrub; the first touch opens
   all apps and fades the alphabet in (160 ms). Sliding selects letters by vertical
   position with one light `CLOCK_TICK` haptic per letter change (no VIBRATE permission).
   The all-apps list is one continuous sorted grouped list; selecting a letter scrolls to
   that section (previous letter's last row faded above, following letters below); a letter
   with no apps goes to the nearest following section (or the last earlier section if there
   is none after), never a blank screen; the zero-app case shows "No apps found". Releasing
   leaves the all-apps list open and fades the alphabet out. Sorting/grouping uses
   `displayLabel` (blank label → package name): case folded, diacritics stripped, combining
   and precomposed forms equal, Vietnamese Đ/đ → d (plus Ø→o, Ł→l, ß→ss, Æ→ae, Œ→oe);
   accented Latin sorts under its base letter; digits, symbols, emoji and non-Latin names
   go to a `#` group placed first and also added to the strip as `#` when present; duplicate
   labels and two entries of the same package are never dropped and sort deterministically
   by package/activity/user.
5. **Gesture navigation.** See the dedicated section below for the exact working area.
   Vertical scrubs from the right edge do not trigger Back; a 200 dp × 52 dp exclusion
   rectangle guards the bottom of the strip against horizontal jitter; the 52 dp touch zone
   also accepts starts just inside the system back inset; Back on home is consumed; if the
   system cancels a scrub the alphabet hides and the list stays open. Works with 3-button
   navigation (no edge Back gesture there; the strip works full height).
6. **All apps and search.** Swipe up on the home background opens all apps (the date block
   is also an accessible "Open all apps" button). Search is an inline field below the
   compact date; matching ignores case, accents, combining forms and extra whitespace
   (`TextNormalizer`), including digits and emoji. The list is the `LauncherApps` activity
   list for every profile returned by `LauncherApps.getProfiles()` (plus `<queries>`
   `MAIN`/`LAUNCHER`, no `QUERY_ALL_PACKAGES`), excluding Paper's own package only. Work
   apps launch with `LauncherApps.startMainActivity` using their profile's `UserHandle`.
   `LauncherApps.Callback` (including suspend/unsuspend), package add/remove/replace/change
   broadcasts, profile/suspend/external-storage/locale broadcasts and `onResume` refresh the
   list off the main thread, in foreground and background. Callbacks/receivers/observers are
   registered once in the retained ViewModel and unregistered in `onCleared`, so rotation
   does not leak or double-register them.
7. **Long press.** Every favorite row and all-apps row uses `combinedClickable` plus a
   labelled custom "Options for …" action and opens the same quiet bottom panel: **App
   info** (`LauncherApps.startAppDetailsActivity` with the component and user of the app,
   so work apps open the work copy), **Uninstall** (hidden with a caption for system apps;
   for personal and work apps it starts `Intent.ACTION_DELETE` with `package:` URI and
   `Intent.EXTRA_USER` set to the app's profile so the system dialog removes the right
   profile's copy; if the profile is gone it shows a quiet message instead of touching a
   personal copy), and **Add to favorites** / **Remove from favorites** (disabled with
   "(full)" and a quiet message at six).
8. **Styles.** Mono and Paper, default Mono. Both follow `isSystemInDarkTheme()` (four
   looks) and update when the system light/dark setting changes. Long-press empty space on
   home (not the date, mark, favorites or edge strip) opens one panel containing only: the
   Mono/Paper switch (one selectable control group; applies immediately and is persisted
   with `commit()` off the main thread), the favorite editor (up/down reorder, Replace,
   Remove, Add with searchable app picker, unavailable favorites labelled and removable),
   and **Change default home app** (`Settings.ACTION_HOME_SETTINGS` with a fallback to
   `Settings.ACTION_SETTINGS`). No other settings exist.
9. **Look.** Follows `design/README.md` and the PNGs (see Look and layout above).
   Newsreader and Inter are bundled as variable TTFs with their OFL texts in
   `assets/licenses/`. Edge to edge with readable system bar icons in all four looks; real
   insets avoid the camera hole and gesture bar; nothing is faked or drawn over them.
10. **Motion.** All transitions use `tween(160 ms, FastOutSlowInEasing)` with no spring or
    overshoot (home ↔ all-apps crossfade; alphabet fade). The system "Remove animations"
    setting is read from `Settings.Global.ANIMATOR_DURATION_SCALE` and observed with a
    `ContentObserver`; at 0 the duration becomes 0 and changes are instant. Scrub scrolling
    is immediate.
11. **Robustness.** App launch, app info, uninstall start and settings start are all
    wrapped; failures show a quiet in-app message (live region for TalkBack) and refresh
    the list. No package, file or settings query runs on the main thread (favorites/style
    load and save, app list load, presence checks, installer-session check, default hint
    resolution, animation-scale reads all run on `Dispatchers.IO`; favorites writes are
    serialized with a `Mutex`). Home composes immediately and shows saved favorites as soon
    as the small file read completes while the app list loads separately; a 350-entry
    catalogue test exercises sorting/grouping and the list is a `LazyColumn`. Rotation keeps
    state in the ViewModel and cancels in-flight scrubs (`alphabetVisible` is cleared on
    resume), overlays stay usable and closable. At 200% font scaling text sizes scale, rows
    grow and wrap long names instead of truncating, home favorites/all-apps/menus/panels/
    pickers all scroll, the alphabet strip caps its own size to the available height, and
    compact heights reduce top spacing.
12. **Accessibility.** Minimum 48 dp touch targets throughout (favorite rows 50.3 dp,
    all-apps rows 54.9 dp, alphabet touch zone 52 dp wide, search/clear/panel/picker/menu
    actions ≥48 dp). TalkBack can open every app and favorite (rows are buttons with
    "Open …" / "Options for …" labels and a custom "Options for …" action), reach all apps
    without the edge gesture (date button opens all apps; "Open all apps" custom action on
    the home node), open the home options panel via "Home options" custom actions (home
    node and date button), and use long-press actions through `combinedClickable`'s
    long-click action plus the custom options action. The decorative mark is a plain
    Canvas with no semantics (skipped), and the visual alphabet strip is hidden from
    accessibility while the list itself scrolls. Body text contrast is ≥4.5:1 in all looks.

## Edge alphabet and gesture navigation: exact working area

- **Touch area:** the rightmost 52 dp of the screen, full height (shifted left by any
  display-cutout / navigation-bar end inset in landscape). The visible strip is 44.2 dp
  wide inside that zone.
- **System gesture exclusion rectangle:** requested as the rightmost 52 dp × the bottom
  200 dp of the alphabet strip. Android caps vertical gesture exclusion to 200 dp per edge
  (and keeps the bottom portion when a taller rectangle is clamped; AOSP
  `DisplayContent.addToGlobalAndConsumeLimit`). On the 412 × 915.6 dp reference screen that
  is x = 360–412 dp, y = 625.6–825.6 dp — roughly the last seven letters (S–Z on a
  26-letter strip, or R–Z when `#` is shown). This rectangle is the exact area where a
  horizontal edge swipe is guaranteed to go to Paper, not Back.
- **Vertical scrubs:** a vertical slide anywhere in the 52 dp strip does not trigger Back.
  Android's edge-back handler cancels its own gesture as soon as vertical movement wins
  over horizontal movement before its slop is crossed, so it never pilfers the touch; our
  handler consumes the stream and scrubs. Slight horizontal jitter is only protected inside
  the excluded 200 dp rectangle; a start outside it that moves mostly horizontally is taken
  by the system Back gesture.
- **Where Back still works:** the left edge everywhere; the right edge above the excluded
  rectangle (roughly A–R) for horizontal swipes (on home Back is a no-op; in all-apps it
  returns home); and the system Back button in 3-button navigation. Inside the excluded
  200 dp rectangle on the right edge, a horizontal swipe is delivered to Paper and used for
  the scrub (so Back is suppressed there). If the system cancels a scrub (e.g. back
  gesture wins), the gesture's `finally` hides the alphabet and leaves the all-apps list
  open.
- **3-button navigation:** there is no edge Back gesture; the full-height 52 dp strip works
  normally, and Back button presses go through the same `BackHandler` (closes overlays,
  returns from all-apps/search, does nothing on plain home).

## Permissions, package visibility and the uninstall fact-check

The merged manifest requests exactly one permission:

- `android.permission.REQUEST_DELETE_PACKAGES` — protection level **normal** (API 26+).
  It is declared because Uninstall is a listed v1 feature and launches the system
  uninstaller for another package. The system uninstaller rejects callers targeting API 28+
  without it.

Fact-check of the previous note that "uninstall needs no permission": the official
reference for `REQUEST_DELETE_PACKAGES` is protection level normal and states that apps
targeting API 28 (P) or higher **must hold it** to use `Intent.ACTION_UNINSTALL_PACKAGE` or
`PackageInstaller.uninstall(VersionedPackage, IntentSender)`; `ACTION_UNINSTALL_PACKAGE`
documents the same requirement. The `Intent.ACTION_DELETE` reference does not explicitly
list the permission, but declaring this normal permission is required in practice for
targetSdk 36 and is kept. Sources:
<https://developer.android.com/reference/android/Manifest.permission#REQUEST_DELETE_PACKAGES>,
<https://developer.android.com/reference/android/content/Intent#ACTION_UNINSTALL_PACKAGE>,
<https://developer.android.com/reference/android/content/Intent#ACTION_DELETE>.

No `QUERY_ALL_PACKAGES`, notification access, storage, camera, contacts, accessibility
service or INTERNET permission is declared. `<queries>` declares `MAIN`/`LAUNCHER` (so
launcher apps are visible to the package query) and `ACTION_DELETE` with `package:` scheme
(so the system uninstaller resolves). AndroidX Core injects its signature-level
`DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` into library manifests; Paper removes both the
`<permission>` and `<uses-permission>` nodes with manifest-merger `tools:node="remove"`
since Paper does not use `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)`.
The merged manifest also contains `androidx.profileinstaller`'s standard receiver
(protected by `android.permission.DUMP`, exported) and startup provider from Compose's
transitive dependencies; they request no additional permission.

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
  label>|<userSerial>|<0|1 system>` line each. Empty/null files, wrong headers and
  JSON/random content are invalid (home opens with backup or empty/uninitialized data).
  Inside a valid file, unknown lines, malformed favorite lines and malformed initialized
  values are skipped without throwing; readable valid favorites survive; duplicate keys are
  dropped and the list is capped at six. A file with readable favorites but a missing
  initialized flag counts as initialized so defaults never overwrite it.
- **Atomic + dual copy**: writes go to a temp file, `fd.sync()`, then atomic move
  (`Files.move(..., ATOMIC_MOVE)` with fallback) to the primary and again to the backup.
  Reads try primary then backup; recovery from backup (or a cleaned partial primary) heals
  both copies. Storage errors are caught. A valid clean empty primary is preferred over an
  old backup so removed favorites are not resurrected.
- **Uninstall vs update vs disable/suspend/paused profile**: identity is package + activity
  + user serial. If a favorite is not launchable, presence is checked per profile:
  `UserManager.isUserRunning`, `isUserUnlocked` and (for non-main users)
  `isQuietModeEnabled` must pass; query errors, paused/locked profiles and unknown results
  are treated as unavailable (hidden, retained) — never as removal. `installed` but not
  launchable (disabled, updating, suspended) is hidden and retained; `FLAG_SUSPENDED` hides
  favorites while suspended and `onPackagesSuspended/Unsuspended` refresh them. Updates are
  detected by `ACTION_PACKAGE_REMOVED(EXTRA_REPLACING=true)` and by
  `LauncherApps.getAllPackageInstallerSessions()` (any installer session for that
  package+user), so the replacing window never deletes a favorite; `ADDED/REPLACED`
  restores it. A favorite is deleted only when the profile is available and the package is
  really not installed: immediately when a full-removal broadcast named it
  (`ACTION_PACKAGE_FULLY_REMOVED`, or `PACKAGE_REMOVED` with `EXTRA_DATA_REMOVED=true` and
  `EXTRA_REPLACING=false`), otherwise after `MissingFavoritesPolicy` observes it missing
  across a 1.5 s grace period on a second successful reconcile (covers uninstalls that
  happened while the launcher was not running). Disabled apps return via
  `onPackageChanged`; suspended apps via `onPackagesUnsuspended`; paused profiles via
  profile broadcasts and resume.
- **Launch failure**: `LauncherApps.startMainActivity` failures (gone, disabled, paused
  profile, `ActivityNotFoundException`, `SecurityException`, etc.) are caught; a quiet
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
    DefaultFavorites.kt             first-run defaults: resolved hints + static fallback
    FavoriteListOps.kt              add/remove/replace/move/toggle, max six, dedupe
    FavoritesCodec.kt               tolerant versioned Base64 line codec
    FavoritesRepository.kt          primary/backup fallback + healing + safe save
    FavoritesReconciler.kt          visible / hidden (installed/updating) / removed
    MissingFavoritesPolicy.kt       grace + full-removal confirmation policy
    StyleSetting.kt                 Mono/Paper + DateFormatting + Motion
    Contrast.kt                     WCAG contrast helpers
  platform/
    LauncherAppsRepository.kt       LauncherApps profiles/apps, role/intent/category hints,
                                    installer sessions, presence checks, launch/app info
    FileFavoriteStorage.kt          atomic dual-file storage
  ui/
    LauncherViewModel.kt            state, IO coroutines, callbacks/broadcasts, actions
    PaperTheme.kt                   four looks, variable font families, text styles
    PaperApp.kt                     edge-to-edge, system bars, date ticker, back, overlays
    Components.kt                   insets, mark, grain, date header, actions, search, message
    HomeScreen.kt                   home layout, swipe up / long-press empty space
    AllAppsScreen.kt                compact date, search, grouped LazyColumn, scroll-to-letter
    AlphabetOverlay.kt              edge zone, 200 dp exclusion, haptics, fading strip
    Overlays.kt                     context menu, home options panel, favorite picker
```

`app/src/test/java/app/paper/launcher/` contains 84 JUnit tests per variant (see below).
`design/` and `SPEC.md` are unchanged from the base commit.

## Tests

`./gradlew test` runs the same unit tests for debug and release variants (84 tests per
variant, JUnit 4):

- `AppAlphabetTest` (11): normalization incl. combining Éclair and Vietnamese, sorting,
  section grouping/order, exam set (Apple, Éclair precomposed/combining, Đào, Đèn, Äpfel,
  3M, #tag, emoji, Греция, 日本語, blank-label package fallback, two Notes), `#` group,
  stable order across input order, strip letters, nearest-section fallback, 350-app
  catalogue, letter-strip geometry and clamping.
- `AppIdentityTest` (4): same label different packages, same package two launcher entries,
  same package/activity in two users, favorite key identity (package + class + user).
- `AppSearchTest` (9): case-insensitive, accents incl. combining form, `eclair`/`ÉCLAIR`/
  combining, `dao` → Đào, digits, emoji, blank-label package fallback, duplicate Notes,
  empty query, whitespace, no match.
- `DefaultFavoritesTest` (10): Pixel-like defaults, resolved role/intent/category hints
  win over static names, hints beat static matches, never uninstalled, zero matches valid,
  missing categories, localized equivalents, ignores work profile/own package, no
  duplicates, never over six.
- `FavoritesCodecTest` (12): round-trip incl. Unicode/work/system/empty label, empty list,
  missing/blank/wrong-type/truncated-header invalid, truncated files keep earlier readable
  entries, unknown entries skipped, malformed lines skipped, wrong initialized type,
  CRLF, dedupe/cap six, initialized flag.
- `FavoritesRepositoryTest` (12): missing storage, save/load, wrong-type primary fallback
  + heal, truncated primary fallback, partial primary keeps readable favorites, clean
  empty primary not overwritten by old backup, both damaged, missing primary, throwing
  read/write, clamp six, edit sequence persists across repository instances.
- `FavoritesReconcilerTest` (8) + `FavoriteListOpsTest` (4) +
  `MissingFavoritesPolicyTest` (5): available refresh, uninstalled removal, temporarily
  unavailable hidden, updating hidden/restored, updating wins over not-installed, suspended
  hidden and restored, work serial matching; list add/remove/replace/reorder/toggle/max;
  missing-policy grace + second observation, full-removal broadcast immediate, reappearance
  resets timer, multiple keys, reset.
- `DateFormattingTest` (4), `StyleSettingTest` (1), `MotionTest` (1), `ContrastTest` (3).

## Not verified without a device

Per the assignment, no emulator/device was started, stopped or connected during this build.
The following are covered by code review, unit tests and lint only and should be checked on
the Pixel 7 in the later device step:

- Real rendering of the four looks against the design PNGs (font optical sizing,
  variable-weight appearance, letter placement, spacing and Paper grain visibility).
- Gesture navigation behaviour and the exact behaviour of the 200 dp exclusion rectangle
  (AOSP exempts home-activity windows from the 200 dp clamp, while we request only the
  deterministic 200 dp region), vertical scrub feel, and the 3-button layout.
- Actual haptic tick feel (`CLOCK_TICK`), TalkBack traversal/focus/actions, 200% font
  scaling, rotation, small-screen and landscape/multi-window layouts, cutout insets.
- Live package install/remove/update/disable/suspend broadcasts, paused work profile,
  work-profile launch and app info, and the `ACTION_DELETE` + `EXTRA_USER` system dialog on
  the real/emulated work profile.
- Real process death/reboot/app-update persistence of favorites and style, the 1.5 s
  removal confirmation timing, and date rollover at midnight/time-zone/locale change.
- Whether every OEM exposes `FLAG_SUSPENDED` and role/intent/category defaults exactly like
  AOSP/Pixel.

## Optional ideas (not built in v1)

- Monochrome themed-icon polish, a user-drawn custom mark editor, an "all apps" swipe-up
  affordance hint on first run, and user-selectable alphabet strip widths for very small
  screens.
