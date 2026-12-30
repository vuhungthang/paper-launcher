# Paper Launcher
Paper is a calm, text-only Android home screen: the date, a small handwritten mark and up to six favorites, with no icons, folders, widgets or network access.

| Mono, light | Mono, dark | Paper, light | Paper, dark |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home-mono-light.png" width="200" alt="Home screen in Mono light with the date Tuesday, December 29, a handwritten mark and six favorite apps."> | <img src="docs/screenshots/home-mono-dark.png" width="200" alt="Home screen in Mono dark with the date Tuesday, December 29, a handwritten mark and six favorite apps."> | <img src="docs/screenshots/home-paper-light.png" width="200" alt="Home screen in Paper light with the date Tuesday, December 29, a handwritten mark and six favorite apps."> | <img src="docs/screenshots/home-paper-dark.png" width="200" alt="Home screen in Paper dark with the date Tuesday, December 29, a handwritten mark and six favorite apps."> |

Screenshots are untouched captures from version 1.4 on an Android emulator with System UI demo mode enabled.

## Why

I wanted fewer distractions on my phone: no icons, no badges, no feed, just the date and the handful of apps I use most. I also wanted a home screen I could shape to my own taste, and the challenge of making one myself. The idea was inspired by Niagara Launcher.

## What it does

- **Home screen.** Weekday and date in Newsreader, a small handwritten mark, and up to six favorites as text only — no icons, dividers or unread dots. Dates and weekday names use the device locale.
- **Favorites.** First run offers up to six defaults that are actually installed; you can add, remove, replace and reorder them. Six are shown and up to twelve remembered, so a temporarily unavailable app returns in its place.
- **Marginalia home mode.** Version 1.3 adds a Settings Home toggle (Favorites/Marginalia, Favorites by default); Marginalia hides favorites without losing the saved ones and shows one daily quote from 87 built-ins, including Vietnamese quotes, or custom quotes added in Settings. Version 1.4 fits every quote in full instead of truncating, stepping down in size so even extreme lengths stay on screen at 200% font.
- **Settings.** Version 1.4 redesigns Settings as a Book Index cover whose summary rows open focused chapters: Home, Quotes (in Marginalia mode) or Favorites (in Favorites mode), Appearance, and Header (clock and calendar). The Quotes chapter adds Next quote, which advances the active quote pool by one and saves the offset, plus Add quote and Delete quote with full previews.
- **All apps and search.** Swipe up on the home background to open all apps; inline search ignores case, accents and extra whitespace and orders results best match first (exact name, then prefix, then a later word, then contained) in one flat list, while the empty-query list stays grouped by letter. Apps update without a restart, work-profile apps launch in their own profile, and Paper does not list itself.
- **Edge alphabet.** Drag the edge strip (right in LTR, mirrored in RTL) to scrub A–Z plus `#` with a light haptic tick per letter; releasing leaves the list open. Accented and Vietnamese letters sort under their base letter.
- **Gesture navigation.** The alphabet strip is a system gesture exclusion area, so vertical scrubs along it do not trigger Back; Back works outside the strip and does nothing on plain home.
- **Long press and styles.** Long-press any app for App info, Uninstall (hidden for system apps) and favorite toggle. Mono (default) and Paper each follow system light/dark for four looks.
- **Home header choices.** Clock: None, Digital, Words or Analog; Calendar: Full, Short, Week or Month; Lettering: Print, Patrick Hand, Dancing Script, Caveat or Reenie Beanie. Handwriting changes only the home header, not app names, search, menus or the All apps header.

Detailed behavior and code references are in [the details document](docs/details.md).

| Patrick Hand | Dancing Script | Caveat | Reenie Beanie |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home-handwriting-patrick.png" width="200" alt="Home screen in Paper light with the date in Patrick Hand and app names in Inter."> | <img src="docs/screenshots/home-handwriting-dancing.png" width="200" alt="Home screen in Paper light with the date in Dancing Script and app names in Inter."> | <img src="docs/screenshots/home-handwriting-caveat.png" width="200" alt="Home screen in Paper light with the date in Caveat and app names in Inter."> | <img src="docs/screenshots/home-handwriting-reenie.png" width="200" alt="Home screen in Paper light with the date in Reenie Beanie and app names in Inter."> |

