# Paper Launcher

Paper is a calm, text-only Android home screen: the date, a small handwritten mark and up to six favourite apps, with no icons, folders, widgets or network access.

| Mono, light | Mono, dark | Paper, light | Paper, dark |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home-mono-light.png" width="200" alt="Home screen in Mono light: the date Sunday, December 27 in black Newsreader type on white, a small handwritten mark, and six text-only favourites (Phone, Messages, Camera, Maps, Calendar, Clock)."> | <img src="docs/screenshots/home-mono-dark.png" width="200" alt="Home screen in Mono dark: the date Sunday, December 27 in white Newsreader type on black, a small handwritten mark, and six text-only favourites (Phone, Messages, Camera, Maps, Calendar, Clock)."> | <img src="docs/screenshots/home-paper-light.png" width="200" alt="Home screen in Paper light: the date Sunday, December 27 in charcoal Newsreader type on warm ivory paper grain, a small handwritten mark, and six text-only favourites (Phone, Messages, Camera, Maps, Calendar, Clock)."> | <img src="docs/screenshots/home-paper-dark.png" width="200" alt="Home screen in Paper dark: the date Sunday, December 27 in warm off-white Newsreader type on dark grain paper, a small handwritten mark, and six text-only favourites (Phone, Messages, Camera, Maps, Calendar, Clock)."> |

Screenshots are untouched captures from version 1.1 on an Android emulator (the small satellite icon in the status bar comes from the emulator).

## Why

I wanted fewer distractions on my phone: no icons, no badges, no feed, just the date and the handful of apps I use most. I also wanted a home screen I could shape to my own taste, and the challenge of making one myself. The idea was inspired by Niagara Launcher.

## What it does

Version 1.1 includes:

