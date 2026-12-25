# Chimanew v2.6.95

## What's New (User-Friendly)

### Seamless Details Swiping & Repositioned Banner Accuracy
- **Custom banner framing stays locked mid-swipe:** If you repositioned or zoomed a wide banner on an entry, swiping into that entry now shows your exact saved framing and zoom immediately during the drag instead of jumping from the default center crop after you let go.
- **Richer preloaded pages while swiping:** Adjacent Manga and Anime Details pages now pre-populate the action bar, recommendations button, and the first 5 real chapters or episodes directly in the swipe preview (plus two entries ahead and behind), so text and chapters appear smoothly instead of popping in after you release your finger.

### All 4 APKs in Every Release + Seamless Debug Auto-Updates
- **Every release now ships all 4 APKs directly:** `arm64-v8a` Release, `armeabi-v7a` Release, `arm64-v8a` Debug, and `armeabi-v7a` Debug are all published together on each versioned release page.
- **Debug APK auto-updates in place without reinstalling:** The side-by-side Debug app (`Chimanew Dev`) now uses the same permanent signing key across every build and automatically checks for and downloads the latest matching Debug APK from each release (while the main Release app continues updating only with Release APKs). Note: switching from an older Debug build to `v2.6.95` requires a single one-time reinstall to adopt the permanent signature; after that, every future Debug update installs right on top with zero data loss.

### Complete Home Page, Banner Framing & Artwork Cache Backup & Restore
- **Every Home, Details, and Artwork setting survives fresh installs:** Backups now preserve your Home page layout, hero banner settings, shelf order, visual preferences, community rating settings, artwork source priorities, and category artwork rules — and automatically remap Hero Categories and Category Artwork Rules to the restored category IDs by name.
- **Per-entry custom banners, hero banners, banner repositioning/zoom, and artwork exclusions** are now saved directly on each Manga and Anime entry in backups so they restore to the exact right title even when database IDs change on a fresh install.
- **Artwork metadata caches backed up:** Your resolved artwork and rating lookup indexes are now included cleanly in backups so restored libraries load their banners, covers, and scores immediately without re-fetching hundreds of titles.

### Debug Stability & Rate-Limit Polish
- **Fixed Debug out-of-memory crash:** Trimmed the in-memory diagnostics ring buffer and stopped copying full stack-trace lists on every background log event, eliminating the out-of-memory crash during heavy Debug sessions.
- **Cleaner background startup & fewer AniList rate limits:** Moved artwork waterfall disk cache loading off the main thread and skipped AniList batch requests when the API rate-limit cooldown is active.

---

## Technical Details

### Details Swipe Preload & Banner Framing Parity
- `ChimanewDetailsSwipeNavigation.kt`:
  - `SiblingDetailPreviewCard` now resolves per-entry `mangaBannerFocalX/Y/Zoom` and `animeBannerFocalX/Y/Zoom` (falling back to `rememberBackdropFocusState` when `heroSmartFraming` is enabled and framing is default) and applies `manualBannerAlignment` + `applyBannerFramingZoom` + `heroBannerBlurLevel` directly inside the swipe layer.
  - Added `previewItems: List<Pair<String, String?>>` (top 5 sorted chapters/episodes) to `SiblingPreview`, rendered alongside a matching 4-icon action bar, "See Recommendations" button, and real chapter/episode rows directly inside `SiblingDetailPreviewCard`.
  - Added 2-hop lookahead preloading (`preloadWindowManga` / `preloadWindowAnime` for `N-1, N+1, N-2, N+2`).
- `ChimanewDetailsPreloadCache.kt`: Reduced `MAX_ENTRIES` from `12` to `6` to lower retained RAM pressure.

