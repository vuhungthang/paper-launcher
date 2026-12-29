# Paper Launcher, version 1

A calm, original Android home screen for daily use on a Pixel 7. Personal use, offline. It must not use Niagara Launcher's name, code or assets.

## Platform
- Kotlin, Jetpack Compose, one `:app` module. minSdk 31, compileSdk and targetSdk 36, JVM 17.
- Known working versions: Gradle 8.11.1 (wrapper), AGP 8.10.1, Kotlin 2.1.20 with the Compose plugin, Compose BOM 2025.05.01, activity-compose 1.10.1.
- Application id `app.paper.launcher`, label "Paper". Few dependencies. No INTERNET permission, analytics or network use.
- Only normal permissions, and only when a listed feature needs them. No QUERY_ALL_PACKAGES, notification access, storage or accessibility service.

## Requirements
1. **Home app.** Can be chosen as the default home app. Pressing Home returns to the plain home screen from any state inside the app (all apps, search, menus, settings). Back on the home screen does nothing.
2. **Home screen.** Matches `design/`: current weekday and date, the small handwritten mark, up to six favorites as text only, no icons, no dividers. The date follows midnight, time, time zone and locale changes without a restart. No unread dot in version 1. In version 1.3 the Settings Home toggle switches Favorites/Marginalia (Favorites by default); Marginalia is a zero-favorites home mode that preserves saved favorites and shows one daily quote from 87 built-ins, including Vietnamese quotes, or custom quotes added in Settings. In version 1.4 quotes are never truncated, fitting in full even at 200% font; the Settings Quotes chapter adds a Next quote button that saves its offset plus Add quote and Delete quote; and Settings is a Book Index with focused chapters: Home, Favorites or Quotes, Appearance, and Header.
3. **Favorites.** First run picks up to six sensible defaults that exist on the device (phone, messages, camera, maps, music, notes or close equivalents) and never shows an app that is not installed. The user can add, remove, replace and reorder them. The choice survives process death, reboot and app update. Damaged or missing saved data must never stop the home screen from opening. A favorite whose app is uninstalled disappears without a crash; one that is temporarily unavailable or being updated is not lost.
4. **Edge alphabet.** Touching the right edge fades the alphabet in. Sliding selects a letter with a light haptic tick, and the list shows ALL installed launchable apps at that letter, continuing to neighbouring letters. Releasing leaves the list open so an app can be tapped; the alphabet fades out. Letters without apps are handled gracefully. Names starting with digits, symbols or accented and non-Latin letters stay reachable; accented Latin letters, including Vietnamese, sort under their base letter (Đ under D).
5. **Gesture navigation.** The edge alphabet must work with Android gesture navigation, where the right edge is also the system Back gesture. State the chosen approach and its limits.
6. **All apps and search.** The full list can also be opened by swiping up on the home screen. It has a simple search that ignores case and accents and ranks results best match first (exact name, then name prefix, then a later word starting with the query, then the query contained elsewhere) in one flat list; with no query the list keeps its letter grouping. The list updates when apps are installed, removed, changed, enabled or disabled, without a restart. Work-profile apps are listed and launch in the right profile when a profile exists. The launcher does not list itself.
7. **Long press** on any app name offers App info, Uninstall (through the system's own confirmation; hidden or harmless for system apps) and Add to or Remove from favorites.
8. **Styles.** Two styles: Mono (pure black and white) and Paper (warm). Default is Mono. Both follow the system light and dark setting, so there are four looks. One simple switch, reachable by long-pressing empty space on the home screen, changes the style at once and is remembered. That same place holds favorite editing and a link to the system's default home app setting. No other settings.
9. **Look.** Colors, fonts, sizes, weights and spacing follow `design/README.md` and the images. Newsreader and Inter are bundled with their licenses. Paper grain is barely visible, or absent if it costs performance. Edge to edge, with status and navigation bar icons readable in all four looks. Nothing hides under the camera hole or gesture bar.
10. **Motion.** Quick and quiet, about 160 ms, no bounce. Respects the system's remove-animations setting.
11. **Robustness.** Launching an app that has just disappeared shows a quiet message, never a crash. No blocking work on the main thread. The home screen shows at once from saved data while the app list loads. Rotation, font scaling to 200%, small screens and long app names do not break or hide anything essential.
12. **Accessibility.** Touch targets at least 48dp. TalkBack can open every app, reach all apps without the edge gesture, and use the long-press actions. Body text contrast at least 4.5:1.

## Left out of version 1
Unread dots, widgets, folders, pages, icon packs, icons, shortcuts, wallpaper features, backup, tablets, translations.

## Done means
- `./gradlew assembleDebug test lint` passes from a clean checkout, with ANDROID_HOME given by the environment and no secrets; 339 JUnit 4 tests in 30 files.
- Unit tests cover sorting and letter grouping, search, first-run defaults, favorites saving with damaged data, and favorites when apps disappear.
- `README.md` explains how to build, install, set as home app, and get the old home screen back if something goes wrong.
