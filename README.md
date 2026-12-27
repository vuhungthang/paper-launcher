# Paper Launcher, version 1.1

A calm, original Android home screen for daily use on a Pixel 7. Personal, offline, no
INTERNET permission, no analytics, no network use. This is the **Quiet** design from
`design/` (printed-page feel, no icons, no dividers): two styles, **Mono** (pure black and
white) and **Paper** (warm), each following the system light/dark setting — four looks in
total. Default style is Mono.

Application id `app.paper.launcher`, label "Paper". Kotlin + Jetpack Compose, one `:app`
module, minSdk 31, compileSdk/targetSdk 36, JVM 17. Version 1.1 (`versionCode` 2).

## Build, test, lint

Prerequisites:

- `JAVA_HOME` pointing at JDK 21 (the app compiles to JVM 17 bytecode).
- `ANDROID_HOME` pointing at an Android SDK with platform 36 and build-tools 36.0.0.
- No secrets, no `local.properties`, no machine-specific `gradle.properties`.

```bash
export ANDROID_HOME="<path to Android SDK>"
export JAVA_HOME="<path to JDK 21>"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew --no-daemon --max-workers=2 -Ppaper.allowUnsignedRelease=true assembleDebug assembleRelease test lint
```

The `-Ppaper.allowUnsignedRelease=true` opt-in is required only for the release APK when
no signing source is configured; `assembleDebug`, `test` and `lint` run without it.
Release builds enable R8 (`isMinifyEnabled = true`) and resource shrinking
(`isShrinkResources = true`); debug builds are unchanged. `app/proguard-rules.pro` keeps
only rules proven necessary (currently none beyond AndroidX/Kotlin consumer rules and the
manifest-generated activity keeps); the bundled fonts and `assets/licenses/` survive
shrinking.

### Release signing (external file only)

Release signing is read only when a **properties file outside the repository** is named by
either the Gradle property `paperSigningProperties` or the environment variable
`PAPER_SIGNING_PROPERTIES`:

```properties
# outside the repo, e.g. ~/.config/paper/signing.properties
storeFile=/absolute/or/relative/to/this/file/paper-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

A relative `storeFile` is resolved from the properties file's directory; a relative
properties-file path is resolved from the repository root (so it works from any working
directory). With a signing source set, release packaging signs the APK; when **neither**
`paperSigningProperties` nor `PAPER_SIGNING_PROPERTIES` is set, release packaging
(`packageRelease`/`bundleRelease`/`packageReleaseBundle`/`assembleRelease`) fails with a
clear message unless the explicit opt-in `-Ppaper.allowUnsignedRelease=true` is passed,
in which case it produces `app/build/outputs/apk/release/app-release-unsigned.apk` — never
a debug-signed release. `assembleDebug`, `test` and `lint` keep working without any
signing property. If a source is set but the properties file is missing, a required field
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) is missing, or the keystore
(`storeFile`) is missing, release packaging fails with a clear message naming the missing
item and never printing a value. Both the properties file and the resolved canonical
`storeFile` (symlinks included) must be outside the repository, and on POSIX file systems
both must be owner-only read/write: group- or other-readable/writable files fail with a
clear message (never printing values). `test` and `lint` still configure and run. Put
signing files and keystores outside the repository and never commit them; `.gitignore`
covers `*.jks`, `*.keystore`, `*.p12`, `*.pfx`, `*.bks`, `*.jceks`, `*.pem`, `*.key`,
`keystore.properties` and `signing.properties`.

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

`.gitignore` excludes `.commandcode/`, `.kotlin/`, build output, `.gradle/`,
`local.properties`, keystores and secrets; none of those are committed.

## Install

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug APK is built at `app/build/outputs/apk/debug/app-debug.apk`.

## Set as the home app

1. Open **Paper** once from the app drawer (it registers both `HOME` and `LAUNCHER`).
2. Long-press empty space on the home screen (or anywhere on the home header, including
   the default Full date) to open the options panel.
3. The default-launcher state is tri-state (`UNKNOWN`, `DEFAULT`, `NOT_DEFAULT`).
   **Set as default launcher** appears only when the state is confirmed `NOT_DEFAULT`;
   an initial unknown state or a failed `RoleManager` query keeps the last confirmed
   value and hides the row until confirmed. Queries go through one ordered gate
   (`OrderedQueryGate`), so an older answer cannot replace a newer one. When confirmed
   not default, **Set as default launcher** appears near the
   top above **Style**. One tap opens Android's own role dialog (`RoleManager`, `ROLE_HOME`);
   after granting, the row disappears. Cancelling the dialog (Back or outside tap) never
   opens settings by itself: the first row still requests the dialog, and a cancelled
   result while Paper is still not default shows one quiet extra row directly below it,
   **Choose in Home settings** (`ACTION_HOME_SETTINGS`, then App details for Paper
   (`ACTION_APPLICATION_DETAILS_SETTINGS`, `package:app.paper.launcher`), then the quiet
   "Couldn't open settings" message). Each settings intent is resolved first and started
   explicitly only when the resolved activity belongs to a system app; otherwise it falls
   through the same chain (narrow `<queries>` entries cover both actions, no new
   permission). That hint state is saved in the existing prefs and
   survives rotation/recreation, clearing when Paper becomes the default (no hidden
   `shouldShowRequestRoleRationale` is used and no `NEW_TASK` flag is put on the role
   intent, which would lose the activity result). If the role is unavailable or the role
   intent cannot launch, Paper still falls back automatically through Home settings → App
   details → quiet message.
4. A quiet bottom row, **Change default home app**, still opens the system home settings
   (with the same fallback chain). (Or use **Settings → Apps → Default apps → Home app**.)
5. Choose **Paper**.

## Get the old home screen back (if something goes wrong)

Paper is a normal home app; the system launcher is never disabled.

- From inside Paper: long-press empty space → **Change default home app** → pick the old
  launcher.
- From Android Settings: **Settings → Apps → Default apps → Home app** → pick the old
  launcher. If you can't reach Settings from the home screen, open the notification shade,
  tap the Settings gear, or open the recent apps screen and open Settings there.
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
  date 35.1 dp home (29.0 dp in compact heights under 600 dp, matching all-apps' compact
  date), line-height 1.14 applied as an untrimmed fixed line box (so the 105 px home line
  pitch and the mark below it match the design PNG), tracking −0.01 em; date top 128.2 dp
  (home) / 100.7 dp (all-apps); handwritten mark 42.7 × 16.8 dp, 19.8 dp under the date.
  Design values are encoded as sp at font scale 1 (they scale with the system font size
  per accessibility).
- Lighter weights in dark looks: date 450 light / 400 dark; app names 500 Paper-light and
  Mono-white, 450 Paper-dark, 400 Mono-black; tracking −0.01 em on light looks and
  +0.002 em on dark / B/W-black looks.
- Home favorites: text-only Inter 20.6 dp, 50.3 dp minimum row height, visible up to six,
  bottom anchored in the thumb zone. On the 412 × 915.6 dp reference screen with a 24 dp
  bottom inset, six rows start at `915.6 − 24 − 28 − 6×50.3 = 561.8 dp` (`HomeMetrics`,
  covered by `HomeMetricsTest`); the edge-to-edge root counts the bottom inset exactly once.
  The favorites column only enables vertical scrolling when its content actually overflows
  (e.g. 200% font or 320 dp width); otherwise vertical swipes anywhere on the home
  background reach the swipe-up detector and open all apps. When overflowing, the bottom
  system inset is reserved outside the scroll viewport (clear of the gesture bar) and an
  8 dp outer gap clips scrolled rows below the handwritten mark; when everything fits, that
  inner bottom inset stays inside the viewport and the normal portrait layout does not move.
  Compact heights use the smaller date (3 dp tighter top padding), 48 dp minimum rows and a
  measured viewport (`HomeCompactLayout`) that ends on a whole row for standard rows, never
  cutting a row at rest; if less than one row of space is left the viewport stays positive
  instead of collapsing to zero. Scrolling and the quiet bottom `DstIn` fade decision come
  from the measured content and viewport, so wrapped long names and 200% font rows remain
  reachable; app names keep wrapping (the spec requires long names and 200% font not to
  break or hide anything essential). Compact rows keep the last text clear of the gesture
  bar and the viewport top at least 8 dp below the handwritten mark.
- All-apps: compact date, quiet inline search, list rows 54.9 dp minimum / Inter 21.4 dp,
  list starts ~289.8 dp from the top on the reference screen plus 10 dp search-to-list gap
  on spacious heights; short heights use a pure `ListLayoutPolicy` that keeps the search
  field composed, visible and focused and gives up space in order: date header/title, gaps
  and section headers, fades, then allows a partial result row. The picker title stays on
  one line with an ellipsis (matching the one-line header plan) while its full text remains
  the accessibility description; when that title row collapses, a compact Cancel action
  stays next to the still-composed search field. This covers landscape with
  a 200 dp+ keyboard and 320 × 457 dp at 200% font; tiny heights scale or drop fades instead
  of drawing a transparent list, and no keyboard-height sweep removes search or alternates
  between states. The top/bottom fades are an offscreen `DstIn` alpha mask on the list content only,
  so the paper grain runs through unbroken (no solid band); the bottom fade reaches zero at
  the gesture-bar top inset, so rows are fully faded before the bar while the end-of-list
  bottom padding keeps the last row above it. Selecting a section leaves the previous row
  peeking 38 dp as a legible neighbour with a softer top fade (26 dp while an app row is
  partially scrolled at the top, as in p7). Alphabet strip 44.2 dp wide, top 90 dp,
  height 735.6 dp on the reference screen, letters 11.4 dp (computed size/centers shrink to
  fit every supported height, including landscape and 320 × 457 dp), selected letter
  16 dp/16.8 dp bold with a faint right-edge thumb disc: accent in Paper, ink + larger +
  bolder in Mono.
- No unread dot in version 1. No fake status bar, camera hole or gesture bar is drawn:
  Paper draws edge-to-edge with the real insets, and status/navigation bar icon appearance
  follows the look (dark icons on the two light looks, light icons on the two dark looks).
  Content starts at 100–128 dp from the top, clear of the camera hole, and bottoms clear
  the gesture bar. In landscape cutout/navigation insets shift content and the alphabet
  strip inward.
- Paper grain is a single cached, tiled opaque neutral-gray noise bitmap drawn at ~2.35%
  paint alpha, calibrated to the design paper statistics (Paper light median `#EEEBE4`,
  mean/std within 1 level / 0.3 std; Paper dark matches its mean and std). The same
  root-anchored grain layer is used by home, all-apps, options panel, picker and the
  context-menu sheet (the sheet's draw is offset to its root position so the pattern lines
  up with no seam). Absent in Mono: backgrounds stay exactly `#FFFFFF` / `#000000`.
- Body text contrast (WCAG): 12.51:1 Paper light, 14.58:1 Paper dark, 21:1 B/W; secondary
  text uses 72% ink: 5.42:1 Paper light, 8.01:1 Paper dark, 9.29:1 Mono white, 10.59:1
  Mono black (covered by `ContrastTest`). The dark amber
  accent is 6.79:1. Unselected alphabet letters and faded neighbour rows keep the design's
  lower opacities as non-body scrubber chrome; the selected letter is full opacity (or
  accent).
