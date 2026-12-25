## Chimanew v2.6.93

### What's New (User-Friendly)
- **Truly Preloaded, Zero-Flash Details Swiping:** Swiping left or right between entries on Manga and Anime details pages now preloads the full neighbor entry ahead of time (exact cover art including custom covers, wide banner, ratings, status and source, action buttons, synopsis, genres, and chapter/episode count). You will no longer see gray placeholder bars, a cover swap mid-swipe, or a light loading flash when releasing a swipe.
- **Seamless Scrolling Details Top Bar (Matches OmniTrack):** Removed the thin white outline at the bottom of the scrolling Details top bar, aligned the blurred top-bar backdrop to the full edge-to-edge screen height so it blends invisibly into the background theme, and delayed the sticky bar fade-in until after the hero banner scrolls away so the title bar area no longer expands early when scrolling.
- **Cleaner Visual Settings Previews:** Removed the white outline borders from the visual preview cards in Appearance and Home Hero settings for a cleaner, seamless look.
- **Built-In Invisible-Bug Catchers for Debug Builds (Zero Slowdown in Release):** Added a complete set of silent health checks strictly inside the side-by-side **Chimanew Debug** APK while keeping your normal Release APK 100% untouched and fast:
  - **Main-Thread & Resource Watchdog:** Logs the exact spot if anything accidentally reads files, touches the network, or leaks a database/resource on the screen-drawing thread.
  - **Automatic Memory Leak Detector:** Checks screens and popups after closing and alerts if anything stays stuck in memory.
  - **Live Image Cache & Duplicate Network Health Logs:** Records RAM/disk/network cache hits and misses for covers and banners, and flags duplicate requests to the same URL within 2 seconds or slow/failing requests.
- **Automated Tests, Code Scanning & Side-by-Side Debug APK on Every Update:** Every cloud build now runs automated logic tests and Android code-quality scanning automatically and publishes a fresh side-by-side **Chimanew Debug** APK pre-release alongside the main Release APK.
- **Cleaner, Modular Manga Details Header:** Split the oversized Manga Details header into focused modular components while keeping the exact same look and feel.

### Technical Details
- **Full Sibling Details Preload & Frame-0 State Seeding:**
  - Added `ChimanewDetailsPreloadCache.kt` (`LruCache` max 12 entries, 45s TTL) to preload adjacent Manga (`Manga`, `Source`, `Chapter`s, scanlators, `Track` counts, `MergedMangaData`, `FlatMetadata`, `hasCustomCover()`, community ratings, exact `coverModel`, bounded wide banner, and exact-key blurred backdrop) and Anime siblings in the background.
  - Updated `ChimanewDetailsSwipeNavigation.kt`: replaced gray skeleton placeholder bars in `SiblingDetailPreviewCard` with real preloaded Details content (exact cover model respecting `hasCustomCover()`, `CommunityRatingBadge`, status/source line, action icons, feathered description snippet, genre tags, and chapter/episode count) and aligned `backdropKey` to `manga_cover_<id>_<lastMod>` / `anime_cover_<id>_<lastMod>`.
  - Updated `MangaScreenModel.kt` and `AnimeScreenModel.kt`: synchronously seed `mutableState.value = State.Success(...)` on Frame 0 from `ChimanewDetailsPreloadCache` during `init` and preserve `trackingCount`/`hasLoggedInTrackers` across the initial SQLite sync update to eliminate the Loading state flash and late pop-in.
  - Updated `MangaScreen.kt` (`DetailsCinematicBackgroundContainer`) to respect `manga.hasCustomCover()` when resolving backdrop and ambient glow cover models.
- **Seamless Details Toolbar & Clean Visual Settings Tiles:**
  - `MangaToolbar.kt` & `EntryToolbar.kt`: Removed the `0.5.dp` white bottom divider lines and switched the top-bar blurred backdrop height from `LocalConfiguration.current.screenHeightDp` to full edge-to-edge `LocalWindowInfo.current.containerSize.height` so the top bar aligns sub-pixel-exact with the full-screen `ArtworkBackdrop`.
  - `MangaScreen.kt` & `AnimeScreen.kt`: Raised the sticky top-bar background reveal threshold from `80f` px to `220.dp` (matching OmniTrack's `heroCollapseThresholdPx`) so scrolling does not prematurely expand/draw a bar over the hero banner.
  - `ChimanewVisualSettingsPreviews.kt`: Removed the `0.6.dp` white inner thumbnail border, unselected `0.8.dp` tile border, and harsh white wireframe stroke on style 4.
- **Debug-Only Watchdogs & Telemetry (Zero Overhead in Release):**
  - `app/build.gradle.kts`: Enabled `debugImplementation(libs.leakcanary.android)` (`2.14`) strictly on `debug` builds.
  - `ChimanewDebugWatchdog.kt`, `DebugNetworkHealthInterceptor.kt`, `NetworkHelper.kt`, `App.kt`, `ChimanewDiagnostics.kt`: Installed `StrictMode` (Thread + VM, log + API 28+ listener), Coil 3 `EventListener` cache-hit telemetry (`[RAM_HIT]`/`[DISK_HIT]`/`[NET_FETCH]`/`[IMG_ERR]`), and debuggable-only OkHttp duplicate-request (`< 2s`), slow-call (`>= 3s`), and HTTP error telemetry routed into `DiagnosticCategory.HEALTH`.
- **Modularization, Unit Tests & CI Pipeline:**
  - Split `MangaInfoHeader.kt` (2,420 lines -> 1,115 lines) into `MangaInfoRatings.kt`, `MangaInfoActionRow.kt`, `MangaInfoDescription.kt`, and `MangaInfoTitles.kt`.
  - Fixed pre-existing `ChapterRecognition.parseChapterNumber` failure caught by automated tests (`Number after manga title with chapter in chapter title case`).
  - Hardened `ReleaseServiceImpl.selectDownloadLink` to exclude `*debug*.apk` assets from release auto-updates.
  - Added 5 JUnit 5 test suites (`DebugNetworkHealthTrackerTest`, `ImageCacheHealthCountersTest`, `ChimanewDetailsNavigationContextTest`, `CategoryArtworkRuleTest`, `ReleaseServiceDownloadLinkTest`).
  - Upgraded `.github/workflows/build_release_apk.yml` to run `./gradlew testReleaseUnitTest` before publishing Release, plus a parallel `debug-and-lint` job running `assembleDebug`, `:app:lintDebug`, and publishing `chimanew-dev-debug.apk` to the `debug-latest` pre-release.
- Version `2.6.93` (`versionCode = 20693`).