- **Home screen.** Weekday and date in Newsreader, a small handwritten mark, and up to six favourites as text only — no icons, dividers or unread dots. Dates and weekday names use the device locale. ([HomeScreen.kt](app/src/main/java/app/paper/launcher/ui/HomeScreen.kt), [Components.kt](app/src/main/java/app/paper/launcher/ui/Components.kt), [StyleSetting.kt](app/src/main/java/app/paper/launcher/core/StyleSetting.kt))
- **Favourites.** First run offers up to six defaults that are actually installed. You can add, remove, replace and reorder favourites. Six are shown and up to twelve are remembered; an app that is temporarily unavailable comes back in its place instead of being deleted. ([DefaultFavorites.kt](app/src/main/java/app/paper/launcher/core/DefaultFavorites.kt), [FavoriteListOps.kt](app/src/main/java/app/paper/launcher/core/FavoriteListOps.kt), [FavoritesReconciler.kt](app/src/main/java/app/paper/launcher/core/FavoritesReconciler.kt), [Overlays.kt](app/src/main/java/app/paper/launcher/ui/Overlays.kt))
- **All apps and search.** Swipe up on the home background to open all apps. Inline search ignores case, accents and extra whitespace. Apps update from `LauncherApps` and package broadcasts without a restart; work-profile apps are listed and launch in their own profile; Paper does not list itself. ([HomeScreen.kt](app/src/main/java/app/paper/launcher/ui/HomeScreen.kt), [AllAppsScreen.kt](app/src/main/java/app/paper/launcher/ui/AllAppsScreen.kt), [AppSearch.kt](app/src/main/java/app/paper/launcher/core/AppSearch.kt), [TextNormalizer.kt](app/src/main/java/app/paper/launcher/core/TextNormalizer.kt), [LauncherAppsRepository.kt](app/src/main/java/app/paper/launcher/platform/LauncherAppsRepository.kt))
- **Edge alphabet.** Drag along the edge strip (right edge in LTR, mirrored in RTL) to scrub A–Z (plus `#`) with a light haptic tick per new letter; releasing leaves the list open. Accented and Vietnamese letters sort under their base letter, and letters without apps jump to the nearest section. ([AlphabetOverlay.kt](app/src/main/java/app/paper/launcher/ui/AlphabetOverlay.kt), [EdgeScrubController.kt](app/src/main/java/app/paper/launcher/core/EdgeScrubController.kt), [AppAlphabet.kt](app/src/main/java/app/paper/launcher/core/AppAlphabet.kt), [TextNormalizer.kt](app/src/main/java/app/paper/launcher/core/TextNormalizer.kt))
- **Gesture navigation.** The alphabet strip is registered as a system gesture exclusion rectangle, so vertical scrubs along it do not trigger Android's Back gesture. Back still works outside the strip's touch area and via the Back button. Back on the plain home screen does nothing. ([AlphabetOverlay.kt](app/src/main/java/app/paper/launcher/ui/AlphabetOverlay.kt), [EdgeStripGeometry.kt](app/src/main/java/app/paper/launcher/core/EdgeStripGeometry.kt), [PaperApp.kt](app/src/main/java/app/paper/launcher/ui/PaperApp.kt))
- **Long press.** Long-press any app in favourites or All apps for App info, Uninstall (the system dialog; hidden for system apps) and Add to / Remove from favourites. ([Overlays.kt](app/src/main/java/app/paper/launcher/ui/Overlays.kt), [LauncherViewModel.kt](app/src/main/java/app/paper/launcher/ui/LauncherViewModel.kt), [LauncherAppsRepository.kt](app/src/main/java/app/paper/launcher/platform/LauncherAppsRepository.kt))
- **Styles and looks.** Mono (default, pure black and white) and Paper (warm, with subtle grain). Each follows the system light/dark setting, giving four looks. ([PaperTheme.kt](app/src/main/java/app/paper/launcher/ui/PaperTheme.kt), [StyleSetting.kt](app/src/main/java/app/paper/launcher/core/StyleSetting.kt), [PaperApp.kt](app/src/main/java/app/paper/launcher/ui/PaperApp.kt))
- **Home header choices.** Clock: None (default), Digital, Words or Analog. Calendar: Full date (default), Short date, Week or Month, using the locale's first day of week and day digits. Lettering: Print (default), Patrick Hand, Dancing Script, Caveat or Reenie Beanie. Handwriting changes only the home header — the date, clock and calendar — not app names, search, menus or the All apps header. Words is English-only and falls back to Digital in other locales; a chosen handwriting font falls back to Patrick Hand or Print when it lacks the locale's characters. ([HeaderSetting.kt](app/src/main/java/app/paper/launcher/core/HeaderSetting.kt), [HeaderFormatting.kt](app/src/main/java/app/paper/launcher/core/HeaderFormatting.kt), [CalendarGrid.kt](app/src/main/java/app/paper/launcher/core/CalendarGrid.kt), [HomeHeader.kt](app/src/main/java/app/paper/launcher/ui/HomeHeader.kt), [LetteringPolicy.kt](app/src/main/java/app/paper/launcher/core/LetteringPolicy.kt), [Overlays.kt](app/src/main/java/app/paper/launcher/ui/Overlays.kt))
- **Motion.** Screen and alphabet fades are 160 ms with a standard easing and no bounce; the system "Remove animations" setting makes them instant. ([StyleSetting.kt](app/src/main/java/app/paper/launcher/core/StyleSetting.kt), [PaperApp.kt](app/src/main/java/app/paper/launcher/ui/PaperApp.kt), [LauncherViewModel.kt](app/src/main/java/app/paper/launcher/ui/LauncherViewModel.kt))
- **Robustness.** Damaged or missing saved data never blocks the home screen, and launch failures show a quiet message. ([FavoritesRepository.kt](app/src/main/java/app/paper/launcher/core/FavoritesRepository.kt), [FavoritesCodec.kt](app/src/main/java/app/paper/launcher/core/FavoritesCodec.kt), [LauncherViewModel.kt](app/src/main/java/app/paper/launcher/ui/LauncherViewModel.kt))

| Patrick Hand | Dancing Script | Caveat | Reenie Beanie |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home-handwriting-patrick.png" width="200" alt="Home screen in Paper light with the date Sunday, December 27 set in Patrick Hand; app names remain in Inter."> | <img src="docs/screenshots/home-handwriting-dancing.png" width="200" alt="Home screen in Paper light with the date Sunday, December 27 set in Dancing Script; app names remain in Inter."> | <img src="docs/screenshots/home-handwriting-caveat.png" width="200" alt="Home screen in Paper light with the date Sunday, December 27 set in Caveat; app names remain in Inter."> | <img src="docs/screenshots/home-handwriting-reenie.png" width="200" alt="Home screen in Paper light with the date Sunday, December 27 set in Reenie Beanie; app names remain in Inter."> |

| All apps | Home options | Digital clock, Week calendar |
|:---:|:---:|:---:|
| <img src="docs/screenshots/all-apps-paper.png" width="250" alt="All apps in Paper light: compact date header, Search field and apps grouped under letters C, D, F and G, including Calendar, Camera, Chrome, Clock, Contacts, Drive, Files and Gmail."> | <img src="docs/screenshots/settings-lettering.png" width="250" alt="Home options panel in Paper light with Style (Mono, Paper), Clock (None, Digital, Words, Analog), Calendar (Full, Short, Week, Month), Lettering samples in their own fonts, and the Favorites editor."> | <img src="docs/screenshots/home-clock-calendar.png" width="250" alt="Home screen in Paper light with a Digital clock showing 9:41 and a Week calendar starting on Sunday, with today 27 underlined, above the six favourite apps."> |