- App labels and saved labels are cleaned with `LabelSanitizer`: line breaks, tabs, control
  characters, bidi overrides/isolates and format controls other than U+200C/U+200D, zero-
  width characters such as U+200B, and lone surrogates are removed or turned into single
  spaces. U+200D (ZWJ) and U+200C (ZWNJ) are kept so joined emoji and cursive scripts stay
  intact, harmless combining and variation marks are kept, whitespace is collapsed, labels
  are capped at 100 code points without splitting a surrogate pair, and a blank result
  falls back to the package name. Emoji, CJK and accented letters are preserved.

## Requirements 1–12: how they are met

1. **Home app.** `MainActivity` declares `MAIN` + `HOME` + `DEFAULT` and `MAIN` +
   `LAUNCHER` (singleTask, stateNotNeeded, `enableOnBackInvokedCallback="true"`, so
   predictive back is not disabled). Pressing Home delivers a new home intent →
   `onNewIntent` → `goHome()` clears all-apps, search, menus and panels, including when
   returning from the system settings screen. One activity hosts everything. A
   `BackHandler` is always enabled: Back closes the topmost overlay/picker/options/all-apps
   or search step and on plain home consumes and does nothing.
2. **Home screen.** The default header (clock **None**, calendar **Full date**) is
   pixel-identical to version 1 in English (US): weekday + month/day from `java.time`
   with the current `Locale`, the handwritten mark, and the same spacing. Full date uses
   the platform best pattern for the `MMMMd` skeleton (`DateFormat.getBestDateTimePattern`
   via `DatePatternProvider`), so en-US stays "December 27" (same two lines and TalkBack
   text), en-GB reads "27 December" and vi-VN reads "27 tháng 12". Locale decimal digits
   (`DecimalStyle.of(locale)`) apply to visible times, dates and day numbers (for example
   ar-EG, fa-IR and th-TH-u-nu-thai Arabic-Indic/Persian/Thai digits), including the fixed
   Digital reserve samples that cover every locale digit and are measured with the same
   formatted text; Latin-digit locales are unchanged. Two saved settings below Style
   add header choices: **CLOCK** — None (default), Digital (serif Newsreader numerals,
   follows the system 12/24-hour setting via `DateFormat.is24HourFormat`, skeleton `Hm`
   / `hm` with all unquoted day-period markers `a`/`b`/`B` and adjoining spaces stripped
   before formatting, with no hardcoded fallback pattern), Words (time in English words),
   Analog (a small 52 dp thin-line Canvas face in ink: 1.1 dp round-capped ring,
   antialiased 1.5 dp round-capped hands at 55% hour / 80% minute radius, no
   numerals; 16 dp gap to the calendar line below); **CALENDAR** —
   Full date (default, existing code), Short date (one line from
   `DateFormat.getBestDateTimePattern(locale, "EEEMMMd")`), Week (locale first day, row of
   seven narrow weekday names + day numbers with today marked), Month (locale first day and
   month/weekday names, 4–6 week grid with today marked). Week and Month cell content is
   start-aligned (mirrored for RTL) in all columns with tabular-figure numerals so the
   first column lines up with the clock/month-name/favorites text margin; non-today days
   and all weekday letters are regular 400 weight in the existing 72% secondary ink, while
   today stays full ink, 600 weight, with an underline 2 dp below the numeral; month rows
   reserve the underline slot plus 2 dp vertical padding each side for a little more row
   height. Any clock combines with any
   calendar using the existing Inter/Newsreader fonts, ink/accent colours and spacing:
   no cards, borders, icons, new colours, calendar events, `READ_CALENDAR` or permissions.
   **LETTERING** adds Print (default), Patrick, Dancing, Caveat and Reenie to the home
   header only; each Options label is drawn in its own font so the list previews it.
   Lettering applies to Digital/Words clocks, all four calendars, weekday letters and day
   numbers in all 16 clock/calendar combinations and all four looks; app names, search,
   menus, other options text and the All-apps header stay Print. Print keeps the original
   pixels. Real TTF cmap coverage decides per locale: if the chosen font lacks any letter
   or digit in the locale's weekday/month names or digits, the whole header uses Patrick
   Hand when it covers them, otherwise Print (for example Vietnamese weekdays fall from
   Caveat/Reenie to Patrick, while Arabic text/Arabic-Indic digits fall to Print); never
   mixes fonts in one header. Sizes come from real glyph ink bounds per role: digits scale to
   a 0.735em ink height (Digital clock 25.8 dp, Week day numbers 11.76 dp, Month day
   numbers 9.92 dp at normal size); month names target 16.66 (Patrick), 18.0 (Dancing),
   18.5 (Caveat), 16.28 dp (Reenie); weekday initials target 7.64/8.30 dp at the Month/Week
   label sizes; Reenie's word scale is raised for Words clock/date words (Words sample
   25.99 dp) while its month title stays unchanged, and Reenie secondary calendar ink uses
   alpha 0.86 instead of 0.72. Day numbers stay on one line, fit the cell, and all shrink
   together via a measured fit factor with clearance for the pen circle and neighbours;
   the factor is applied to rendered pixels and converted back through the active density
   (including non-linear large-text font scaling) for both handwriting and Print. Week
   neighbour clearance uses the day-number labels (dayLabel), with the same RTL reversal.
   The today circle keeps the hand-drawn cubic shape but extends its Bezier handles to
   about 0.62-0.68 so it is slightly squarer; a pure 64-point sample of the inner stroke
   edge is checked against the ink box with corners cut by 15%. If the ink is not enclosed,
   radii grow in small steps while there is room to neighbours/edges, or the shared
   day-number factor shrinks in 0.98 steps; this search runs once per cached header
   measurement and only the final radii are drawn. Print day numbers use the same shared
   fit factor only when a two-digit label no longer
   fits its cell (measured with Inter tabular digits): at 411 dp/100% the factor is exactly
   1 and Print drawing is unchanged, while at 320 dp/200% Print Week/Month day numbers
   shrink together to fit their cells. Week/Month today uses a fixed irregular pen-circle path sized from the day's measured ink
   bounds with 3.5 dp side / 2.75 dp vertical gaps and 1.0 dp stroke, centred on the ink and
   shrinking the gaps symmetrically (never crossing the digits) when space is tight; Print
   keeps its underline. Handwritten Full date line boxes give 46 dp baseline spacing (38 dp
   compact); Month day rows give 29.5 dp (28 dp compact). Analog uses fixed 1.0 dp uneven
   pen strokes for face, 12 ticks and hands; handwritten squiggle is 1.1 dp at 0.75 alpha.
   Shapes are deterministic, one ink colour from the look, with no extra texture/animation.
   Lettering is stored under `lettering` with unknown/corrupt values falling back to Print;
   all handwritten Font definitions explicitly use `FontLoadingStrategy.Blocking`
   (confirmed the default); only the chosen font loads at start, and the other four load
   once shortly after the first home frame, sequentially on a low-priority IO thread into
   the Compose resolver cache that Blocking then reads, so opening Options does no font
   loading on the main thread. Options Lettering labels use 14 dp
   gaps and wrap as 3 + 2 (Reenie grouped with Caveat) when all five do not fit one line;
   touch targets remain 48 dp. Today is marked by weight 600 plus a small accent underline
   (Print), never colour alone. Words is
   English-only (`locale.language == "en"`); other locales fall back to Digital. Exact
   Words rule: `00:00` = "midnight", `12:00` = "noon"; at minute 0 = "<hour> o'clock";
   15 = "quarter past <hour>"; 30 = "half past <hour>"; 45 = "quarter to <next hour>";
   1–29 = "<n> past <hour>" (number words 1–29, hyphenated 21–29); 31–59 = "<60−minute> to
   <next hour>"; hours wrap 12 → 1 (e.g. 9:40 = "twenty to ten", 9:59 = "one to ten").
   Header heights are measured with Compose `TextMeasurer` at the real width/font scale and
   combined with fixed spacing constants; `HomeCompactLayout.requiredFavoritesHeightDp`
   gives the compact/normal space favorites need and includes the measured empty-favorites
   hint height when there are no favorites, while `minimumFavoritesHeightDp` reserves at
   least one full scrollable favorite row and `headerSelectionMinimumFavoritesHeightDp`
   uses the measured empty-favorites hint height for the second selection pass when there
   are no favorites (so the hint is not cut off at 320 × 457 dp/200%). Header selection prefers the first candidate
   fitting the full favorites height, then one fitting that minimum reserve, then the final
   compact fallback (`NONE` + Short date), so favorites stay reachable (including 320 dp
   high compact landscape at 100% and 200% text for every lettering). The version 1.0
   default (`NONE` + Full, Print) keeps its unchanged default path and still fits at 320 dp
   compact at both 100% and 200%. Otherwise the header falls back in the defined order
   Month → Week → Short date, then Analog/Words → Digital (e.g. Month + Analog → Week +
   Analog → Short + Analog → Short + Digital). Week/Month grids are built only when a
   candidate can show them, and the 24 formatted Digital reserve times are cached per
   locale tag/hour format/pattern provider (`HeaderFormatting.digitalReserveTimes`) in a
   small 8-entry LRU cache.
   Both Words (widest wording) and Digital (fixed sample list covering all hours
   and digits) reserve their measured maximum height, so the header never jumps per minute.
   With a search active, a refresh reuses the grouping already computed off the main thread
   while the current query still matches it (only a changed query or blank state rebuilds),
   and no stale rows or empty frames appear. Keystroke filtering of precomputed keys stays
   synchronous after a standalone warmed JVM benchmark of the compiled code at 350 and 1000
   apps (typical subset/prefix and worst all-match/long-miss, search and picker, median and
   worst) stayed well under 2 ms at 1000 apps (worst ~0.38 ms, medians <=0.04 ms), so no
   coroutine row path was added.
   Time updates exactly at minute boundaries only while the activity is resumed,
   home is visible (not all-apps/options/picker) and a clock is shown
   (`TimeScheduling.millisUntilNextMinute`); otherwise a looping next-midnight wait runs
   only while resumed. Both waits round up to the next millisecond, add a 10 ms margin and
   re-arm in a loop after each wake; the 12/24-hour setting is re-read on every resume — no
   background work, seconds, polling loop or wake locks. Time,
   date, time-zone and locale broadcasts, a `Settings.System.TIME_12_24` observer, and
   resume react immediately. With the default header, home is not recomposed for time or
   format changes (stable home-only header params; format state is not read while default).
   Each header choice is one accessible button node with one
   combined time + date description (grid cells are cleared from semantics; no live region
   and no per-minute announcement; 12-hour TalkBack time includes AM/PM while the visible
   clock omits it), and keeps the existing tap/all-apps action plus, on home, the long-click
   "Options" action; the All-apps header keeps only its tap back to favorites. Choices use
   the existing `paper` SharedPreferences store (keys `clock`, `calendar` and `lettering`);
   missing/unknown stored values fall back to None/Full date/Print and existing installs
   keep the defaults. Style, clock, calendar and lettering preference writes share one
   serialized writer (ordered commits), and startup values never overwrite a choice the
   user already made before startup completed. The all-apps header keeps its existing look and pixels; its
   date header is now a button with the action label "Back to favorites" that returns home
   through the same `goHome()` path and 160 ms crossfade as Back (search text cleared,
   list position reset, keyboard closed), guarded against fast repeated taps. Mark is a
   Compose vector path from the design SVG. Favorites are text only, no icons/dividers. No
   unread dot.
