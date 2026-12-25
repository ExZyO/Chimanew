## Chimanew v2.6.93

### What's New (User-Friendly)
- **Built-In Invisible-Bug Catchers for Debug Builds (Zero Slowdown in Release):** Added a complete set of silent health checks strictly inside the side-by-side Debug APK (`Chimanew Debug`), while keeping your normal Release APK 100% untouched and fast:
  - **Main-Thread & Resource Watchdog:** Watches every screen in the background and logs the exact spot if anything accidentally reads files, touches the network, or leaves a database/resource open on the screen-drawing thread.
  - **Automatic Memory Leak Detector:** Automatically checks screens and popups after you close them and pops up a notification if anything stays stuck in memory instead of cleaning up.
  - **Live Image Cache & Duplicate Network Health Logs:** Clearly records whether covers, banners, and backdrops loaded instantly from memory, from disk, or over the network, and flags duplicate requests to the same web address within 2 seconds or slow/failing requests — viewable right inside the in-app Diagnostics log viewer and Debug logcat.
- **Automated Tests, Code Scanning & Side-by-Side Debug APK on Every Update:** Every update now runs automated logic checks and Android code-quality scanning automatically in the cloud before shipping, and publishes a fresh side-by-side **Chimanew Debug** APK pre-release alongside the main Release APK so you can test with full watchdogs without replacing your main app.
- **Cleaner, Faster-to-Maintain Manga Details Screen:** Split the giant Manga Details header screen into smaller, focused building blocks (ratings badges, action bar, expandable description & tags, title layouts, and main hero header) — keeping the exact same look and feel while making future improvements faster and safer, and ensuring every legacy cover layout also displays instantly without fade-in flicker.

### Technical Details
- **Debug-Only Watchdogs & Telemetry (Zero Overhead in Release):**
  - `app/build.gradle.kts`: Enabled `debugImplementation(libs.leakcanary.android)` (`2.14`) strictly on `debug` builds.
  - `ChimanewDebugWatchdog.kt`: Installed Android `StrictMode.ThreadPolicy` (disk reads/writes, network, custom slow calls, unbuffered IO) and `StrictMode.VmPolicy` (leaked SQLite objects, closables, activities, registrations, file URI exposure) with log-only + API 28+ background-executor `penaltyListener` forwarding to `ChimanewDiagnostics` (`DiagnosticCategory.HEALTH`), gated strictly by `BuildConfig.DEBUG` in `App.onCreate()`.
  - `ChimanewDebugWatchdog.kt` & `App.kt`: Added `ChimanewImageTelemetryEventListener` (`coil3.EventListener`) and `ImageCacheHealthCounters` attached in `App.newImageLoader()` only when `BuildConfig.DEBUG`, logging `[RAM_HIT]`, `[DISK_HIT]`, `[NET_FETCH]`, `[IMG_ERR]`, decode dimensions, elapsed ms, and running RAM hit-rate totals.
  - `DebugNetworkHealthInterceptor.kt` & `NetworkHelper.kt`: Added debuggable-only OkHttp interceptor backed by `DebugNetworkHealthTracker` to detect duplicate `(method, url)` requests within 2,000ms (`[DUP_NET]`), slow calls >= 3,000ms (`[SLOW_NET]`), and HTTP 4xx/5xx or `IOException` failures (`[ERR_NET]`), wired to `ChimanewDiagnostics` via `NetworkHelper.debugHealthSink`.
  - `ChimanewDiagnostics.kt`, `ChimanewPreferences.kt`, `ChimanewDiagnosticLogViewerScreen.kt`, `SettingsNuvioDiagnosticsScreen.kt`: Added `DiagnosticCategory.HEALTH` and `ChimanewDiagnostics.logHealth(...)` (always active in `BuildConfig.DEBUG`, opt-in in Release).
- **Modularization of `MangaInfoHeader.kt` (2,420 lines -> 5 focused modules):**
  - Extracted `MangaInfoRatings.kt` (`CommunityRatingBadge`, `NuvioRatingBadgeItem`, `BrandStyle`), `MangaInfoActionRow.kt` (`MangaActionRow`, `MangaActionButton`), `MangaInfoDescription.kt` (`ExpandableMangaDescription`, `MangaSummary`, `descriptionAnnotator`), and `MangaInfoTitles.kt` (`MangaAndSourceTitlesLarge`, `MangaAndSourceTitlesNuvioHero`, `MangaAndSourceTitlesCanvasStack`, `MangaAndSourceTitlesSmall`, `MangaContentInfo`), reducing `MangaInfoHeader.kt` to 1,115 lines and disabling cover `crossfade` across all title variants.
- **Automated Unit Tests & Updater Hardening:**
  - `ReleaseServiceImpl.kt`: Added `ReleaseServiceImpl.selectDownloadLink(...)` filtering out `*debug*.apk` assets so stable auto-updates never pick a debug APK.
  - Added JUnit 5 test suites: `DebugNetworkHealthTrackerTest.kt`, `ImageCacheHealthCountersTest.kt`, `ChimanewDetailsNavigationContextTest.kt`, `CategoryArtworkRuleTest.kt`, and `ReleaseServiceDownloadLinkTest.kt`.
- **CI Quality Gates & Side-by-Side Debug Pipeline (`.github/workflows/build_release_apk.yml`):**
  - Added `./gradlew testReleaseUnitTest -PtargetAbi=arm64-v8a` before building and publishing Release APKs.
  - Added parallel `debug-and-lint` job running `./gradlew assembleDebug -Pchimahon.debugAbi=arm64-v8a`, `./gradlew :app:lintDebug`, uploading the HTML/XML lint report and Debug APK artifacts, and publishing `chimanew-dev-debug.apk` to the `debug-latest` GitHub pre-release.
- Bumped `versionCode` to `20693` and `versionName` to `2.6.93`.
