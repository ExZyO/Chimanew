# Chimanew v2.6.97

## What's New (User-Friendly)

### Zero-Snap Details Swiping (Mid-Swipe Matches Settled Page 1:1)
- **Accurate chapter/episode counts & order mid-swipe:** Swiping into a neighboring entry now applies the exact same chapter/episode filtering, multi-scanlator deduplication, and sorting as the settled page — fixing entries jumping from raw counts like 139 down to 14 or flipping chapter order after you let go.
- **Matching 5-button action bar mid-swipe:** Shows your real update interval status (such as Soon, N/A, or days remaining) and the Merge button right while dragging, so icons no longer shift sideways when the swipe lands.
- **Clean formatted descriptions & tags mid-swipe:** Replaced raw markdown stars (`**Year:**`) and plain preview chips with the exact same formatted description, expand chevron, and scrollable tag/type chips used by the settled Details page.
- **Exact header alignment & metadata mid-swipe:** Reuses the real Details header components so the cover, title, artist line, language flag next to the source name, estimated reading time, and solo-cover details (multiple authors and genre summary) sit in the exact same position before and after releasing.
- **Top bar icons & Start/Resume button already present:** Back, Download, Filter, Menu, and the bottom-right Start/Resume button now slide in smoothly with the page instead of popping in after landing.

---

## Technical Details

- Extracted sibling swipe preview rendering and resolution into `ChimanewDetailsSwipePreview.kt` (shrinking `ChimanewDetailsSwipeNavigation.kt` from 1,214 to 524 lines in compliance with the per-file line-limit standard).
- Reused the real Details composables directly inside `SiblingDetailPreviewCard`: `MangaContentInfo`, `MangaAndSourceTitlesNuvioHero`, `MangaActionRow`, `ExpandableMangaDescription`, `OutlinedButtonWithArrow`, `ChapterHeader`, `MangaCover.Book`, `SmallExtendedFloatingActionButton`, and `LocalDetailsBackdropState` with `DetailsBackdropState`.
- Added `distinctPreviewChapterCount`, `distinctPreviewEpisodeCount`, `filterAndSortPreviewChapters`, and `filterAndSortPreviewEpisodes` matching `MangaReadingTimeEstimate.kt`, `ChapterFilter.kt`, `getChapterSort`, and `getEpisodeSort`, plus `Source.getNameForMangaInfo` / `AnimeSource.getNameForAnimeInfo`, `isIncognitoModeEnabled`, and `toEstimatedReadingTime`.
- Added `ChimanewDetailsSwipePreviewTest.kt` verifying multi-scanlator deduplication and unread-filter/number-sort parity.
