# Chimanew v2.7.0

## What's New (User-Friendly)

### Fixed Mismatched Banners Between Entries (e.g. Your Throne Showing One Piece Banner)
- **Stopped old backups from mixing up banners on restore:** Previously, restoring a backup made on an older version could stamp one series' custom banner onto a completely different series because database entry numbers shift on fresh installs. Restore now ignores those legacy ID-bound entries and only restores custom banners matched directly to each exact series.
- **Automatic self-healing for already-mismatched banners:** When Chimanew detects a saved custom banner that actually belongs to a different series (across AniList, Kitsu, Naver, Webtoons, Kuaikan, or Bangumi), it automatically clears the mismatched banner and framing so the entry recovers its real banner immediately — while keeping your manual custom URLs and gallery uploads untouched.
- **One-tap Reset All Custom Banners:** Added a Reset All Custom Banners button in Settings -> Artwork so you can instantly clear any leftover mismatched custom banner overrides across your entire library in one tap.

### Full Artwork Cache Backup, Restore & Sync Toggle
- **Dedicated Artwork Cache option in Backup, Restore, and Cloud Sync:** You can now toggle Artwork Cache on or off directly in Create Backup, Restore Backup, and Sync Settings (enabled by default), and Google Drive / SyncYomi / WebDAV Sync now also syncs your cached artwork metadata so fresh installs load artwork right away.
- Skips restoring dead local phone-only gallery banner file paths when moving to another device or install.

### Thorough Clear Artwork & Image Cache + Automatic Old-Art Cleanup
- **Clear Artwork & Image Cache with live size readout:** Added a dedicated Clear Artwork & Image Cache button in both Settings -> Data & Storage and Settings -> Artwork showing exact space used. Tapping it clears all downloaded cover/banner image cache files, all artwork provider lookup caches, preloaded snapshots, and orphaned local banner files while keeping your chosen custom covers and banners intact.
- **Old artwork cache deletes immediately when you swap or reset art:** Changing a cover from the picker or your phone gallery, swapping a banner, disabling a banner, or resetting to default now immediately deletes the old image (including MangaDex/Kitsu preview thumbnails) from storage and memory so replaced artwork never piles up over time.

---

## Technical Details

- `PreferenceRestorer.kt`: Skipped all legacy row-ID-bound keys (`PreferenceBackupCreator.isPerEntryIdPreferenceKey(key)`) during `restorePreferences` so older backups can never overwrite another entry's `pref_chimanew_*_banner_<id>`, framing, or exclusions.
- `ArtworkWaterfallRepository.kt`: Added `extractAnilistMediaIdFromBannerUrl`, `isCustomBannerOwnedByDifferentEntry`, and `isCustomBannerMatchedToEntry` (combining slug validation, AniList numeric media-ID title lookup, and cross-entry waterfall cache ownership verification), wired into `getEffectiveArtwork`, `MangaInfoHeader.kt`, `AnimeInfoHeader.kt`, `ChimanewHomeScreenModel.kt`, `ChimanewDetailsSwipePreviewData.kt`, `MangaRestorer.kt`, and `AnimeRestorer.kt` with automatic cleanup of poisoned banner/framing prefs.
- `KitsuCoverRepository.kt`, `NaverWebtoonCoverRepository.kt`, `KuaikanCoverRepository.kt`, `BookWalkerCoverRepository.kt`, `BangumiCoverRepository.kt`: Added `clearCache()` and wired all five into `ArtworkWaterfallRepository.clearCache()`.
- `ChimanewArtworkCleanup.kt`: Added `expandEvictionUrls` (MangaDex `.512.jpg`/`.256.jpg` + Kitsu `/large/`/`/original/` variants), `computeArtworkCacheSizeBytes`, `clearAllArtworkCaches` (Coil disk + RAM + all 8 provider caches + backdrop cache + preload/palette caches + orphaned `custom_banners` pruning + Home refresh), and `resetAllCustomBanners`.
- `MangaCoverScreenModel.kt`, `AnimeCoverScreenModel.kt`, `ArtworkPickerBottomSheet.kt`, `AnimeArtworkPickerBottomSheet.kt`: Wired old-cover/old-banner eviction and preload invalidation into gallery cover edits, custom cover deletes, and banner disable toggles.
- `BackupOptions.kt`, `RestoreOptions.kt`, `SyncSettings.kt`, `SyncPreferences.kt`, `SyncSettingsSelector.kt`, `BackupCreator.kt`, `BackupRestorer.kt`, `SyncManager.kt`: Added explicit `artworkCache: Boolean = true` toggle across Create Backup, Restore Backup, and Sync (including `backupArtworkWaterfallCacheJson` and `backupAnilistTitleCacheJson` in `SyncManager`).
- `SettingsDataScreen.kt` & `SettingsNuvioArtworkScreen.kt`: Added live-sized Clear Artwork & Image Cache (computed on `Dispatchers.IO`) and Reset All Custom Banners with confirmation dialogs.
- Tests: Added `BannerMismatchGuardTest.kt` and expanded `ChimanewBackupPreferencesTest.kt` and `ChimanewArtworkCleanupTest.kt`.
