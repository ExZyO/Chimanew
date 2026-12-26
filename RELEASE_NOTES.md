# Chimanew v2.6.99

## What's New (User-Friendly)

### Bannerless Entries Keep Their Big Cover After Swiping (No Shrink)
- **Fixed solo-cover shrink on entries without a banner:** Previously, swiping onto an entry that has no wide banner showed the big centered cover while dragging, then shrunk it down into a smaller side-by-side cover the moment you let go (for example on entries like *Erica: Chinguga Naege Jipchakal Ttae*).
- Manga and Anime entries without a wide banner now consistently keep their large centered cover presentation both mid-swipe and once settled, across every Details layout style.

### Stopped Silent Background Art Crawling & AniList Rate-Limit Timeouts
- **No more silent background artwork lookups for unopened library titles:** Previously, opening or refreshing your Library quietly crawled all 11 external artwork websites in the background for every uncached entry you hadn't even opened yet. That burned through AniList's strict per-minute request limit, causing bursts of HTTP 429 errors, duplicate requests, and slow/timed-out AniList tracker refreshes on Details pages.
- Full multi-source artwork fetching now runs only on demand when you actually open an entry's Details page or open Choose Cover / Choose Banner (plus only uncached top Hero items on Home).
- **Shared non-blocking AniList cooldown shield:** All AniList artwork providers now share one global rate-limit timer and fail fast immediately during cooldown instead of stalling network connections for up to 65 seconds, keeping your real AniList tracker sync fast and reliable.

---

## Technical Details

- `MangaInfoHeader.kt` & `AnimeInfoHeader.kt`: Computed `val isSoloCover = isBannerDisabled || effectiveArtworkModel == null` (and `chosenArtworkModel == null` for Anime) in portrait mode and routed `isSoloCover || detailsPageLayout == 0 || detailsPageLayout == 3` to `MangaAndSourceTitlesNuvioHero` / `AnimeAndSourceTitlesNuvioHero` with `isSoloCover = isSoloCover`, keeping the 172.dp centered solo-cover layout consistent with `ChimanewDetailsSwipePreview` regardless of `detailsPageLayout`.
- `LibraryScreenModel.kt`: Retained lightweight batched AniList ID/MAL lookups (`fetchBatch`, `fetchBatchByMalIds` — 50 IDs per request) and removed the unbounded `libraryData.favorites.forEach { waterfallRepo.resolveArtwork(...) }` loop that triggered 11-provider crawls for unopened library entries.
- `ChimanewHomeScreenModel.kt`: Guarded top-5 hero waterfall resolution with `artworkWaterfallRepository.getCached(...) == null` so cached hero entries skip redundant calls.
- `AnilistCoverRepository.kt` & `OmniArtworkExtraProviders.kt`: Added process-wide `globalRateLimitedUntil` companion shield (`isGlobalRateLimited`, `markGlobalRateLimited`), replaced blocking `Thread.sleep(65_000L)` inside `aniListClient`'s OkHttp interceptor with fast-fail `IOException("AniList rate-limit cooldown active")`, and wired `fetchAniListAdaptationBanners` into the shared cooldown state.
- `AnilistRateLimitShieldTest.kt`: Added JUnit 5 unit tests verifying global cooldown activation, expiry, non-shrinking max deadline, and `[1s..65s]` clamping.