## How it was made

I collaborated with AI agents to make it: I made the design decisions and tested it on my phone, and they helped write the code.

## Technical points

- **Kotlin and Jetpack Compose.** One `:app` module, a single Compose activity; minSdk 31, compileSdk/targetSdk 36, JVM 17 target, version 1.1 (`versionCode` 2). ([app/build.gradle.kts](app/build.gradle.kts), [MainActivity.kt](app/src/main/java/app/paper/launcher/MainActivity.kt))
- **No network or tracking.** The manifest requests only `REQUEST_DELETE_PACKAGES` (needed to hand uninstall to the system dialog) and declares no `INTERNET` permission; the direct dependencies are AndroidX/Compose, Lifecycle and JUnit only. ([AndroidManifest.xml](app/src/main/AndroidManifest.xml), [app/build.gradle.kts](app/build.gradle.kts))
- **Saving and loading.** Favourites are written atomically (temp file, `fsync`, atomic move) to two files, `favorites.v1` and `favorites.v1.bak`, in a versioned, tolerant Base64 line format with a 256 KiB read cap; a damaged primary falls back to the backup and heals when possible. Settings use the `paper` SharedPreferences store with coalesced, serialized writes committed off the main thread and retried. Saved favourites show while the app list loads and is sorted/grouped off the main thread. ([FileFavoriteStorage.kt](app/src/main/java/app/paper/launcher/platform/FileFavoriteStorage.kt), [FavoritesCodec.kt](app/src/main/java/app/paper/launcher/core/FavoritesCodec.kt), [FavoritesRepository.kt](app/src/main/java/app/paper/launcher/core/FavoritesRepository.kt), [PreferenceWrite.kt](app/src/main/java/app/paper/launcher/core/PreferenceWrite.kt), [LauncherViewModel.kt](app/src/main/java/app/paper/launcher/ui/LauncherViewModel.kt))
- **Performance work.** Search keys are computed at load time off the main thread and keystroke filtering then runs synchronously on those keys; lists use `LazyColumn`; the Paper grain is a small cached tiled bitmap; refresh events coalesce into one queue; the minute timer runs only while home is visible with a clock (otherwise a midnight wait only while resumed); repeated Digital reserve samples are cached in a small LRU; handwriting fonts are preloaded once on a low-priority thread. ([AppEntry.kt](app/src/main/java/app/paper/launcher/model/AppEntry.kt), [AppLoadReducer.kt](app/src/main/java/app/paper/launcher/core/AppLoadReducer.kt), [AppSearch.kt](app/src/main/java/app/paper/launcher/core/AppSearch.kt), [AllAppsScreen.kt](app/src/main/java/app/paper/launcher/ui/AllAppsScreen.kt), [Components.kt](app/src/main/java/app/paper/launcher/ui/Components.kt), [AppRefreshPolicy.kt](app/src/main/java/app/paper/launcher/core/AppRefreshPolicy.kt), [PaperApp.kt](app/src/main/java/app/paper/launcher/ui/PaperApp.kt), [HeaderFormatting.kt](app/src/main/java/app/paper/launcher/core/HeaderFormatting.kt), [HeaderLayoutPolicy.kt](app/src/main/java/app/paper/launcher/core/HeaderLayoutPolicy.kt))
- **Tests.** 252 JUnit 4 unit tests in 27 test files; all pass for both debug and release variants on the JVM (`./gradlew test`). They cover alphabet sorting and search, favourites persistence and damaged files, the default-launcher flow, header/calendar/lettering policies, layout policies and contrast. ([app/src/test/java/app/paper/launcher/](app/src/test/java/app/paper/launcher/))
- **Accessibility and RTL.** Actionable targets are at least 48 dp (favourite rows 50.3 dp, 48 dp compact; all-apps rows 54.9 dp; alphabet strip 52 dp wide). Rows, headers and options expose labels and custom TalkBack actions, content under an open overlay is hidden from accessibility, and body text contrast is tested at ≥4.5:1. `android:supportsRtl="true"`, and the edge strip, home gesture zone and week/month columns mirror for RTL. ([AccessibilityLabels.kt](app/src/main/java/app/paper/launcher/core/AccessibilityLabels.kt), [HomeScreen.kt](app/src/main/java/app/paper/launcher/ui/HomeScreen.kt), [AllAppsScreen.kt](app/src/main/java/app/paper/launcher/ui/AllAppsScreen.kt), [Overlays.kt](app/src/main/java/app/paper/launcher/ui/Overlays.kt), [Components.kt](app/src/main/java/app/paper/launcher/ui/Components.kt), [Contrast.kt](app/src/main/java/app/paper/launcher/core/Contrast.kt), [DateFormattingTest.kt](app/src/test/java/app/paper/launcher/DateFormattingTest.kt), [EdgeStripGeometry.kt](app/src/main/java/app/paper/launcher/core/EdgeStripGeometry.kt), [HomeHeader.kt](app/src/main/java/app/paper/launcher/ui/HomeHeader.kt), [AndroidManifest.xml](app/src/main/AndroidManifest.xml))
- **Locale handling.** Dates use the platform best pattern; visible times, dates and day numbers use locale digits; week and month grids start on the locale's first day. ([StyleSetting.kt](app/src/main/java/app/paper/launcher/core/StyleSetting.kt), [HeaderFormatting.kt](app/src/main/java/app/paper/launcher/core/HeaderFormatting.kt), [CalendarGrid.kt](app/src/main/java/app/paper/launcher/core/CalendarGrid.kt), [DateFormattingTest.kt](app/src/test/java/app/paper/launcher/DateFormattingTest.kt))

