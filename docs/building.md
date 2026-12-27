# Building and release notes

See the main [README](../README.md) for the short build, test and run steps.

## Release builds

Release builds enable R8 (`isMinifyEnabled = true`) and resource shrinking
(`isShrinkResources = true`); debug builds are unchanged. `app/proguard-rules.pro` keeps
only rules proven necessary (currently none beyond AndroidX/Kotlin consumer rules and the
manifest-generated activity keeps); the bundled fonts and `assets/licenses/` survive
shrinking.

## Release signing (external file only)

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

## Build, test, lint command

```bash
export ANDROID_HOME="<path to Android SDK>"
export JAVA_HOME="<path to JDK 21>"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew --no-daemon --max-workers=2 -Ppaper.allowUnsignedRelease=true assembleDebug assembleRelease test lint
```

The `-Ppaper.allowUnsignedRelease=true` opt-in is required only for the release APK when
no signing source is configured; `assembleDebug`, `test` and `lint` run without it.

## Gradle wrapper and pinned versions

The Gradle wrapper (Gradle 8.11.1) uses the official distribution URL and SHA-256 checksum
in `gradle-wrapper.properties`; the wrapper was checked with `sha256sum` and by running
the builds:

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
