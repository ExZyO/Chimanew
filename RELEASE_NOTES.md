# Chimanew v2.7.1

## What's New (User-Friendly)

### Eliminated Startup Freezes & Infinite Home / Library Loading Stalls
- **Fixed 18+ second startup freeze across the entire app:** Previously, the once-a-day novel plugin update check ran blocking internet and disk reads directly on the screen-drawing thread at startup, freezing Home, Library, and taps for nearly 19 seconds whenever GitHub was slow or offline. It now runs strictly in the background after the app finishes opening, with fast timeouts so it can never freeze the UI again.
- **Fixed 65+ second Home loading spinner (instant offline & slow-Wi-Fi startup):** Previously, the Home screen waited for two back-to-back online AniList Trending requests to finish before showing your Hero banner, Continue Reading, or Library shelves — leaving Home stuck on a loading spinner for over a minute whenever the internet was slow or unavailable. Home now renders immediately from your phone's local database and cached trending lists, refreshing trending shelves quietly in the background when online.
- **Removed extra cold-start main-thread storage stalls:** Moved local novel folder lookup and anime cover cache directory initialization off the startup UI thread for faster, smoother opening straight into Home and Library.

---

## Technical Details

- `NovelPluginManager.kt` & `MainActivity.kt`: Moved `NovelPluginManager.refresh()`, `install()`, `uninstall()`, and constructor disk-cache loading (`pluginsDir`, `registryFile`, `indexCacheDir`) strictly onto `Dispatchers.IO` with a fast-fail OkHttp client (`connect=5s`, `read=8s`, `call=12s`) and proper `.use {}` response closing; deferred `MainActivity`'s startup extension/novel-plugin update checks by `2.5s`/`3.0s` inside `withIOContext`. Eliminates the verified `18,876ms` Davey / `2,242` skipped-frame main-thread freeze.
- `DiscoveryRepository.kt` & `ChimanewHomeScreenModel.kt`: Converted `DiscoveryRepository` to async IO disk load + `StateFlow<DiscoverySnapshot>` stale-while-revalidate with fast-fail client (`4s/5s/6s`), single-flight `AtomicBoolean` guard, `60s` failure backoff, and `AnilistCoverRepository.isGlobalRateLimited()` check. Updated `buildMangaFlow()`, `buildAnimeFlow()`, and `buildNovelFlow()` to combine `discoveryRepository.discoveryState` without awaiting network calls, eliminating the `65s+` (`35.2s + 30.1s`) Home loading stall.
- `App.kt` & `AnimeCoverCache.kt`: Moved `LocalNovelFiles.publicRoot(this@App)` inside the existing `Dispatchers.IO` startup coroutine and changed `AnimeCoverCache.cacheDir` / `customCoverCacheDir` to `by lazy` with non-blocking `hasCustomCover` pre-index guard.
- `DiscoveryStaleWhileRevalidateTest.kt`: Added JUnit 5 unit tests covering TTL freshness, failure backoff, force-refresh, and global AniList rate-limit gating.
