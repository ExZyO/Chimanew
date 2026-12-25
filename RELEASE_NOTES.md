## Chimanew v2.6.94

### What's New (User-Friendly)
- **Fixed Anime Library Crash:** Fixed a crash that could happen when opening the Anime Library if a saved layout preference came back empty or unexpected.
- **Smoother Scrolling & ~80% Fewer Hidden Main-Thread Disk Checks:** Eliminated hundreds of hidden phone-storage checks that were firing on the screen-drawing thread whenever manga cards or details checked for custom covers, and moved AniList cache loading off the main thread at startup.
- **Smoother Full-Screen Cover Viewer:** Fixed a brief stutter when tapping a cover to view it full-screen by avoiding slow pixel copies out of graphics memory on the main thread.
- **Smarter Network Protection (ComicK & AniList):**
  - Added an automatic 5-minute pause when ComicK's artwork server is unreachable instead of burning 4 seconds waiting on every entry.
  - Throttled concurrent AniList background artwork lookups and skipped new queries while rate-limited so scrolling through your library stops triggering bursts of AniList rate-limit errors.
- **Cleaner Debug Duplicate-Request Counter:** Excluded encrypted DNS lookups and distinct GraphQL queries from the Debug duplicate-request alert so Debug logs only highlight real duplicate requests.

### Technical Details
- **Crash Fix (`AnimeLibraryPager.kt`):** Guarded `when (safeDisplayMode)` with an `else` fallback to `AnimeLibraryCompactGrid` so a null or unexpected `LibraryDisplayMode` value can never throw `kotlin.NoWhenBranchMatchedException`.
- **Main-Thread Disk I/O Elimination (`Manga.kt`, `CoverCache.kt`, `AnilistCoverRepository.kt`):**
  - Updated `Manga.hasCustomCover()` to delegate to `coverCache.hasCustomCover(id)` (backed by an in-memory `customCoverNames` set indexed on `Dispatchers.IO`) instead of calling `File.exists()` directly on the main thread (eliminated 674 StrictMode `DiskReadViolation` hits across two capture runs).
  - Made `CoverCache.cacheDir` and `CoverCache.customCoverCacheDir` lazy and avoided synchronous `File.exists()` before initial IO indexing finishes.
  - Moved `AnilistCoverRepository.loadFromDisk()` off the constructor thread into `scope.launch` (`Dispatchers.IO`).
- **Full-Screen Cover Hardware Bitmap Fix (`MangaCoverDialog.kt`):** Added `.allowHardware(false)` on the `ImageRequest.Builder` before `src?.copy(...)` to eliminate StrictMode `CustomViolation: attempt to read pixels from hardware bitmap`.
- **Network Circuit Breaker & Rate-Limit Pacing (`OmniArtworkExtraProviders.kt`, `AnilistCoverRepository.kt`):**
  - Added a 5-minute circuit breaker (`comickBlockedUntilMs` after 2 consecutive failures/timeouts) on `api.comick.io` in `OmniArtworkExtraProviders.fetchComickCovers`.
  - Added `requestSemaphore = Semaphore(2)` and immediate `if (isRateLimited()) return null` fast-skip in `AnilistCoverRepository.fetchByTitle` and `fetchByMalId` to prevent coroutine stampedes into HTTP 429s.
- **Debug Telemetry Signal Cleanup (`DebugNetworkHealthInterceptor.kt`, `DebugNetworkHealthTrackerTest.kt`):**
  - Filtered `/dns-query` (DoH) and GraphQL `POST` endpoints out of `[DUP_NET]` duplicate detection and added unit test coverage in `DebugNetworkHealthTrackerTest`.
- Bumped `versionCode` to `20694` and `versionName` to `2.6.94`.