3. **Favorites.** First run seeds up to six defaults from installed launcher activities in
   the main profile. Resolution is layered: Android role/default intents and launcher
   categories are resolved on the device first (`LauncherApps.resolveActivity` /
   `PackageManager.resolveActivity` for dialer role/intents and call, SMS default package,
   messaging category + `smsto:`, camera still-image/capture, maps category + `geo:`, music
   category + play-from-search, note create intent), then static package and localized
   label hints as a fallback (`DefaultFavorites`). Zero defaults is valid when nothing
   matches; never shows uninstalled apps, never the launcher itself, never work-profile
   apps. Identity is package + activity + user serial. **Visible limit is six**; the saved
   list holds at most **twelve** entries (six visible plus remembered hidden entries).
   Hidden entries (missing from a query, unavailable, updating, suspended, paused profile,
   or overflow beyond six) do not count toward the six visible, do not leave a gap, do not
   block adding another favorite, and stay in their stored position so they return to
   their place when the app returns. When adding would exceed the stored bound, the oldest
   hidden entries are pruned — never a visible one. **A saved favorite is never deleted
   because it is missing from a query**, at any time, including cold start. Deletion
   happens only when the user edits it out (remove/replace/toggle off) or on a definite
   full-removal signal for that package and that user: `ACTION_PACKAGE_FULLY_REMOVED`, or
   `ACTION_PACKAGE_REMOVED` with `EXTRA_DATA_REMOVED=true` and `EXTRA_REPLACING=false`,
   matched to the package and to the user id carried in the platform int extra
   `EXTRA_USER_HANDLE` (`"android.intent.extra.user_handle"`). An app removed while the
   launcher was not running may stay saved but hidden (allowed). Persistence: versioned
   Base64 line file written atomically (`tmp` + fsync + atomic move) to both
   `files/paper/favorites.v1` and `favorites.v1.bak`. The reader is tolerant: wrong-type /
   empty / truncated-header files are invalid and fall back to the backup then to
   empty/uninitialized (home still opens and defaults can re-seed); malformed or unknown
   entry lines and wrong field types inside a valid file are skipped while readable valid
   entries survive; duplicates are dropped; the list is capped at twelve; negative user
   ids are rejected and skipped. Component package/activity identifiers stay verbatim in
   both directions (so long class names keep matching across restarts), are limited to
   1024 code points, and malformed/oversized/non-UTF-8 entries are rejected rather than
   truncated; only the display label is sanitized/capped on encode and decode; files
   without an initialized flag but with readable favorites count as initialized.
4. **Edge alphabet.** A right-edge strip touch area (52 dp wide × the strip's vertical
   bounds, inset by cutout/navigation end insets) starts a scrub; the first touch opens all
   apps and fades the alphabet in (160 ms). Sliding selects letters by vertical position
   through `EdgeScrubController`: one light `CLOCK_TICK` haptic per letter change (no
   VIBRATE permission), down/move/up handled in the real pointer loop, and a cancelled
   pointer (system Back gesture, rotation, dialog) ends the scrub with no letter change or
   haptic, leaving the next scrub working. Leaving All apps by any route (for example a
   second finger tapping the date header, Back, or a Home intent) immediately cancels the
   in-flight scrub pointer input instead of waiting for the first finger to lift; letter
   selection is rejected once All apps is left, no haptic fires and no scroll request is
   left behind for the next opening. The strip places every letter at a computed
   center and shrinks base/selected sizes and spacing to the measured height, so all
   letters (including `#`) stay visible in landscape and short 320 × 457 dp screens; the
   same centers drive touch mapping. The all-apps list is one continuous sorted grouped
   list; selecting a letter leaves the previous row peeking 38 dp under the top fade as a
   legible, slightly softer faded neighbour (26 dp top fade when an app row sits partially
   at the top, as in p7), and the top/bottom fades mask only list content with `DstIn` so
   the grain remains unbroken and content fades completely before the gesture bar, with
   the last row resting fully above the bar at the end; a letter with no apps goes to the
   nearest following section (or the last earlier
   section if there is none after), never a blank screen; the zero-app case shows "No apps
   found". Releasing leaves the all-apps list open and fades the alphabet out. Sorting/grouping uses `displayLabel` (cleaned label, blank →
   package name): case folded, diacritics stripped, combining and precomposed forms equal,
   Vietnamese Đ/đ → d (plus Ø→o, Ł→l, ß→ss, Æ→ae, Œ→oe); accented Latin sorts under its
   base letter; digits, symbols, emoji and non-Latin names go to a `#` group placed first
   and also added to the strip as `#` when present; duplicate labels and two entries of
   the same package are never dropped and sort deterministically by package/activity/user.
   The strip does not overlap favourite or date hit areas: home content ends 60 dp before
   the right end inset (8 dp clear of the 52 dp touch strip) and all-apps content ends
   64 dp before it, so long favourite names never lose taps to the strip.