| All apps | Digital clock, Week calendar | Marginalia |
|:---:|:---:|:---:|
| <img src="docs/screenshots/all-apps-paper.png" width="250" alt="All apps in Paper light with a compact date, search field and apps grouped under letters C to G."> | <img src="docs/screenshots/home-clock-calendar.png" width="250" alt="Home in Paper light with a digital clock, a week calendar and today underlined."> | <img src="docs/screenshots/home-marginalia-paper.png" width="250" alt="Home in Paper light in Marginalia mode showing the daily quote by Simone Weil."> |

| Settings (Book Index) | Quotes chapter |
|:---:|:---:|
| <img src="docs/screenshots/settings-book-index.png" width="250" alt="Book Index Settings cover in Paper light with summary rows for Home, Quotes, Appearance and Header."> | <img src="docs/screenshots/settings-quotes.png" width="250" alt="Quotes chapter in Paper light showing today's quote card, Next quote button and custom quote fields."> |

## How it was made

I collaborated with AI agents to make it: I made the design decisions and tested it on my phone, and they helped write the code.

## Technical points

- **Kotlin and Jetpack Compose.** One `:app` module, one Compose activity, minSdk 31, targetSdk 36 and JVM 17. ([app/build.gradle.kts](app/build.gradle.kts))
- **No network permission.** The manifest requests only `REQUEST_DELETE_PACKAGES` for the system uninstaller and no `INTERNET`. ([AndroidManifest.xml](app/src/main/AndroidManifest.xml))
- **Saving and loading.** Favorites save atomically to a primary and backup file in a tolerant versioned format; settings writes are serialized and coalesced off the main thread. ([FileFavoriteStorage.kt](app/src/main/java/app/paper/launcher/platform/FileFavoriteStorage.kt))
- **Performance work.** App loading, sorting and grouping run off the main thread; search filters precomputed keys; lists use `LazyColumn`; the paper grain is a cached bitmap. ([LauncherViewModel.kt](app/src/main/java/app/paper/launcher/ui/LauncherViewModel.kt))
- **Tests.** 339 JUnit 4 tests in 30 files pass for debug and release variants on the JVM. ([app/src/test/java/app/paper/launcher/](app/src/test/java/app/paper/launcher/))
- **Accessibility and RTL.** 48 dp targets, TalkBack labels and actions, and tested body contrast of at least 4.5:1; RTL mirrors the edge strip and calendar columns. ([AccessibilityLabels.kt](app/src/main/java/app/paper/launcher/core/AccessibilityLabels.kt))

## Build, test and run

Use JDK 21 and an Android SDK with platform 36 and build-tools 36.0.0 (no secrets or `local.properties`). Run `./gradlew --no-daemon --max-workers=2 test`, `./gradlew --no-daemon --max-workers=2 assembleDebug lint`, or `./gradlew --no-daemon --max-workers=2 -Ppaper.allowUnsignedRelease=true assembleRelease`; install with `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Signing and wrapper details: [docs/building.md](docs/building.md).

## Status and limits

- A personal project, not on any app store.
- Android 12+ (`minSdk` 31) for phones; no widgets, folders, app icons, icon packs, pages, shortcuts, unread dots or cloud backup. Release signing needs your own external keystore.
- UI text is English; dates, weekdays and calendar grids follow the device locale. The Words clock is English-only (falls back to Digital), handwriting falls back to Print when a font lacks characters, and edge-alphabet gesture protection falls back to the bottom 200 dp if a system clamps it.

## Credits and font licenses
- **Design and inspiration:** Quiet design files are in [design/README.md](design/README.md); the idea was inspired by Niagara Launcher, and this project contains no Niagara Launcher code or assets.
- **Fonts:** Inter, Newsreader, Patrick Hand, Dancing Script, Caveat and Reenie Beanie are under the SIL Open Font License 1.1; license texts are in [app/src/main/assets/licenses/](app/src/main/assets/licenses/).
- **License:** Code is under the MIT License (see [LICENSE](LICENSE)); bundled fonts are under their own SIL OFL 1.1 licenses.