### Release Pipeline, Persistent Debug Signing & Debug Auto-Updater
- `app/build.gradle.kts` & `chimahon/build.gradle.kts`:
  - Bumped `versionCode` to `20695` and `versionName` to `"2.6.95"`.
  - Assigned `signingConfig = signingConfigs.getByName("release")` to the `debug` build type so CI Debug APKs share a stable certificate across builds while keeping `applicationIdSuffix = ".dev"`.
  - Enabled `BuildConfig.UPDATER_ENABLED = enableUpdater` on `debug` builds and updated `splits.abi` / `defaultConfig.ndk.abiFilters` to accept comma-separated ABIs (`-PtargetAbi=arm64-v8a,armeabi-v7a`).
- `GetApplicationRelease.kt`, `ReleaseServiceImpl.kt`, `AppUpdateChecker.kt`:
  - Added `isDebug: Boolean = false` to `GetApplicationRelease.Arguments` and `ReleaseServiceImpl.selectDownloadLink` so Debug builds filter exclusively for `*debug*.apk` matching `Build.SUPPORTED_ABIS[0]` while Release builds filter exclusively for non-debug `*.apk`.
  - Stripped `-dev` / `-<commitCount>` suffixes via `versionName.substringBefore('-')` in `GetApplicationRelease.isNewVersion` and `AppUpdateChecker.getReleaseTag`.
- `.github/workflows/build_release_apk.yml`:
  - `build` job builds and uploads both `arm64-v8a` and `armeabi-v7a` Release APKs to the versioned GitHub Release (with race-safe create-or-upload).
  - `debug-and-lint` job builds and uploads both `arm64-v8a` and `armeabi-v7a` Debug APKs directly to the same versioned GitHub Release before running `:app:lintDebug`.

### Backup & Restore Completeness
- `BackupManga.kt` & `BackupAnime.kt`: Added `@ProtoNumber(607..610)` (`customHeroBannerUrl`, `bannerFocalX`, `bannerFocalY`, `bannerZoom`) on both models and `@ProtoNumber(604..606)` (`customBannerUrl`, `excludedBannerSources`, `excludedCoverSources`) on `BackupAnime`, wired in `MangaBackupCreator`, `MangaRestorer`, `AnimeBackupCreator`, and `AnimeRestorer`.
- `PreferenceBackupCreator.kt`: Excluded row-ID-bound per-entry preference keys (`isPerEntryIdPreferenceKey`) from raw `BackupPreference` exports so stale row IDs cannot collide on fresh restores.
- `PreferenceRestorer.kt`: Remapped `pref_chimanew_hero_categories`, `pref_chimanew_hero_categories_anime`, and `pref_chimanew_category_artwork_rules_config` JSON (`CategoryArtworkRulesConfig`) to newly restored category IDs by category name.
- `Backup.kt`, `BackupCreator.kt`, `BackupRestorer.kt`, `ArtworkWaterfallRepository.kt`, `AnilistCoverRepository.kt`: Added `@ProtoNumber(720)` (`backupArtworkWaterfallCacheJson`) and `@ProtoNumber(721)` (`backupAnilistTitleCacheJson`) with validated atomic disk import/export and in-memory reload.

### Memory, StrictMode & Rate-Limit Fixes
- `ChimanewDiagnostics.kt`, `ChimanewDebugWatchdog.kt`, `ChimanewDiagnosticLogViewerScreen.kt`: Reduced diagnostics ring buffer from `2500` to `500`, capped stored stack traces to `600` chars, gated `StateFlow` snapshot copying behind `_entriesFlow.subscriptionCount.value > 0`, and stopped storing full StrictMode throwables in the diagnostics ring buffer (full stack traces remain in logcat).
- `ArtworkWaterfallRepository.kt`: Moved `init` cache sanitization and `loadFromDisk()` onto `Dispatchers.IO`.
- `AnilistCoverRepository.kt`: Skipped `fetchBatch` and `fetchBatchByMalIds` immediately when `isRateLimited()` is active.

### Automated Verification
- Expanded `ReleaseServiceDownloadLinkTest.kt` to cover Debug/Release and `arm64-v8a`/`armeabi-v7a` asset selection.
- Added `ChimanewBackupPreferencesTest.kt` verifying per-entry ID key filtering and category-name remapping for `CategoryArtworkRulesConfig`.