5. **Gesture navigation.** See the dedicated section below for the exact working area.
   Vertical scrubs from the right edge do not trigger Back: the full strip touch area
   (52 dp × the strip's vertical bounds) is requested as the gesture exclusion rectangle,
   because Android's 200 dp vertical cap does not apply to home activity windows. If a
   system does apply the cap (when Paper is not the home window or on an OEM build), the
   bottom 200 dp is what remains. The strip also accepts starts just inside the system
   back inset; Back on home is consumed; a cancelled scrub leaves the all-apps list open.
   Works with 3-button navigation (no edge Back gesture there; the full strip works).
6. **All apps and search.** Swipe up anywhere on the home background opens all apps (the
   favorites column only consumes vertical drags when its content overflows; the date
   block is also an accessible "Open all apps" button). Search is an inline field below the
   compact date; matching ignores case, accents, combining forms and extra whitespace
   (`TextNormalizer`), including digits and emoji. The list is the `LauncherApps` activity
   list for every profile returned by `LauncherApps.getProfiles()` (plus `<queries>`
   `MAIN`/`LAUNCHER`, no `QUERY_ALL_PACKAGES`), excluding Paper's own package only. Work
   apps launch with `LauncherApps.startMainActivity` using their profile's `UserHandle`.
   `LauncherApps.Callback` (including suspend/unsuspend), package add/remove/replace/change
   broadcasts, profile/suspend/external-storage/locale broadcasts and `onResume` refresh the
   list off the main thread, in foreground and background. In all apps, tapping the
   whole date header (both weekday and date lines, full width clear of the A–Z strip,
   66 dp compact height at normal font scale so at least 48 dp) returns to the home
   favorites screen through the same `vm.goHome()` path and 160 ms crossfade as Back:
   search text clears, list position/scroll request resets, overlays close, and the search
   field leaves composition/closes the keyboard (header tap also clears focus immediately);
   it uses the same no-ripple press feedback as the home header. TalkBack sees one button
   with the date description and "Back to favorites" action label; the home header keeps
   "Open all apps". `HeaderTapGuard` ignores recognized header taps for 350 ms after a
   header navigation so rapid repeated taps cannot bounce between screens or reopen
   all-apps by accident; touch taps are timed by the pointer-down `uptimeMillis` (captured
   by a shared header pointer handler that consumes the down before clickable), so a slow
   transition callback cannot make a quick second tap look old, while TalkBack/keyboard
   taps keep using current `SystemClock.uptimeMillis()` and are never blocked longer than
   before; a second finger on the header cancels the gesture, and release must still be
   inside bounds, unconsumed, not long-pressed and within touch slop before it counts as
   a tap; bounds are read from the current header size at release, so taps on the lower
   part still work after the header grows (other paths such as Back/swipe keep their
   behaviour, and `beginAlphabet` clears
   the timestamp when it changes screen); scrolling,
   scrubbing and swipes starting on the header are unchanged. Callbacks/receivers/observers
   are registered once in the retained ViewModel and unregistered in `onCleared`; there are
   no extra threads, so recreation does not leak or double-register them. Refresh requests
   coalesce in one queue: events arriving during a load trigger another load after it (never
   dropped). `onResume` uses locale/profile/quiet state and `PackageManager.getChangedPackages`
   as a fast *changed* signal; because that sequence covers only the main user and does not
   prove suspend state, it is never treated as proof that nothing changed. When it reports
   no change, a full check runs in the background about 1.5 s after resume (cancelled on
   pause): every resume when another profile exists, otherwise at most once every 10 minutes
   using `elapsedRealtime`; a full load also refreshes the sequence baseline (covering
   reboot/sequence reset), and equal entries publish nothing. Process start always does a
   full load (covering process death). The initial load and first resume do not start
   duplicate loads. App entries normalize search keys, sort order and full grouping off the
   main thread at load time; all-apps query changes filter/group synchronously from those
   precomputed keys (no stale rows, no scroll request consumed against old sections, and a
   live valid letter selection is never overwritten). The picker filters synchronously from
   precomputed keys with no empty first frame or previous-query rows. Visible favorites
   reconcile synchronously from the keyed map after every edit (remove-then-add at once sees
   the updated six limit), and a load during a user edit merges refreshed labels by key into
   the current favorites, persisting only real changes and never dropping the edit. Picker
   candidates recompute through `AppSearch.pickerCandidates(apps, favorites, …)` after
   recovery and first-run default seeding as well as normal edits. A failed app load keeps
   the old rows and `appsLoaded` state, leaves the request pending via `RefreshQueue.release`,
   and retries up to `AppLoadRetryPolicy.MAX_ATTEMPTS` (3) with 250/500 ms delay only while
   the activity is resumed; while never loaded successfully and resumed it then retries
   every 5 seconds for the first 12 tries (`MAX_SLOW_RETRIES`), then once per minute
   (`CONTINUOUS_RETRY_DELAY_MS`), and again on the next resume or
   package event, while requests that arrived during a failed batch are still processed.
   Pausing stops the slow loop.
   Before the first successful load All apps and the picker show "Loading apps…" instead of
   "No apps found"/"No more apps to add".
7. **Long press.** Every favorite row and all-apps row uses `combinedClickable` plus a
   labelled custom "Options for …" action and opens the same quiet bottom panel: **App
   info** (`LauncherApps.startAppDetailsActivity` with the component and user of the app,
   so work apps open the work copy), **Uninstall** (only offered once the app list confirms
   whether the app is a system app; hidden with a caption for system apps; for personal and
   work apps it starts `Intent.ACTION_DELETE` with `package:` URI and `Intent.EXTRA_USER`
   set to the app's profile so the system dialog removes the right profile's copy; if the
   profile is gone it shows a quiet message instead of touching a personal copy), and
   **Add to favorites** / **Remove from favorites** (disabled with "(full)" and a quiet
   message when six favorites are visible). Opening an app menu from all-apps search clears
   the search field's focus and hides the keyboard immediately while keeping the typed
   query and filtered results intact (closing the menu returns to the same list without
   reopening the keyboard); TalkBack's long-click action shares that path. The context
   menu also respects IME insets (`imePadding` with the keyboard-aware bottom inset
   helper) as a safety net if a keyboard is still showing, so every row stays visible and
   tappable; Back still closes the menu before search/all-apps. The favorite picker
   already uses IME padding and closes onto the options panel when a row is chosen;
   the replace flow closes the picker/disposes its search field, and Uninstall starts
   from a context menu whose keyboard was already cleared.
8. **Styles.** Mono and Paper, default Mono. Both follow `isSystemInDarkTheme()` (four
   looks) and update when the system light/dark setting changes. Long-press empty space on
   home or anywhere on the home header (every clock and calendar kind, including the
   default Full date; not favorites or the right-edge strip) opens one panel containing: when
   Paper is not default, **Set as default launcher** near the top above Style (role dialog
   via `RoleManager` with the settings fallbacks described above; absent when default);
   the Mono/Paper switch (one selectable control group; applies immediately and is
   persisted with `commit()` off the main thread; waiting setting changes coalesce to the
   latest value per key in one background write, with `commit()` result checked and retried
   up to three times on IO); three quiet option rows below Style for
   **CLOCK** (None / Digital / Words / Analog), **CALENDAR** (visible labels Full /
   Short / Week / Month so the row fits on one line on a 411 dp phone, with TalkBack
   descriptions Full date / Short date / Week / Month) and **LETTERING** (Print / Patrick /
   Dancing / Caveat / Reenie, each label drawn in its own font), in the same quiet
   selected/unselected text style as Mono/Paper and
   persisted through the same preference store; the favorite editor (up/down reorder,
   Replace, Remove, Add with searchable app picker; hidden/overflow entries are labelled
   "Not shown" and can be removed; Add is offered only when fewer than six favorites are
   visible); and a quiet bottom **Change default home app** row (`Settings.ACTION_HOME_SETTINGS`
   with fallback to app details, then the quiet message). Role state is refreshed on resume
   and after the dialog returns; the dialog result is kept pending until the next accepted
   query, so a resume query cancelling the result query cannot lose a cancelled-dialog
   hint. Long press cancels once the finger moves beyond touch slop
   in any direction, so a slow horizontal swipe does not open options; after a long press
   fires that gesture cannot also open all apps. The header uses the same long-press
   timeout and standard `LongPress` haptic as empty space, dispatches the same options
   action, and suppresses its normal tap-to-All-apps on release; `HeaderTapGuard` is
   untouched by a long press. TalkBack exposes a long-click action labelled "Options" on
   the home header, while a normal tap keeps "Open all apps". The All-apps date header
   keeps only its tap back to favorites (no long press), and the right-edge alphabet strip
   keeps priority where its zone overlaps the header. Resting pixels are unchanged. At large font sizes the favorite row
   actions wrap as tidy pairs (Up/Down, Replace/Remove) rather than leaving one alone.
   No other settings exist.
9. **Look.** Follows `design/README.md` and the PNGs (see Look and layout above).
   Newsreader and Inter are bundled as static TTFs, one file per weight/style actually
   used (Inter 400/450/500/600/700; Newsreader normal 400/450, italic 400), instanced from
   the official OFL variable fonts with fontTools and carrying no variation tables; their
   OFL texts are in `assets/licenses/`. The four handwriting files (Patrick Hand, Dancing
   Script, Caveat, Reenie Beanie) are copied unmodified from the provided sources with
   their OFL texts in `assets/licenses/`; only the selected handwritten font is resolved
   for the home header at start. Edge to edge with readable system bar icons in all
   four looks; real
   insets avoid the camera hole and gesture bar; nothing is faked or drawn over them.
   `res/xml/data_extraction_rules.xml` excludes all nine backup domains (`root`, `file`,
   `database`, `sharedpref`, `external`, `device_root`, `device_file`, `device_database`,
   `device_sharedpref`) in both `<cloud-backup>` and `<device-transfer>`, matching exact
   paths per domain.
10. **Motion.** All transitions use `tween(160 ms, FastOutSlowInEasing)` with no spring or
    overshoot (home ↔ all-apps crossfade; alphabet fade). The system "Remove animations"
    setting is read from `Settings.Global.ANIMATOR_DURATION_SCALE` and observed with a
    `ContentObserver`; at 0 the duration becomes 0 and changes are instant. Scrub scrolling
    is immediate.
11. **Robustness.** App launch, app info, uninstall start and settings start are all
    wrapped; failures show a quiet in-app message (live region for TalkBack) and refresh
    the list. No package, file or settings query, indexing, key building, sorting,
    grouping, search filtering or favorite reconciliation runs on the main thread
    (favorites/style load and save, app list load, reducer, suspension checks, default hint
    resolution, animation-scale reads run on `Dispatchers.IO`/`Dispatchers.Default`; the
    picker and all-apps queries filter synchronously from precomputed search keys; keys,
    sorting, full grouping, defaults and favorite reconciliation inputs are prepared off
    the main thread at load time). Header candidate heights are measured once per width/density/font
    scale/locale/look/choices (TextMeasurer), with Words and Digital reserving fixed
    maximum heights, while the minute timer itself exists only while resumed and home is
    visible. Settings writes use `PreferenceWriteBuffer` to combine pending keys with the
    latest value in one `SharedPreferences.Editor.commit()` batch; `PreferenceWriteRetry`
    checks the boolean result and retries up to three times with a 50 ms sleep on IO
    without blocking the main thread or adding UI messages. If a failed batch has newer
    waiting edits, all newly waiting batches are tried once while failed keys stay
    separate and are restored after no new work remains (newest wins on cancellation);
    failed settings retry on the next change or next resume. App loads return explicit
    success/failure, keep old rows and the pending request on failure, and retry only while
    resumed. Favorites writes go through one
    ordered save queue: each save runs on IO, exceptions are caught per save, and later
    saves still run; the initial read is enqueued before any save (edits and full-removal
    signals arriving before the read completes are queued as mutations and applied on top
    of the loaded list, so an early edit neither gets lost nor drops the saved list).
    Storage reads distinguish missing, unreadable and corrupt (`StorageRead` /
    `FavoritesLoadOutcome`): retries exhausted on an unreadable store leave Home usable
    with no automatic writes or defaults, and a later successful read (on resume or next
    start) restores the stored favorites. If that later read is readable and uninitialized
    with apps loaded, first-run defaults are created even though it was not the first
    load; a stored initialized empty list (deliberately emptied) stays empty. Explicit
    edits while writes are blocked stay in memory only and show a quiet "changes not
    saved" message; they are never written over the unreadable store. Toggle success
    messages ("Added/Removed from favorites") appear only after the edit is accepted for
    saving, so the blocked warning is not replaced; add/remove/replace/reorder all share
    that gate, while style uses its own SharedPreferences store. Failed saves propagate
    the primary-write result back to the save worker, which shows the same "not saved"
    warning (so a later failure overrides an earlier success); a failed backup alone after
    a good primary write needs no warning, and the next edit retries without endless
    retrying. App-list keys are computed
    once on the background load, sorted once, and filtered by key; app-list reloads catch
    errors and later reloads still work.
    Home composes immediately and shows saved favourites (up to six) as soon as the small
    file read completes while the app list loads separately; a 350-entry catalogue test
    exercises sorting/grouping and the list is a `LazyColumn`. Rotation keeps state in the
    ViewModel and cancels in-flight scrubs (`alphabetVisible` is cleared on resume),
    overlays stay usable and closable, and the old Compose view's gesture exclusion rects
    are cleared on dispose. At 200% font scaling text sizes scale, rows grow and wrap long
    names instead of truncating, home favorites/all-apps/menus/panels/pickers all scroll,
    the options panel reserves both status-bar and bottom insets outside its scroll
    viewport (with a 24 dp inner end gap) and uses IME padding, the picker and context
    menu reserve keyboard-aware bottom insets outside their scrolling viewports, the alphabet strip caps its own size to the
    available height, compact heights collapse optional headers, and the options-panel
    first controls align with the names above while keeping 48 dp targets.
12. **Accessibility.** Minimum 48 dp touch targets throughout (favorite rows 50.3 dp,
    all-apps rows 54.9 dp, alphabet touch area 52 dp wide, search/clear/panel/picker/menu
    actions ≥48 dp). Every clickable/actionable node carries its label/content description
    and custom actions on the clickable semantics node itself (favorite/all-apps rows,
    date button, text/menu/small actions, style choices, picker rows, search field and
    clear button, scrim). TalkBack can open every app and favorite (rows are buttons with
    "Open …" / "Options for …" labels and a custom "Options for …" action), hears the date
    button as its weekday/month-day label, reaches all apps without the edge gesture (date
    button opens all apps; "Open all apps" custom action on the home node), opens the home
    options panel via "Home options" custom actions (home node and date button), and uses
    long-press actions through `combinedClickable`'s long-click action plus the custom
    options action. The decorative mark is a plain Canvas with no semantics (skipped), and
    the visual alphabet strip is hidden from accessibility while the list itself scrolls.
    While a menu, options panel or picker is open, everything beneath it is hidden from
    accessibility with `clearAndSetSemantics {}` only for that time (no touch changes and
    no screen remounts, so scroll positions stay). Body text contrast is ≥4.5:1 in all looks.

## Edge alphabet and gesture navigation: exact working area

- **Touch area:** the physical end edge of the screen: rightmost 52 dp in LTR and leftmost
  52 dp in RTL, shifted inward by the real display-cutout / navigation-bar end inset in
  landscape — on the 412 × 915.6 dp reference screen LTR is x = 360–412 dp, y = 90–825.6 dp,
  and RTL mirrors to the left edge plus that inset. The visible strip is 44.2 dp wide
  aligned to the same end edge. `EdgeStripGeometry.touchRect(..., rtl)` builds that single
  direction-aware physical rectangle; `AlphabetOverlay` uses it for the system gesture
  exclusion, and `HomeGestures.isInEdgeZone`/`EdgeStripGeometry.edgeZoneContains` use the
  same rectangle for the home swipe guard in both directions.
- **System gesture exclusion rectangle:** the full touch area, with identical
  left/right/top/bottom edges (on the reference screen LTR x = 360–412 dp,
  y = 90–825.6 dp; RTL mirrors with the end inset). `EdgeStripGeometry.exclusionRect`
  returns that full rectangle and `EdgeStripGeometryTest` covers both directions. `View.setSystemGestureExclusionRects` documents that
  the 200 dp limit on vertical gesture exclusion "does not apply while the navigation bar
  is stickily hidden, nor to the input method and home activity", and AOSP exempts home
  activity windows from the clamp. As the default home app Paper therefore requests the
  whole strip, so horizontal jitter anywhere along a scrub is protected from Back. If
  Paper's activity is not the home window (another launcher is default) and a system
  applies the 200 dp cap, AOSP keeps the bottom 200 dp of the requested rectangle;
  `EdgeStripGeometry.clampedExclusionRect` computes that bottom-200 dp fallback, also
  covered by `EdgeStripGeometryTest`.
- **Vertical scrubs:** a vertical slide anywhere in the strip does not trigger Back.
  Android's edge-back handler cancels its own gesture as soon as vertical movement wins
  over horizontal movement before its slop is crossed (AOSP `EdgeBackGestureHandler`), so
  it never pilfers the touch; our handler consumes the stream and scrubs. A scrub cancelled
  because a horizontal Back gesture did win is delivered by Compose 1.8.2 as a synthetic
  cancel event with all previously pressed pointers released (`pressed = false`,
  `previousPressed = true`, same position/time); the loop breaks before updating the letter
  or emitting a haptic, `finally` ends the scrub, and the next down starts fresh. Slight
  horizontal jitter is protected across the whole strip.
- **Where Back still works:** the left edge everywhere; the right edge outside the strip's
  vertical bounds (the top margin above the strip and the bottom margin / gesture-bar area
  below it) for horizontal swipes (on home Back is a no-op; in all-apps it returns home);
  and the system Back button in 3-button navigation. Inside the strip's vertical bounds on
  the right edge, a horizontal swipe is delivered to Paper and used for the scrub, so Back
  is suppressed there.
- **3-button navigation:** there is no edge Back gesture; the full-height strip (52 dp ×
  strip bounds) works normally, and Back button presses go through the same `BackHandler`
  (closes overlays, returns from all-apps/search, does nothing on plain home).

## Permissions, package visibility and platform facts checked

The merged manifest requests exactly one permission:

- `android.permission.REQUEST_DELETE_PACKAGES` — protection level **normal** (API 26+),
  declared because Uninstall launches the system uninstaller for another package and the
  system uninstaller rejects callers targeting API 28+ without it.

No `QUERY_ALL_PACKAGES`, notification access, storage, camera, contacts, accessibility
service or INTERNET permission is declared. `<queries>` declares `MAIN`/`LAUNCHER` (so
launcher apps are visible to the package query) and `ACTION_DELETE` with `package:` scheme
(so the system uninstaller resolves). AndroidX Core's signature-level
`DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` is removed from the merged manifest with
`tools:node="remove"` (Paper does not use `ContextCompat.registerReceiver(...,
RECEIVER_NOT_EXPORTED)`), so `aapt2 dump permissions` shows only
`REQUEST_DELETE_PACKAGES`. `androidx.profileinstaller`'s standard DUMP-protected receiver
and startup provider remain from Compose's transitive dependencies; they request no
permission.

Facts verified against AOSP/docs and reflected in the code:

- Package broadcasts carry the user id as the int extra `EXTRA_USER_HANDLE`
  (`"android.intent.extra.user_handle"`), not `EXTRA_USER`. Full-removal matching uses that
  int extra (`LauncherViewModel.handleFullRemoval`); `Intent.EXTRA_USER` is used only on
  the `ACTION_DELETE` intent where Launcher/PackageInstaller expects a `UserHandle`.
- `LauncherApps.getAllPackageInstallerSessions()` is filtered by package visibility and is
  not used to detect Play Store updates; missing-from-query never deletes a favorite, so
  updates cannot lose one.
- `LauncherApps.Callback.onPackagesUnavailable` / `onPackageRemoved` are not used as
  update/uninstall signals for favorites; only the definite full-removal broadcasts above
  delete a saved entry.
- `data_extraction_rules` exclusions match exact paths per domain, so all nine domains are
  listed in both sections.
- `REQUEST_DELETE_PACKAGES` is required (normal) for uninstalling packages on target 28+.

## Fonts and licenses

Android cannot load woff2, so the official Google Fonts repository TTF files were
downloaded and their OFL texts included in the APK (`assets/licenses/`). Compose 1.8.2's
resource-font path (`AndroidFontLoader_androidKt` -> `ResourcesCompat.getFont(context,
resId)` -> `Resources.getFont(resId)`) ignores `FontVariation`/variation settings entirely,
so variable TTFs would always render their default instance (weight 400). The bundled
fonts are therefore static instances generated from the official variable sources with
fontTools 4.69.1 `varLib.instancer`, pinning `wght` to each used weight and `opsz` to 14
for Inter (its default text optical size, matching the design's Inter advances; the
previous `opsz=27` display cut narrowed app names) and 44 for Newsreader. The pinned fonts
have no variation tables (`fvar`, `gvar`, `avar`, `HVAR`, `MVAR`, `cvar` are absent) and
`OS/2.usWeightClass` is set to each weight.
`PaperFonts` maps each used weight/style to its static file. `BundledFontTest` checks the
weight classes, absence of variation tables, distinct glyph advance widths, the static
family mapping and the OFL texts.

Source variable fonts from Google Fonts (provenance, not shipped):

| Source file | Source URL | SHA-256 |
|---|---|---|
| `Inter[opsz,wght].ttf` | <https://raw.githubusercontent.com/google/fonts/main/ofl/inter/Inter%5Bopsz%2Cwght%5D.ttf> | `29160a80ff49ddcab2c97711247e08b1fab27a484a329ce8b813d820dc559031` |
| `Newsreader[opsz,wght].ttf` | <https://raw.githubusercontent.com/google/fonts/main/ofl/newsreader/Newsreader%5Bopsz%2Cwght%5D.ttf> | `8a08d13f8a6c0d51be379a60af84f945f65369a67e509ee3c3bdcc421254d7c1` |
| `Newsreader-Italic[opsz,wght].ttf` | <https://raw.githubusercontent.com/google/fonts/main/ofl/newsreader/Newsreader-Italic%5Bopsz%2Cwght%5D.ttf> | `796668611f80b64d5adf182fde3b6f29ed83b4e7cbec7b96937e84ac01364792` |

Generated static files shipped in `res/font/` (OFL 1.1 derivatives; `wght`/`opsz` pinned):

| Bundled file | Instance | SHA-256 |
|---|---|---|
| `inter_400.ttf` | Inter `wght=400 opsz=14` | `43fb8cddc976a87923ea5253e1a5af802ac774551f62feab8062ef832baba734` |
| `inter_450.ttf` | Inter `wght=450 opsz=14` | `68eb12559491a0262fce1bbfb439491c5d30250fbe260ecc7fa6fe8fd8d76fea` |
| `inter_500.ttf` | Inter `wght=500 opsz=14` | `80a08946986868654cb3de8cab52c73ff383e559dcd2e0aab4a6ef29fdb9d19e` |
| `inter_600.ttf` | Inter `wght=600 opsz=14` | `38e5a2b6c6842ee0111af1c9490c18c50a795e5a982225224e7e54435a6c1479` |
| `inter_700.ttf` | Inter `wght=700 opsz=14` | `b76c83fcc07a1885219b61380b6dc15084a9f0283094446e08f6c01361c6916d` |
| `newsreader_400.ttf` | Newsreader `wght=400 opsz=44` | `7c94aa6b7aecc84594307e253090a3d559d2086810310ed91591f6158e8618d6` |
| `newsreader_450.ttf` | Newsreader `wght=450 opsz=44` | `ed27b8faf682126eba10616a3f6cf92fcadf4413014c9ac9f09798c54b7a42f3` |
| `newsreader_italic_400.ttf` | Newsreader Italic `wght=400 opsz=44` | `3e241aafbb6c238d7a29a3d5b3ab1e8fcb7c76c9fe7870db5c20e6c7568d18fc` |

Generation commands (run from a temp directory with fontTools 4.69.1):

```bash
python3 -m fontTools.varLib.instancer 'Inter[opsz,wght].ttf' wght=400 opsz=14 -o inter_400.ttf
python3 -m fontTools.varLib.instancer 'Inter[opsz,wght].ttf' wght=450 opsz=14 -o inter_450.ttf
python3 -m fontTools.varLib.instancer 'Inter[opsz,wght].ttf' wght=500 opsz=14 -o inter_500.ttf
python3 -m fontTools.varLib.instancer 'Inter[opsz,wght].ttf' wght=600 opsz=14 -o inter_600.ttf
python3 -m fontTools.varLib.instancer 'Inter[opsz,wght].ttf' wght=700 opsz=14 -o inter_700.ttf
python3 -m fontTools.varLib.instancer 'Newsreader[opsz,wght].ttf' wght=400 opsz=44 -o newsreader_400.ttf
python3 -m fontTools.varLib.instancer 'Newsreader[opsz,wght].ttf' wght=450 opsz=44 -o newsreader_450.ttf
python3 -m fontTools.varLib.instancer 'Newsreader-Italic[opsz,wght].ttf' wght=400 opsz=44 -o newsreader_italic_400.ttf
```

Both families are SIL Open Font License 1.1. The OFL texts (unchanged) are bundled in the
APK; all handwriting Font definitions set `FontLoadingStrategy.Blocking` explicitly
(confirmed to be Compose 1.8.2's default) so the selected face is ready before header
measurement and Options previews never substitute.

| Bundled license | Source URL | SHA-256 |
|---|---|---|
| `assets/licenses/OFL-Inter.txt` | <https://raw.githubusercontent.com/google/fonts/main/ofl/inter/OFL.txt> | `5b9321a4298cfeb6b34354164a1c3afc3db114569984c502b9b35d988fd58c57` |
| `assets/licenses/OFL-Newsreader.txt` | <https://raw.githubusercontent.com/google/fonts/main/ofl/newsreader/OFL.txt> | `fdfad38143ec470553cae82a1e45320bdd1b9ec70415d37bd0171051d8a4ded8` |

Handwriting fonts were provided locally, copied byte-for-byte into `res/font/` with
Android-safe resource names (no subsetting, renaming or modification), with their OFL
1.1 licence texts unchanged in `assets/licenses/`. Dancing Script and Caveat remain the
original variable files; Compose's Android resource loader uses their default `wght=400`
instance (no `FontVariation` is used). `PaperFonts` loads each family lazily; `BundledFontTest`
also checks the new fonts and licences are bundled.

| Source file | Bundled resource | SHA-256 | Licence asset |
|---|---|---|---|
| `PatrickHand-Regular.ttf` | `res/font/patrick_hand_regular.ttf` | `0f173b3e6cb6d1af25babf7f0057c5ac4ee11f9992b0469bb817e967ef4ad0fc` | `assets/licenses/OFL-patrickhand.txt` |
| `DancingScript-wght.ttf` | `res/font/dancing_script_wght.ttf` | `21808625578fe8d8cd10cb684be546dca077b27cd03a53a2f1ec11dc743c924c` | `assets/licenses/OFL-dancingscript.txt` |
| `Caveat-wght.ttf` | `res/font/caveat_wght.ttf` | `0bdb6b660482d31531b3945849fba5916b3ef8695da7024a9e6b9ee3c4157988` | `assets/licenses/OFL-caveat.txt` |
| `ReenieBeanie.ttf` | `res/font/reenie_beanie.ttf` | `0ea608aa325bf9e11c9590cc0b63dcf7cd215e270784f1ebbe6fad4927b31ff8` | `assets/licenses/OFL-reeniebeanie.txt` |

Verified real glyph coverage (cmap letter/digit ranges, tested by `LetteringPolicy`):
Patrick Hand and Dancing Script cover all 146 Vietnamese precomposed letters plus English
and ASCII; Caveat covers Vietnamese month text (`tháng 12`) and English but lacks 80
Vietnamese letters (including weekday letters `ư ả ậ ủ ứ`); Reenie Beanie covers English
and month text but lacks 98 Vietnamese letters (also `ư ả ậ ủ ứ`); none of the four has
Arabic letters (U+0600–06FF ranges), Arabic-Indic/Persian digits (U+0660–0669,
U+06F0–06F9) or Thai digits (U+0E50–0E59). Caveat also covers many Cyrillic ranges;
all four cover ASCII printable characters. `LetteringPolicy` resolves a missing chosen
font to Patrick Hand when it covers the locale's weekday/month/digit text, otherwise
Print.

## Robustness and data safety

- **Favorites file format** (`FavoritesCodec`, versioned `paper-favorites-v1`): header line,
  `initialized=0|1`, one `favorite=<urlsafe-base64 package>|<base64 activity>|<base64
  label>|<userSerial>|<0|1 system>` line each. Base64 keeps labels with any characters from
  breaking the line format; component package/activity identifiers are stored verbatim
  (validated, ≤1024 code points, strict UTF-8) and only display labels are sanitized.
  Malformed/oversized identifiers, invalid UTF-8 and malformed lines are skipped rather
  than truncated. Empty/null files, wrong headers and JSON/random content are invalid
  (home opens with backup or empty/uninitialized data). Inside a valid file, unknown lines,
  malformed favorite lines, negative user ids and malformed initialized values are skipped
  without throwing; readable valid favorites survive; duplicate keys are dropped; the
  stored list is capped at twelve. A file with usable favorites but a missing initialized
  flag counts as initialized so defaults never overwrite it.
- **Six visible, twelve stored**: `FavoritesReconciler` shows at most six favorites in
  stored order and puts missing, unavailable, updating, suspended and overflow entries in
  `hidden` — never in `removed` unless a confirmed removal key was supplied.
  `FavoriteListOps.add` enforces visible < 6 and bounds the stored list at twelve, pruning
  only hidden entries and never visible ones. Removing a visible favorite lets the next
  hidden/overflow favorite return to its stored place; an app returning from missing
  reappears at its stored place (subject to the six-visible cap).
- **Deletion rules**: user edit out (remove/replace/toggle off) or the definite
  full-removal broadcast matched on package + user serial. Nothing in reload or cold start
  deletes a favorite because it is missing from a query. An entry for an app removed while
  the launcher was not running stays saved and hidden.
- **Atomic + dual copy**: writes go to a temp file, `fd.sync()`, then atomic move
  (`Files.move(..., ATOMIC_MOVE)` with fallback) to the primary and again to the backup.
  Reads are capped at 256 KiB per file (above the true worst-case 12-entry encoded list
  with 1024-codepoint four-byte identifiers and 100-codepoint labels), and distinguish
  missing (`StorageRead.Missing`: only a definite no-such-file result), unreadable/oversized
  (`StorageRead.Unreadable`: permission/IO errors, non-regular files, oversize) and content.
  Both missing is a healthy first start; corrupt primary with a good backup heals both; a
  clean good primary rewrites a missing or proven-corrupt backup once after load (never
  when either copy is unreadable); a good backup/primary beside an unreadable copy is
  loaded read-only without healing. Both
  unreadable returns `FavoritesLoadOutcome.Unreadable`: the ViewModel makes up to three load
  attempts (initial plus two 50 ms retries), retrying a single-copy read failure the same
  way and then falling back to read-only; complete failure leaves Home usable, writes
  nothing automatically and creates no defaults; a later successful read (resume or next
  start) restores the real favorites. Explicit edits in that state stay in memory
  only and show a quiet message. `save` returns whether the primary write was accepted;
  the save worker warns when it fails, ignores backup-only failure after a good primary,
  and retries only on the next edit. Only a primary whose load skipped malformed lines can
  lose to a valid backup: if that malformed primary has fewer readable favorites (or is
  empty) than the backup, the more complete backup is chosen and written to both;
  otherwise the malformed primary wins and is written to both. A clean primary with no
  malformed lines always wins even when it is shorter than a valid backup, so a clean
  empty primary is never replaced by an older longer backup. Storage errors are caught;
  save exceptions are contained per queued save.
- **Launch failure**: `LauncherApps.startMainActivity` failures (gone, disabled, paused
  profile, `ActivityNotFoundException`, `SecurityException`, etc.) are caught; a quiet
  message ("Couldn't open <name>") appears for ~2.6 s and the list refreshes; nothing
  crashes and the home screen remains usable.
- **No blocking main-thread work**: see requirement 11.

## Architecture and files

```
app/src/main/java/app/paper/launcher/
  MainActivity.kt                 edge-to-edge activity, home-intent reset, ViewModel wiring
  model/AppEntry.kt               AppKey, AppEntry, Favorite (plain data; sanitized displayLabel)
  core/                           pure Kotlin, JVM unit-tested:
    TextNormalizer.kt               lowercase + Unicode decomposition + special Latin map
    LabelSanitizer.kt               strips controls/bidi/newlines, keeps ZWJ/ZWNJ, caps 100
                                    code points, collapses spaces, fallback
    AppAlphabet.kt                  base letter, sort, sections, `#` handling, strip letters,
                                    target-section selection, LetterStripGeometry layout
                                    (sizes + drawn/touch centers)
    AppSearch.kt                    case/accent/whitespace-insensitive label filter and
                                    synchronous picker candidate filter from precomputed keys
    DefaultFavorites.kt             first-run defaults: resolved hints + static fallback
    FavoriteListOps.kt              visible cap 6, stored bound 12, add/remove/replace/move/
                                    toggle, full-removal package+user removal
    FavoritesCodec.kt               tolerant versioned Base64 line codec (cap 12, verbatim
                                    identifiers, sanitized labels, strict validation)
    FavoritesRepository.kt          missing/unreadable/corrupt states, primary/backup
                                    fallback + more-complete-copy healing
    FavoritesReconciler.kt          visible / hidden in place / confirmed full removal,
                                    FavoriteMerge refreshed-label keyed merge
    HomeCompactLayout.kt            compact-height whole-row viewport planning
    ListLayoutPolicy.kt             short-screen header/search collapse, fades and mask stops
    HomeGestures.kt                 favorites-overflow scroll policy, edge/swipe threshold,
                                    long-press movement cancellation, header tap/long-press
                                    action mapping
    LetteringPolicy.kt              LetteringStyle stored values, real TTF cmap ranges
                                    (letter/digit), locale text fallback to Patrick/Print,
                                    per-font size/line-height metrics, default-header check
    AccessibilityLabels.kt          row/date accessibility label composition, home header
                                    long-click "Options" label
    SettingsIntentPolicy.kt         explicit settings target only for resolved system apps
    EdgeStripGeometry.kt            aligned touch area, full-strip exclusion, clamped fallback
    EdgeScrubController.kt          down/move/end letter changes (haptic once per change)
    StyleSetting.kt                 Mono/Paper + DateFormatting (platform MMMMd best pattern
                                    via DatePatternProvider, locale DecimalStyle digits,
                                    per-locale/pattern cached formatters, rounded-up
                                    next-midnight delay) + StoredChoicePolicy + Motion
    DefaultLauncherPolicy.kt        role result classification, cancel "Choose in Home
                                    settings" hint state, set-default row visibility,
                                    settings fallback order and app-details data URI
    AppRefreshPolicy.kt             resume diff of locale/profile/package sequence,
                                    refresh decision, RefreshQueue coalescing,
                                    AppFreshnessPolicy settled 1.5 s full check (every
                                    resume with another profile, else 10 min elapsed)
    AppLoadReducer.kt               off-main app-list reduce: keys, alphabet, defaults,
                                    reconcile, full/query AppListGrouping (sections + headers),
                                    resolveSelectedLetter retaining live valid selection,
                                    reuse computed query grouping while query still matches
    HeaderSetting.kt                ClockStyle / CalendarStyle stored values + defaults,
                                    HeaderChoice
    HeaderFormatting.kt             DatePatternProvider interface, English-only TimeWords
                                    (exact rule), digital/short-date formatting (all day-
                                    period markers a/b/B stripped without hardcoded
                                    fallback, locale DecimalStyle digits), 12h talkback AM/PM,
                                    fixed Digital reserve samples, effective clock locale
                                    fallback, spoken time
    CalendarGrid.kt                 locale WeekFields first day, narrow weekday names,
                                    locale DecimalStyle day labels, week row and month
                                    grid (4–6 weeks)
    HeaderLayoutPolicy.kt           Month→Week→Short then Analog/Words→Digital fallback
                                    candidates/selection, measured height composition,
                                    TimeScheduling minute-boundary delay + wake margin +
                                    active gate
    HeaderTapGuard.kt               350 ms repeated header-tap navigation guard (down-time
                                    based for touch, callback-time for non-touch)
    LetteringPolicy.kt              LetteringStyle stored values, real TTF cmap ranges
                                    (letter/digit), locale text fallback to Patrick/Print,
                                    measured per-role word/digit/month/weekday scales,
                                    Reenie alpha, day-number fit factor, default check
    PenCircleGeometry.kt            larger-handle hand-drawn cubic loop, 64-point sampling,
                                    inner-stroke containment against cut-corner ink box,
                                    radius enlargement / fit-factor shrink search
  platform/
    LauncherAppsRepository.kt       LauncherApps profiles/apps, role/intent/category hints,
                                    suspension checks, launch/app info, user id→serial,
                                    RoleManager state/request intent, resume observation
                                    (locale, profile quiet state, package change probe)
    AndroidDatePatternProvider.kt   android.text.format.DateFormat.getBestDateTimePattern
    FileFavoriteStorage.kt          atomic dual-file storage, 256 KiB capped reads
  ui/
    LauncherViewModel.kt            state with equality guards, IO/Default coroutines,
                                    refresh queue, resume checks, role state/dialog result,
                                    clock/calendar/style/lettering choices with one serialized
                                    preference writer, startup choice protection, ordered
                                    save queue, pending edits, full-removal matching,
                                    computed grouping reuse, scrub cancellation signal,
                                    settings intents resolved/explicit for system apps,
                                    callbacks/broadcasts, actions
    PaperTheme.kt                   four looks, static font families per used weight,
                                    lazy handwriting families and scaled lettering style
    PaperApp.kt                     edge-to-edge, system bars, date/time broadcasts (labels
                                    formatted with platform best pattern + locale digits),
                                    lettering locale resolution, 12/24 observer re-read on
                                    resume, resume-aware looping minute/midnight scheduling
                                    with wake margin, stable default-header params, back
                                    handling, overlays
    Components.kt                   insets, mark, paper surface/grain (one shared cached
                                    brush per dark/light look), date header (configurable
                                    action label and optional home-only long press), actions,
                                    search, message
    HomeScreen.kt                   home layout, measured header slot/choice, guarded
                                    header tap to all apps, header long press to Options
                                    (same timeout/haptic/action path as empty space),
                                    swipe up / long-press empty space
    HomeHeader.kt                   TextMeasurer header selection, digital/words/analog
                                    clock (handmade pen face/ticks/hands for handwriting),
                                    fixed Words/Digital reserved heights, empty-hint height,
                                    full/short/week/month calendar with role-based lettering
                                    styles, fitted one-line day numbers, ink-bounds
                                    pen-circle today mark, single semantics
    LetteringInk.kt                 Paint/Typeface ink-bounds helper for circle/optical
                                    left margin and day-number fitting
    AllAppsScreen.kt                compact date header (tap = Back to favorites via goHome),
                                    search, grouped LazyColumn, scroll-to-letter, clears
                                    search focus when opening an app menu from a row
                                    (grouping supplied synchronously by the ViewModel;
                                    unchanged offscreen `DstIn` mask layer)
    AlphabetOverlay.kt              strip touch area, full-strip exclusion rect, haptics, fading,
                                    scrub cancellation when All apps is left / inactive
    Overlays.kt                     context menu (IME-padded keyboard-safe bottom sheet),
                                    home options panel (RoleManager top row,
                                    CLOCK/CALENDAR/LETTERING option rows with per-font
                                    preview labels and handwritten-font preload,
                                    ActivityResult launcher), favourite picker
```

`app/src/test/java/app/paper/launcher/` contains 252 JUnit tests per variant (see below).
`design/` and `SPEC.md` are unchanged from the base commit.

## Tests

`./gradlew test` runs the same unit tests for debug and release variants (252 tests per
variant, JUnit 4):

- `AccessibilityLabelsTest` (3): work-profile suffix only for work apps, date button label
  includes weekday and month-day, home header long-click action label "Options".
- `OverlayInsetsTest` (2): keyboard-visible IME inset replaces navigation-bar bottom
  inset, keyboard-hidden keeps navigation-bar inset and clamps negative values.
- `TimeWordsTest` (3): noon/midnight, quarter/half/past/to wording including 9:40 and
  9:59, and widest candidate phrases used to reserve the Words header height.
- `HeaderSettingTest` (2): ClockStyle/CalendarStyle/LetteringStyle defaults and stored-value
  parsing (missing/blank/garbage fall back to None/Full date/Print; case/whitespace
  parsed), and StoredChoicePolicy protects a user choice from a late startup value for
  style/clock/calendar/lettering.
- `HomeCompactHeaderHeightTest` (4): requiredFavoritesHeightDp from compact/normal
  HomeCompactLayout/HomeMetrics values, zero favorites, empty-favorites hint height
  included when there are no favorites, minimum one-row reserve, and the header selection
  minimum using hint height when there are no favorites.
- `HeaderFormattingTest` (11): Digital `Hm`/`hm` skeletons by 12/24-hour with all day-period
  markers a/b/B and adjoining spaces stripped (quoting preserved, no hardcoded fallback),
  Short date best-pattern skeleton order/names (US/GB French), Words fallback to Digital
  outside English, spoken time, 12h TalkBack AM/PM while visible clock omits it, fixed
  Digital reserve samples covering all hours and every Arabic-Indic/Persian/Thai locale
  digit, cached reserve times per language/hour format with 8-entry eviction, default
  header predicate, locale
  decimal digits on visible time and short date.
- `CalendarGridTest` (6): locale first day (US Sunday/GB Monday) and narrow weekday
  labels, week row starting on locale first day with today marked, August 2026 six-week
  month grid, leap February 2024 29 days, localized month names, locale decimal digits on
  week/month day numbers with Latin digits unchanged.
- `HeaderLayoutPolicyTest` (9): fallback order Month→Week→Short then Analog/Words→Digital,
  first fitting candidate / smallest fallback, measured height composition constants,
  minimum-favorites reserve priority and final compact fallback, all four letterings at
  320 dp compact at 100%/200% keeping a full scrollable favorite row, default None+Full
  Print still fitting, Week/Month build predicates, minute tick active only when resumed +
  home visible + clock shown, next-minute delay landing on the minute boundary (rounding
  up, wake margin).
- `HeaderTapGuardTest` (4): first/after-guard taps allowed, guard at least the 160 ms
  transition, fast repeated taps blocked in either direction, conservative negative delta,
  late-delivered second tap judged by touch-down time, and non-touch taps using callback
  time without waiting longer than before.
- `LetteringPolicyTest` (7): English weekday/month/clock text covered by all four
  handwriting fonts, Vietnamese weekday+month text falls back from Caveat/Reenie to
  Patrick Hand while Patrick/Dancing cover all 146 Vietnamese letters and month-only text
  is covered, Arabic text/digits fall back to Print for every font, measured role heights
  (clock 25.8 / week-day 11.76 / month-day 9.92 / month-name 16.28–18.5 / weekday initials
  7.64–8.30 dp) including Reenie alpha/word scale, day-number fit factor, Print
  two-digit-only fit factor (exactly 1 at 411 dp/100%, fits at 320 dp/200%), and the
  default header predicate requiring Print.
- `AllAppsAndPickerSyncTest` (5): picker filters precomputed keys for current query only,
  picker candidates follow recovered/default-seeded favorites through the same path,
  all-apps grouping always matches current query with no stale sections, live valid letter
  selection is not overwritten by a load, computed grouping reused only while its query
  still matches (changed query/blank rebuilds).
- `FavoriteMergeTest` (3): merge refreshed labels/system flags by key while preserving
  user edits/order/added/removed entries, unchanged merge returns same instance, sync
  keyed-map reconcile after remove-then-add respects six limit immediately.
- `DefaultLauncherPolicyTest` (7): tri-state set-default/choose row visibility only for
  confirmed NOT_DEFAULT, failed query keeps last confirmed state, ordered query gate rejects
  older answers, role dialog result kept pending for the query accepted after resume,
  cancel hint row state
  transitions (show on cancel while not default, survive observed-not-default, clear on
  default), granted/cancelled outcomes, cancelled never falls back automatically while
  unavailable role falls back in Home settings → app details → message order.
- `SettingsIntentPolicyTest` (1): only a resolved activity belonging to a system app is
  started explicitly; non-system, missing or blank target components fall through to the
  quiet fallback.
- `AppLoadReducerTest` (7): equal state does not rewrite favorites, changed label /
  system flag / suspended flag with the same keys are distinct states, defaults only seed
  on readable uninitialized stores, reconcile hides missing/suspended/overflow without
  deleting, full/query grouping and header indices match alphabet grouping, selected
  letter fallback, work-profile update and suspend/unsuspend distinct published states.
- `AppRefreshPolicyTest` (7): unchanged resume needs no reload, install/removal/update/
  rename/component/enable/disable/suspend events (dirty), locale change, profile
  add/remove/pause quiet-mode change and advanced package sequence trigger reload,
  unavailable change tracking forces a safe reload, initial load plus first resume do not
  duplicate loads, events during an in-flight load are not dropped, debounce requests
  coalesce, sequence reset after reboot is treated as changed not clean.
- `AppFreshnessPolicyTest` (3): missed work-profile update schedules full check every
  resume, paused resumes cancel/don't schedule, single-profile settle window is at most
  once per 10 minutes (1.5 s delay constant), process death/no baseline schedules first
  settled check and negative elapsed is conservative.
- `AppAlphabetTest` (13): normalization incl. combining Éclair and Vietnamese, sorting,
  section grouping/order, exam set (Apple, Éclair precomposed/combining, Đào, Đèn, Äpfel,
  3M, #tag, emoji, Греция, 日本語, blank-label package fallback, two Notes), `#` group,
  stable order, strip letters, nearest-section fallback, 350-app catalogue, geometry,
  drawn-center touch mapping, strip layout fits landscape 914×411 dp and short 320×457 dp
  (with and without `#`), and precomputed-key/single-sort/filter equality with the legacy
  behavior on a mixed Vietnamese/`#`/emoji/locale/label-change list.
- `AppIdentityTest` (5): same label different packages, same package two launcher entries,
  same package/activity in two users, key identity, uninstall offered only when system
  state is known and the app is not a system app.
- `AppSearchTest` (9): case/accent/combining/Vietnamese, digits, emoji, blank-label package
  fallback, duplicate Notes, empty query, whitespace, no match.
- `BundledFontTest` (5): static TTF `OS/2` weight classes, absence of variation tables,
  distinct glyph advance widths per weight/italic, static `PaperTheme` mapping, bundled
  OFL texts, and new handwriting fonts/licences presence.
- `DateFormattingTest` (8): weekday/month formatting, timezone crossing midnight, date
  boundary at midnight, rounded-up next-midnight delay (including sub-millisecond
  remainders), locale, platform best-pattern order (US unchanged, en-GB "27 December",
  vi-VN "27 tháng 12"), locale decimal digits (ar-EG/fa-IR/th-TH-u-nu-thai with Latin
  locales unchanged), leap day.
- `DefaultFavoritesTest` (11): Pixel-like defaults, resolved role/intent/category hints win
  over static names, hints beat static matches, never uninstalled, zero matches valid,
  missing categories, localized equivalents, ignores work profile/own package, no
  duplicates, never over six, and matching/ordering uses the precomputed AppEntry keys.
- `EdgeScrubControllerTest` (3): down/move/up changes only on letter change, cancel ends
  without change and the next scrub works fresh, leaving All apps (active predicate false)
  stops the scrub before any letter and starts fresh next time.
- `EdgeStripGeometryTest` (3): touch area and full exclusion rect are identical,
  clamped fallback shares left/right/bottom and stays inside touch and is clamped to touch
  height, end inset shifts both, and RTL uses the left edge with the same real end inset
  rectangle and home zone boundaries.
- `FavoriteListOpsTest` (9): six-visible cap, hidden favorite does not block adding,
  toggle/full semantics, stored bound 12 prunes only hidden never visible, remove/move,
  replace/dedupe, package+user removal, full-removal no-op when user id is absent/unknown,
  and key-based replace resolution survives an earlier favorite being removed.
- `FavoritesCodecTest` (17): round-trip, empty list, missing/blank/wrong-type/truncated
  header invalid, truncated files keep earlier readable entries, unknown/malformed lines
  skipped, negative user ids rejected, dirty labels cleaned without corrupting lines,
  wrong initialized type, CRLF, dedupe/cap at 12, over-six kept up to stored bound,
  initialized flag, long verbatim component identifiers over 100 characters, and hostile
  oversized/malformed/non-UTF-8 identifier rejection without truncation.
- `FavoritesReconcilerTest` (7): refreshed visible order, missing hidden in place and
  returns, unavailable/updating/suspended hidden not lost, at most six visible with
  overflow hidden then returning, confirmed full removal removes only that favorite, work
  serial matching, empty.
- `FileFavoriteStorageTest` (6): capped file read accepts a bounded file (including exact
  256 KiB), rejects a file over 256 KiB and respects a smaller test cap; storage read states
  distinguish missing, content, oversized and directory/unreadable; injected permission/IO
  failures are unreadable while only no-such-file is missing; the maximum encoded 12-entry
  list (1024 four-byte codepoint identifiers, 100-codepoint labels) round-trips through
  `writeFiles`/`readStorage`; `writeFiles` returns false with backup untouched on primary
  failure and returns true after a good primary write even when backup fails.
- `FavoritesRepositoryTest` (24): missing storage, save/load, wrong-type primary fallback +
  heal, truncated primary fallback, malformed partial primary with a more complete backup
  prefers the backup and heals both, malformed partial primary richer than backup keeps
  primary and heals backup, clean empty primary with a longer valid backup is not
  overwritten, clean primary with missing/corrupt backup rewrites backup once, clean
  primary with unreadable backup is read-only without healing, both damaged, missing
  primary, throwing read then later load works, both-unreadable retry/recovery without
  writes, primary unreadable with good backup read-only, primary valid with unreadable
  backup read-only, first start both missing, corrupt primary with good backup heals, save
  primary failure returns false with copies unchanged, backup failure after good primary
  returns true, failure followed by a good save retries on next call, save exception then
  later save works, clamp at 12 and keep hidden entries, drops negative user ids, edit
  sequence persists across instances.
- `HomeGesturesTest` (6): header tap maps to All apps and long press maps to Options with
  right-edge zone priority and RTL left-edge/end-inset priority, clean single-finger release
  rules (no second finger, no movement past slop, unconsumed, in bounds read from current
  grown header size), favorites scroll
  enabled only for known positive overflow, edge
  zone exclusion and upward threshold for the home swipe-up detector, long-press movement
  cancellation beyond touch slop in any direction, normal-layout padding unchanged and
  overflow padding reserving the bottom inset outside the scroll viewport plus top gap.
- `PenCircleContainmentTest` (1): reads real bundled TTF glyph bounds, checks the inner
  sampled stroke curve contains the 15%-cut ink box for 22/25/27/28/7 in Patrick, Dancing,
  Caveat and Reenie, Week and Month, at 411 dp/100% (factor exactly 1, desired radii) and
  320 dp/200% in both normal (16/13.5) and compact (15/12.5) sizes, including radius
  enlargement or shared-factor shrink.
- `AppLoadRetryPolicyTest` (3): limited retry attempts with 250/500 ms delays only while
  resumed, failed load releases the queue in-flight slot while keeping the request pending
  and detects newer waiting requests, and slow retry is 5 seconds for the first 12 tries
  then once per minute while resumed and unloaded.
- `PreferenceWriteBufferTest` (6): waiting writes coalesce latest value per key into one
  batch, ordered in-flight/newer batches stay separate, failed batch restore keeps newer
  pending values, successful waiting batch supersedes failed keys while retaining failed
  only keys, failed waiting restores both with waiting winning, and checked commit retries
  are limited with delay.
- `HomeCompactLayoutTest` (5): landscape 275 dp/six favorites shows five whole rows,
  short 320×457-like area shows six whole rows, every standard viewport lands on a
  whole-row boundary with the top gap, less than one row of space still yields a positive
  viewport, and measured overflow detects wrapped/large-font rows.
- `ListLayoutPolicyTest` (8): all-apps and picker collapse their optional header, compact
  and hide section headings, give up picker/search gaps, then drop fades and allow a
  partial row for landscape 914×411 dp with 200/250/300 dp keyboards, short 320×457 dp at
  200% font, spacious 10 dp search-list gap and full fades, tiny heights never negative or
  transparent, mask stops monotonic/visible and zero at the gesture-bar inset, gap
  give-up before partial rows, picker compact-Cancel when its title collapses, and a
  0→full→0 keyboard sweep proves search never disappears and state flags never oscillate.
- `FavoritesFeedbackTest` (2): blocked toggles never emit a success message (warning
  constant), accepted toggles emit Added/Removed.
- `FavoritesDefaultsPolicyTest` (1): defaults seed only for readable uninitialized stores
  with apps loaded; a deliberately emptied (initialized) list stays empty.
- `FavoritesLoadRetryTest` (4): one-copy read-only retries into a healthy load, persistent
  read-only falls back to read-only after three attempts, complete failure stays unreadable
  after three attempts, and a real repository single-copy read recovery works via retry.
- `HomeMetricsTest` (1): 412×915.6 dp with 24 dp bottom inset and six rows starts at
  ~561.6 dp (561.8) with the inset counted once.
- `LabelSanitizerTest` (6): line breaks/controls/bidi/whitespace, emoji/CJK/accents
  preserved, ZWJ/ZWNJ and harmless marks preserved while bidi controls are removed, labels
  capped at 100 code points without splitting surrogate pairs, blank/control-only label
  falls back to package name, sanitized labels drive alphabet/search.
- `ContrastTest` (3), `MotionTest` (1), `StyleSettingTest` (1).

## Not verified without a device

Per the assignment, no emulator/device was started, stopped or connected during this build.
The following are covered by code review, unit tests and lint only and should be checked on
the Pixel 7 in the later device step:

- Real rendering of the four looks against the design PNGs: date line pitch/mark top,
  label widths, calibrated grain mean/std/median, aligned grain on overlays with no seam,
  10 dp spacious all-apps search-list gap, softer 26 dp previous-row peek, all-apps `DstIn`
  fades reaching zero at the gesture bar with the last row above it, and options-panel
  first-control left alignment (Up/Mono) with 48 dp targets.
- Short all-apps/picker layouts with the keyboard open in landscape and 320×457 dp at
  200% font, search focus/IME retention across keyboard height sweeps, header/section/
  fade/partial-row fallback order, and the options/menu/picker bottom inset clipping
  outside their scrolling viewports.
- Gesture navigation behaviour with the full-strip exclusion rectangle (the documented
  home-activity exemption from the 200 dp cap and the fallback bottom-200 dp clamp),
  vertical scrub feel, cancel-from-system-Back feel, and 3-button layout.
- Alphabet strip fit and touch centers in landscape and short 320×457 dp screens, options
  panel favorite-action wrapping at 200% font, and long-press cancellation on a slow
  horizontal swipe versus still press/swipe-up/tap/edge scrub.
- Home compact-height whole-row viewports, measured scrolling/fade with wrapped names and
  200% font rows, positive tiny viewports, overflow bottom-fade hint, gesture-bar
  clearance, and the clear gap below the handwritten mark when favorites are scrolled.
- First-load unreadable → later truly missing recovery creating defaults in-session, a
  deliberately emptied stored list staying empty, and blocked-add/remove/replace/reorder
  warning persistence versus toggle success messages on device.
- Long picker "Replace …" titles ellipsizing on one line while TalkBack reads the full
  title, compact Cancel staying reachable beside the search field when the title collapses
  at short heights/200% font, and full-disk primary write failure surfacing the "not saved"
  warning after a prior success (with backup-only failure staying silent).
- Actual haptic tick feel (`CLOCK_TICK`), TalkBack traversal/focus/actions including
  hidden-underlay semantics while overlays are open, 200% font scaling, rotation,
  small-screen and landscape/multi-window layouts, cutout insets.
- Real read-failure storage states (permissions/IO errors) and recovery across resume or
  restart; explicit edits while reads fail remaining in memory and unfused with storage.
- Live package install/remove/update/disable/suspend broadcasts, paused work profile,
  full-removal `EXTRA_USER_HANDLE` matching on device, work-profile launch/app info, and
  the `ACTION_DELETE` + `EXTRA_USER` system dialog on an emulated work profile.
- Real process death/reboot/app-update persistence, queued-save ordering across a real
  force-stop, and date rollover at midnight/time-zone/locale change in foreground and
  background.
- Whether every OEM exposes `FLAG_SUSPENDED` and role/intent/category defaults like
  AOSP/Pixel.
- Role dialog flow on device: first Back/outside cancel returning to options with the
  quiet "Choose in Home settings" row directly under Set as default launcher, row
  surviving rotation/process recreation and clearing when Paper becomes default, next tap
  still showing the role dialog, unavailable role/launch failure falling through Home
  settings → app details → quiet message, and role state refresh on resume/return.
- Release R8/resource-shrunk APK at runtime (startup, ViewModel reflection with no custom
  keep rules, fonts and licenses loading), and signing with an external keystore file:
  behavior with the property/env unset (unsigned) and missing file/field/keystore
  (release packaging fails naming the missing item, never values; test/lint still work)
  is configured/testable here, but the successful keystore-signing path was not executed
  because no keystore/key/password was created or read.
- Resume refresh decisions against real broadcasts/process death: changed package
  sequence immediate reload, no-change 1.5 s settled full check cancelled on pause, every
  resume with another profile, 10-minute elapsedRealtime limit for single profile,
  missed work-profile updates, missed suspend/unsuspend, reboot sequence reset and process
  death recovery; synchronous search/picker/selection/visible-favorite/merge behavior
  under live loads.
- Shared cached grain brush output matching the previous per-surface bitmaps. The all-apps
  offscreen skip was reverted: it could only trigger when fades were dropped (usable
  height below one row) with keyboard-open zero bottom inset and no peek, practically
  never on a normal phone screen, so the unchanged offscreen `DstIn` layer is kept.
- Home header choices on device: default None/Full date pixel identity, every clock ×
  calendar combination in all four looks, Analog thin-line face and 16 dp calendar gap,
  start-aligned RTL-mirrored week/month columns with tabular numerals, secondary 72%
  regular non-today text vs full-ink bold today with 2 dp underline gap and extra month
  row height, TalkBack single header description (no per-cell nodes, no
  per-minute announcement), measured fallback in landscape/split/200% font keeping
  favorites reachable, stored choices surviving restart with unknown values falling back,
  minute-boundary updates and immediate reaction to time/time-zone/12-24-hour/date/locale
  changes and resume, no timer work while backgrounded/all-apps/options/picker, and the
  all-apps header look/pixels staying unchanged apart from its new tap.
- `DateFormat.getBestDateTimePattern` output compatibility with `java.time` formatting
  for non-English locale short-date and digital-time patterns on device.
- All-apps date header tap on device: target over both weekday/date lines at least 48 dp
  and clear of search/list/A–Z strip (including keyboard open, landscape, 200% text),
  no rest-pixel change, same no-ripple press feedback as home, keyboard closes and
  search/list state matches Back, TalkBack one button with date + "Back to favorites",
  fast repeated taps not bouncing/reopening, and scroll/scrub/swipe starts unchanged.
- Second-half device checks: midnight/minute loop re-arming after a wake (including
  system time changes near midnight), 12/24-hour re-read on resume and default-header
  isolation from time/format recomposition, day-period `B`/`b` locale patterns and
  12-hour TalkBack AM/PM, no Digital height jump between minutes, empty-favorites hint
  height keeping header fallback correct, and ordered preference writes/startup race with
  rapid style/clock/calendar choices.
- Visual polish checks on device: week/month left edge lines up with clock/month name/
  favorites at 100% and 200% font and in RTL; tabular numerals keep columns straight;
  today underline gap and row rhythm; Analog hand thickness/lengths and 16 dp gap;
  Calendar row fits one line at 411 dp with explicit TalkBack labels; default header
  remains pixel-identical.
- Search-keyboard menu checks on device with Gboard: long-press an all-apps result (and
  TalkBack "Options for …" action) hides keyboard/clears search focus, all menu rows
  visible and tappable at 320×457 and 411×915, closing menu returns to same filtered list
  without reopening keyboard, Back closes menu then search/all-apps, and picker/replace
  and uninstall paths show no keyboard-covered controls.
- Home-header long press on device: every clock/calendar kind and default Full date opens
  Options with empty-space timeout/haptic/action, normal tap opens All apps, long-press
  release does not also open All apps, TalkBack exposes long-click "Options", resting
  pixels unchanged, right-edge A-Z scrub wins where it overlaps, All-apps header remains
  tap-only, and a scrub left by a date tap stops immediately with no haptic/scroll request.
- Locale formatting on device: en-US Full date pixel-identical to v1 on home/All apps and
  TalkBack, en-GB "27 December", vi-VN "27 tháng 12", locale digits for ar-EG/fa-IR/
  th-TH-u-nu-thai in Digital/Short/Full dates and Week/Month day numbers while reserved
  header heights still fit and Latin-digit locales are unchanged.
- Explicit settings fallbacks on device: HOME_SETTINGS/APPLICATION_DETAILS_SETTINGS resolve
  through the added `<queries>` to system Settings and open explicitly, and a hypothetical
  non-system resolver falls through to the quiet "Couldn't open settings" message.
- Handwriting rendering on device (no screenshot renderer exists in this project without an
  emulator, so sample pictures are left to the emulator worker): Print pixel identity;
  every clock/calendar combination in all four looks with all four fonts; measured target
  ink heights, 3+2/14 dp Lettering row, 46 dp Full-date and 29.5 dp month-row baselines;
  ink-bounds pen circle (single digits, 11, 27, 28 at 100% and 200%, 320 dp, RTL) with
  tightened symmetric gaps where fitting wins; handwritten Analog face/ticks/hands and
  rim; Vietnamese Caveat/Reenie fallback to Patrick Hand and Arabic fallback to Print;
  only the chosen font loads at startup (Blocking, small local TTF) and Options opens
  without a visible font-load stall. Print two-digit day numbers use the shared fit factor
  only when they no longer fit the cell (320 dp/200%, week ~40.4 dp advance, month ~34.1 dp
  in 31.9 dp cells), leaving 411 dp/100% at exactly factor 1; a device screenshot is still
  needed to confirm the 320 dp/200% result.

## Optional ideas (not built in v1)

- Monochrome themed-icon polish, a user-drawn custom mark editor, an "all apps" swipe-up
  affordance hint on first run, and user-selectable alphabet strip widths for very small
  screens.
