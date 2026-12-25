## Chimanew v2.6.92

### What's New (User-Friendly)
- **Zero-Flash Details Swiping (Instant Title, Cover & Backdrop):** Fixed the screen flash and delayed pop-in when swiping left or right between entries on Manga and Anime details pages. Swiping now hands off seamlessly to the next title without a black loading spinner or double slide animation, while pre-loading adjacent covers, wide banners, and blurred backdrops in memory so everything renders immediately on Frame 0.
- **Much Faster, Live-Streaming Artwork Picker (Like OmniTrack):** Covers and banners now appear in the Artwork Picker in a fraction of a second instead of waiting 30+ seconds for the slowest source. Cached art appears immediately, fast sources (AniList, MyAnimeList, MangaDex, Kitsu) stream right into the grid as they arrive with a subtle top progress bar, slow or unreachable hosts now time out cleanly after 4.5 seconds, and Kitsu now returns all matching covers and wide banners (up to 5 results) instead of only the first match.
- **Leaner Cold-Start Memory Footprint:** Prevented the native dictionary engine from loading eagerly on cold start when dictionaries are already migrated or unused, and tuned the in-memory image cache so Chimanew uses noticeably less RAM while keeping instant cover and banner cache hits.

### Technical Details
- **Zero-Flash Bilateral Sibling Swipe Handoff:**
  - `Navigator.kt`: Suppressed Voyager's `materialSharedAxisX` animation (`EnterTransition.None togetherWith ExitTransition.None`) specifically on `StackEvent.Replace` transitions between two `MangaScreen` or two `AnimeScreen` instances so Voyager no longer runs a duplicate fade/slide over the completed bilateral gesture.
  - `ChimanewDetailsSwipeNavigation.kt`, `ui/manga/MangaScreen.kt`, `ui/entries/anime/AnimeScreen.kt`: Added `ChimanewDetailsNavigationContext.getMangaEntry` / `getAnimeEntry` and public `SiblingDetailPreviewHost(entry)`, rendering the pixel-identical sibling preview while `MangaScreenModel` / `AnimeScreenModel` loads from SQLite instead of flashing `LoadingScreen()`.
  - `ChimanewDetailsSwipeNavigation.kt`: Pre-warmed adjacent siblings' bounded wide banner (`computeHeroBannerBoundsPx(context, 380)`) and portrait cover into `SingletonImageLoader` alongside `prefetchArtworkBackdrop`.
  - `MangaInfoHeader.kt` & `AnimeInfoHeader.kt`: Disabled Coil `crossfade` (`crossfade(false)`) on Details covers and banners so RAM-cached images draw on Frame 0 without a 150ms alpha fade-in delay.
- **Fast-Fail Streaming Artwork Engine:**
  - `OmniArtworkExtraProviders.kt`: Switched from blocking OkHttp `.execute()` to cancellable suspending `.await()` backed by a dedicated fast-fail `OkHttpClient` (`connectTimeout=3s`, `readTimeout=4s`, `callTimeout=4.5s`).
  - `KitsuCoverRepository.kt`, `BangumiCoverRepository.kt`, `NaverWebtoonCoverRepository.kt`, `KuaikanCoverRepository.kt`, `BookWalkerCoverRepository.kt`: Scoped all artwork lookups to fast-fail 4.5s call-timeout OkHttp clients so unreachable endpoints never stall the waterfall for 30s.
  - `KitsuCoverRepository.kt`: Expanded `fetchByTitle` to collect all matching Kitsu posters and wide banners (`extraPosters`, `extraBanners`, up to 5 hits) instead of stopping at the first result.
  - `ArtworkWaterfallRepository.kt` & `ArtworkPickerBottomSheet.kt`: Added thread-safe progressive streaming (`onProgress: ((UnifiedArtwork) -> Unit)?`) launching each provider concurrently via `launch` and emitting incremental snapshots to the picker the millisecond each provider responds, seeded immediately from cache with a non-blocking `LinearProgressIndicator`, and stopped clearing Coil's global RAM cache on picker refresh.
- **Cold-Start & Memory Footprint:**
  - `App.kt`: Checked `dictionariesDir.isDirectory && !File(dictionariesDir, chimahon.dictionary.DICTIONARY_TYPES_MARKER).exists()` before invoking `DictionaryRepository.ensureDictionaryTypes(...)` so `HoshiDicts` (`libdictionary_core.so`) is not eagerly class-loaded on cold start when already migrated; tuned Coil `MemoryCache.maxSizePercent` from `0.28` to `0.16`.
- Bumped `versionCode` to `20692` and `versionName` to `2.6.92`.
