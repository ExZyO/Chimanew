## Chimanew v2.6.89

### What's New (User-Friendly)
- **Full-Screen Cinematic Backgrounds Across Manga, Anime & Novels:** Opening any Manga, Anime, or Novel details page now renders your chosen Cinematic Blur or Ambient Glow backdrop smoothly across the entire screen with a seamless feathered fade from the top banner — plus smart auto-framing, banner blur, custom focal positioning, and the Centered Cover layout option.
- **Smoother, Faster Scrolling Everywhere:**
  - Removed spinning loading indicators and redundant per-card overhead across Manga and Anime library grids and Home shelves, so scrolling through large libraries feels noticeably smoother and uses less memory.
  - Home poster cards now decode artwork at the exact card size instead of oversized textures and stop checking storage repeatedly while you scroll.
- **Cleaner Full-Screen Cover Viewer:** Tapping a cover image on Manga or Anime details now hides or reveals the translucent dark-glass action pills so you can admire full-bleed artwork unobstructed, and fixed an image-loading crash when opening Anime covers full-screen.
- **Better Battery Life & Smarter Downloads:**
  - Fixed a background CPU spin while Manga or Anime downloads are running and made background downloads and sync jobs wait for a real network (or Wi-Fi when Wi-Fi-only is enabled) instead of waking up offline.
  - Downloading large chapters is faster on storage, skips wasted retries on permanently missing pages, and updates the progress notification smoothly without flooding the system.
- **Faster Reader Resume & Lighter Library Updates:**
  - Opening a chapter mid-way now starts prefetching right where you left off instead of starting from page 1, keeping a lean rolling page window ahead of your reading position.
  - Background library updates do fewer unnecessary tracker network checks upfront, and extension icon caching is now fully thread-safe alongside the fast cold-start extension loader.
- **Includes Everything From v2.6.88:** Bigger Home Hero Banner (Compact/Standard/Tall), elastic pull-to-stretch and crossfade swiping, smart subject auto-framing, banner blur and auto-rotate controls, and the full-screen Artwork Picker with direct URL paste and interactive pinch-to-zoom and drag Banner Repositioning.

### Technical Details
- **Background Jobs, Battery & Download Engine (Batch 2):**
  - `DownloadJob.kt` & `AnimeDownloadJob.kt`: Replaced tight `while (active)` busy-spin loop and leaked network-monitor coroutine with structured cancellation (`monitorJob.cancel()`) and `delay(300L)`; added WorkManager `Constraints` (`NetworkType.UNMETERED` when Wi-Fi-only is enabled, otherwise `NetworkType.CONNECTED`) and `BackoffPolicy.EXPONENTIAL`.
  - `Downloader.kt`: Snapshotted `tmpDir.listFiles()` once per chapter and passed the `Map<String, UniFile>` into `getOrDownloadImage` to eliminate $O(n^2)$ SAF directory scans; throttled `notifier.onProgressChange` to 450 ms intervals (always emitting on final page); skipped 3x retries on permanent HTTP 4xx failures (excluding 408/429).
  - `HttpPageLoader.kt`: Started initial page prefetch at `chapter.requestedPage` / `chapter.chapter.last_page_read` instead of index 0; bounded `canLoadAhead()` to `(index - 2)..(index + 12)`; routed `boostPage()` through deduped `launchLoadOnce(page, force = true)`.
  - `LibraryCompactGrid.kt`, `LibraryComfortableGrid.kt`, `LibraryList.kt`: Replaced per-card `produceState` IO `resolveArtwork` calls with synchronous `remember(...)` lookups against `ArtworkWaterfallRepository.getCached(...)` and remembered `MangaCover` instances.
  - `LibraryUpdateJob.kt`: Reduced pre-flight tracker probe cap from `.take(20)` to `.take(5)`.
  - `SyncDataJob.kt`: Added `NetworkType.CONNECTED` constraint on non-manual background sync jobs.
  - `ExtensionManager.kt` & `AnimeExtensionManager.kt`: Switched `iconMap` to `ConcurrentHashMap<String, Drawable>` for thread safety with deferred background extension loading.
- **UI Polish, Cinematic Details Parity & Cover Decoding (Batch 3):**
  - `MangaCover.kt` & `AnimeCover.kt`: Replaced `SubcomposeAsyncImage` + per-tile `CircularProgressIndicator` with direct `AsyncImage` inside a single `Box`, keyed `loadState` (`remember(data) { mutableIntStateOf(0) }`), and centered error icon overlay on load failure.
  - `MangaCoverDialog.kt` & `AnimeCoverDialog.kt`: Added tap-to-toggle `AnimatedVisibility` around floating bottom controls, translucent dark-glass `ActionsPill` styling (`Color(0xCC121216)` + subtle white border), and fixed `AnimeCoverDialog` bitmap copy to use `ARGB_8888` instead of `Bitmap.Config.HARDWARE`.
  - `AnimeScreen.kt`, `AnimeInfoHeader.kt`, `NovelDetailScreen.kt`, `NovelInfoHeader.kt`: Added `AnimeDetailsCinematicBackgroundContainer` and `NovelDetailsCinematicBackgroundContainer` behind transparent `Scaffold`s, plus bounded Coil 3 hero requests, `Modifier.featherArtwork`, smart + manual framing (`animeBannerFocalX/Y/Zoom`, `novelBannerFocalX/Y/Zoom`), banner blur, and Mode 3 (`detailsPageLayout == 3`) Centered Cover support.
  - `NuvioMangaCard.kt`: Hoisted `RoundedCornerShape`, `ColorPainter`, and bottom scrim `Brush`; memoized `coverCache.hasCustomCover(item.mangaId)` per item; bounded Home card image decoding via `rememberBoundedArtworkRequest` sized to card slot bounds (`Scale.FILL`, `Precision.INEXACT`).
- Bumped `versionCode` to `20689` and `versionName` to `2.6.89`.