## Build, test and run

Prerequisites: JDK 21 (the app compiles to JVM 17 bytecode) and an Android SDK with platform 36 and build-tools 36.0.0. No secrets or `local.properties` are needed.

```bash
export ANDROID_HOME="<path to Android SDK>"
export JAVA_HOME="<path to JDK 21>"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew --no-daemon --max-workers=2 test
./gradlew --no-daemon --max-workers=2 assembleDebug lint
./gradlew --no-daemon --max-workers=2 -Ppaper.allowUnsignedRelease=true assembleRelease
```

Install and run:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open Paper from the app drawer, then long-press empty space for options: use **Set as default launcher** (when shown) or **Change default home app**, or go to **Settings → Apps → Default apps → Home app**. To remove Paper's home role without uninstalling it:

```bash
adb shell cmd role remove-role-holder android.app.role.HOME app.paper.launcher
```

Release signing and Gradle wrapper checksum details are in [docs/building.md](docs/building.md).

## Status and limits

- A personal project I use daily; it has no app-store release and is not a company product.
- Android 12+ only (`minSdk` 31); designed for a phone (reference 412 × 915.6 dp, see [design/README.md](design/README.md)), not tablets.
- Deliberately small: no widgets, folders, app icons, icon packs, pages, wallpaper features, shortcuts, unread dots or cloud backup (`allowBackup="false"` and backup domains excluded in [data_extraction_rules.xml](app/src/main/res/xml/data_extraction_rules.xml)).
- UI text is English; dates, weekdays, calendar grids and digits follow the device locale. The Words clock is English-only and falls back to Digital elsewhere. Handwriting fonts cover English, many Latin/Vietnamese letters and some Cyrillic; uncovered text falls back to Patrick Hand or Print ([LetteringPolicy.kt](app/src/main/java/app/paper/launcher/core/LetteringPolicy.kt)).
- Under gesture navigation, the edge alphabet relies on the home-activity exemption from Android's 200 dp gesture-exclusion limit. If a system applies that cap, only the bottom 200 dp of the strip is protected.
- No `LICENSE` file has been added yet; the repository licence has not been chosen. Bundled fonts remain under the SIL Open Font License 1.1.
- Release signing needs your own signing file and keystore outside the repository; see [docs/building.md](docs/building.md).

## Credits and font licences

- **Inspiration:** Niagara Launcher. This is an independent, text-only launcher; no Niagara Launcher code or assets are included.
- **Design:** the Quiet design direction, colour/spacing notes and mockup sources are in [design/README.md](design/README.md).
- **Fonts:** Inter and Newsreader are bundled under the SIL Open Font License 1.1, with licence texts in [OFL-Inter.txt](app/src/main/assets/licenses/OFL-Inter.txt) and [OFL-Newsreader.txt](app/src/main/assets/licenses/OFL-Newsreader.txt). The four handwriting fonts (Patrick Hand, Dancing Script, Caveat and Reenie Beanie) are also under SIL OFL 1.1, with licence texts in [app/src/main/assets/licenses/](app/src/main/assets/licenses/) ([OFL-patrickhand.txt](app/src/main/assets/licenses/OFL-patrickhand.txt), [OFL-dancingscript.txt](app/src/main/assets/licenses/OFL-dancingscript.txt), [OFL-caveat.txt](app/src/main/assets/licenses/OFL-caveat.txt), [OFL-reeniebeanie.txt](app/src/main/assets/licenses/OFL-reeniebeanie.txt)).
- **Libraries:** Kotlin, AndroidX/Jetpack Compose and AndroidX Lifecycle, under their own open-source licences.
