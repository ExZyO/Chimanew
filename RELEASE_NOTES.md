## Chimanew v2.6.86

### What's New (User-Friendly)
- **Direct OmniTrack Live Bridge:** Tapping **"Read in Chimanew"** from OmniTrack now opens your exact manga straight inside your Chimanew Library instead of jumping to global search.
- **Instant Progress Sync with OmniTrack:** Finishing a chapter in Chimanew automatically shares your latest reading progress, categories, and linked tracker IDs with OmniTrack on the same device without needing manual backup exports.

### Technical Details
- Added read-only `eu.kanade.tachiyomi.data.bridge.OmniTrackBridgeProvider` (`ContentProvider`) registered at `${applicationId}.omnitrack.bridge` in `AndroidManifest.xml`, serving `/library` with `manga_id`, `source_id`, `source_name`, `title`, `cover_url`, `highest_chapter_read`, `total_chapters`, `categories`, and tracker IDs (`mal_id`, `anilist_id`, `mangaupdates_id`, `bangumi_id`, `kitsu_id`, `simkl_id`, `comick_id`).
- Added live `app.chimanew.ACTION_OMNITRACK_PROGRESS` broadcast emission in `ReaderViewModel.updateChapterProgressOnComplete` when a chapter finishes reading.
- Bumped `versionCode` to `20686` and `versionName` to `2.6.86`.
