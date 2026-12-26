# Chimanew v2.6.98

## What's New (User-Friendly)

### Dynamic Cover-Based Theme Colors Ready Mid-Swipe (Zero Color Snap)
- **Icons, text, buttons, and Start/Resume button match the next entry's cover color while dragging:** Previously, swiping from an entry with one cover theme (for example, white) to an entry with another (for example, red) kept the old entry's accent colors until you let go, causing icons, chips, and buttons to suddenly snap colors on landing.
- Adjacent entries now pre-compute their cover theme colors in the background and render the swipe preview in each entry's own dynamic cover theme, so every icon, symbol, button, and accent color transitions seamlessly mid-swipe.
- Includes all `v2.6.97` zero-snap swipe layout parity improvements (filtered/sorted chapter counts and order, 5-button action bar, clean formatted descriptions, exact header alignment, top bar icons, and Start/Resume button) with all automated unit tests passing across all four Release and Debug APKs.

---

## Technical Details

- `ChimanewDetailsPreloadCache.kt`: Added background cover-palette pre-extraction (`160x240`, `Precision.INEXACT`, `allowHardware(false)`, `Palette.from(bitmap).generate()`) inside `warmMangaImages` and `warmAnimeImages` when `UiPreferences.themeCoverBased()` is enabled and `vibrantCoverColor == null`, populating `mangaCover.vibrantCoverColor` / `animeCover.vibrantCoverColor` and notifying `_revision` so both the swipe preview and Frame-0 settled Details state immediately share the exact dynamic seed color.
- `ChimanewDetailsSwipePreviewData.kt`: Exposed `seedColor: Color?` on `ResolvedSiblingArt` and added a safe `downloadedFilter` parameter default in `filterAndSortPreviewChapters` so pure JVM unit tests run without requiring Injekt initialization.
- `ChimanewDetailsSwipePreview.kt`: Wrapped `SiblingDetailPreviewCard` inside `TachiyomiTheme(seedColor = art.seedColor.takeIf { themeCoverBased })` and resolved `MaterialTheme.colorScheme.background` inside that theme scope so all Material 3 tokens match the incoming entry's cover palette mid-swipe.
