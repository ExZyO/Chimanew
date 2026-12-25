## Chimanew v2.6.90

### What's New (User-Friendly)
- **Synced with Latest Upstream Chimahon:** Carefully merged 157 upstream Chimahon improvements while keeping every Chimanew feature and database upgrade safe — including the native EPUB novel reader, multi-volume local novel series, reactive novel library updates, dictionary & Mokuro OCR improvements, Anki per-field overwrite modes, and anime cache fixes.
- **Seamless Details Page Top Bar (Like OmniTrack):** Scrolling down a Manga, Anime, or Novel details page no longer snaps an opaque dark block over the top bar. In Cinematic Blur and Ambient Glow modes, the top bar now blends smoothly with the exact blurred artwork or tinted cover glow behind it.
- **Removed Leftover Black Fade Shadows on Descriptions:** Fixed the dark rectangle behind the collapsed description arrow on Manga, Anime, and Novel details pages so collapsed text now fades smoothly into your Cinematic Blur or Ambient Glow background with zero dark seams.
- **Larger Solo Covers When No Wide Banner Is Shown:** When using the Centered Cover layout (or when an entry has no wide banner), the cover art now renders noticeably larger and more prominent.
- **Safe Header Swipe Between Entries:** Swipe left or right across the banner/cover header area of any Manga or Anime details page to jump smoothly to the previous or next title from your Home shelf or Library category — with subtle edge hint pills and zero risk of accidentally triggering chapter swipe actions below.
- **Visual OmniTrack-Style UI & Home Settings:** Reorganized the Home Settings hub into clean sections and replaced confusing text lists and raw numbers with live visual preview cards for Details background, Details header layout, Hero banner size, Hero visual style, backdrop blur softness, and shelf poster size.
- **Much Easier Library Fast Scroller:** Expanded the invisible touch grab zone on the right-side library scrollbar (and allowed grabbing it even while the list is still gliding) while keeping the visual pill sleek, so fast-scrolling works reliably on the first try.
- **Google Drive Sync Fixes:** Added automatic fallback to Google's alternate token server when the primary endpoint is unreachable, respected registered OAuth redirect URIs, surfaced real sync errors instead of silent generic timeouts, and added live sign-in status plus a Sign Out option in Sync settings.

### Technical Details
- **Upstream Chimahon Merge (`upstream/main` @ `bd1b804d7`):**
  - Resolved all 10 merge conflicts cleanly (`app/build.gradle.kts`, `App.kt`, `AnimeExtensionManager.kt`, `DownloadJob.kt`, `AnimeDownloadJob.kt`, `GoogleDriveSyncService.kt`, `NovelLibraryScreenModel.kt`, `README.md`, and SQLDelight migrations).
  - Preserved Chimanew's existing `57.sqm` (`merged_manga_id_index`) and `58.sqm` (distinct chapter counts in `libraryView`), kept upstream `59.sqm` (`novel_chapters` columns + `novel_libraryView`), and safely re-homed upstream's `novel_updatesView` and `novel_highlights` migrations to `60.sqm` and `61.sqm` with `IF NOT EXISTS` guards so existing Chimanew databases upgrade cleanly without schema collisions.
  - Preserved `LibraryGroup.BY_SOURCE` and `LibraryGroup.UNGROUPED` novel library grouping on top of upstream's new `NovelLibraryIndex` reactive pipeline.
- **Details Top Bar, Alpha-Feathered Descriptions & Solo Cover Sizing:**
  - `ChimanewArtworkBackdrop.kt`: Added `DetailsBackdropState`, `LocalDetailsBackdropState`, and `Modifier.featherCollapsedDescription` (offscreen `BlendMode.DstIn` alpha fade).
  - `MangaToolbar.kt` & `EntryToolbar.kt`: Added OmniTrack-style top-aligned clipped `ArtworkBackdrop` slice (Mode 0) and cover-tinted translucent glass (Mode 1) behind transparent `AppBar`, paired with smooth scroll-offset interpolation in `MangaScreen.kt`, `AnimeScreen.kt`, and `NovelDetailScreen.kt`.
  - `MangaInfoHeader.kt`, `AnimeInfoHeader.kt`, `NovelInfoHeader.kt`: Replaced opaque `MaterialTheme.colorScheme.background` fade box in `MangaSummary` / `AnimeSummary` / `NovelSummary` with `Modifier.featherCollapsedDescription()` on transparent canvases, removed leftover solid bottom rect on portrait ambient canvas, and scaled solo covers to `172.dp` when no wide banner is displayed.
- **Safe Header Swipe Navigation Between Entries:**
  - Added `ChimanewDetailsSwipeNavigation.kt` (`ChimanewDetailsNavigationContext` + `DetailsHeaderSwipeBox` with edge hint pills, haptic feedback, and spring-back physics), attached exclusively to `MangaInfoBox` / `AnimeInfoBox` above chapter/episode lists, and populated ordered sibling IDs from `LibraryTab.kt`, `AnimeTab.kt`, and `ChimanewHomeTab.kt`.
- **Visual Settings Studio:**
  - Added `ChimanewVisualSettingsPreviews.kt` (`ChimanewVisualOptionTile`, `DetailsBackgroundWireframe`, `DetailsLayoutWireframe`, `HeroHeightWireframe`, `HeroBlurWireframe`, `PosterSizeWireframe`, `HeroStyleWireframe`).
  - Redesigned `SettingsNuvioScreen.kt`, `SettingsNuvioAppearanceScreen.kt`, `SettingsNuvioHeroScreen.kt`, `SettingsAppearanceScreen.kt`, and `PosterCustomizationSettingsScreen.kt` to replace raw `dp` labels and text dropdowns with visual wireframe cards.
- **Fast Scroller & Google Drive Sync:**
  - `VerticalFastScroller.kt`: Widened touch container in both `VerticalFastScroller` and `VerticalGridFastScroller` to `44.dp` wide with `12.dp` vertical hit padding (`systemGestureExclusion()` covering full grab zone), enabled dragging while list is decelerating (`isThumbVisible || isThumbDragged`), and extended visibility to `2600L` ms.
  - `GoogleDriveSyncService.kt` & `SettingsDataScreen.kt`: Merged upstream `withTokenServerFallback` (`oauth2.googleapis.com/token` -> `www.googleapis.com/oauth2/v4/token`), ran `doSync` inside `withIOContext` with real exception propagation, honored registered custom redirect URIs, and added live sign-in status + Sign Out button in Settings.
- Bumped `versionCode` to `20690` and `versionName` to `2.6.90`.
