# Chimanew v2.6.96

## What's New (User-Friendly)

### 5 GB Image Cache Limit & Immediate Artwork Cleanup
- **Image disk cache limit raised up to 5 GB:** Open Settings -> Advanced -> Image disk cache size to choose anywhere from 100 MB up to 5 GB (including 1.5 GB, 2 GB, 3 GB, 4 GB, and 5 GB; default stays 350 MB and takes effect after restarting the app).
- **Immediate cleanup when swapping or resetting artwork:** Whenever you replace a custom online cover or banner or tap Reset Default across Manga, Anime, or Novels, the replaced image is now removed from both the disk and memory image caches immediately in the background — while keeping the entry's original default cover intact so Reset Default remains instant.
- **No more leftover custom gallery banners on disk:** Replacing a gallery-picked banner with an online banner or tapping Reset Banner now immediately deletes the old saved local banner file instead of leaving it behind in app storage. Gallery covers and gallery banners remain stored in separate folders so changing one never affects the other.
- **Smoother gallery banner picking:** Saving a custom banner from your phone gallery now runs in the background so the screen never stalls while copying large images.

---

## Technical Details

- `SettingsAdvancedScreen.kt` & `App.kt`: Expanded `imageDiskCacheMb` options up to `5000` (`5 GB`) and clamped Coil `DiskCache.Builder.maxSizeBytes` to `100..5000` MiB.
- `ChimanewArtworkCleanup.kt` + `ChimanewArtworkCleanupTest.kt`: Added background cleanup utility (`evictReplacedArtwork` and `deleteOwnedCustomBannerIfUnreferenced`) that safely validates canonical paths inside `filesDir/custom_banners/`, deletes orphaned local gallery banners, removes replaced URLs from Coil `diskCache` and matching `memoryCache` keys, clears stale `ChimanewDetailsPreloadCache` entries, and preserves default entry covers and shared hero/details URLs. Verified with JVM unit tests.
- `ArtworkPickerBottomSheet.kt`, `AnimeArtworkPickerBottomSheet.kt`, `NovelArtworkPickerBottomSheet.kt`: Wired immediate cleanup on cover swap, cover reset, banner swap, hero banner swap, and banner reset.
- `MangaScreen.kt` & `AnimeScreen.kt`: Offloaded custom gallery banner `input.copyTo(output)` onto `Dispatchers.IO` and evicted replaced previous banner URLs.
