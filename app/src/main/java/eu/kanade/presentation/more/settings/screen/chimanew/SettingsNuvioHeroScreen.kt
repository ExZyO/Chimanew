// EaZy Nuvio+ / Chimanew
package eu.kanade.presentation.more.settings.screen.chimanew

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import tachiyomi.domain.category.interactor.GetAnimeCategories
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.novel.repository.NovelCategoryRepository
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object SettingsNuvioHeroScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsNuvioHeroScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_nuvio_hero_section

    @Composable
    override fun getPreferences(): List<Preference> {
        val preferences = remember { Injekt.get<ChimanewPreferences>() }

        val getCategories = remember { Injekt.get<GetCategories>() }
        val categories by getCategories.subscribe().collectAsState(initial = emptyList())
        val categoryEntries = remember(categories) {
            categories.associate { it.id.toString() to it.name.ifBlank { "Default" } }.toPersistentMap()
        }

        val getAnimeCategories = remember { Injekt.get<GetAnimeCategories>() }
        val animeCategories by getAnimeCategories.subscribe().collectAsState(initial = emptyList())
        val animeCategoryEntries = remember(animeCategories) {
            animeCategories.associate { it.id.toString() to it.name.ifBlank { "Default" } }.toPersistentMap()
        }

        val novelCategoryRepository = remember { Injekt.get<NovelCategoryRepository>() }
        val novelCategories by novelCategoryRepository.subscribe().collectAsState(initial = emptyList())
        val novelCategoryEntries = remember(novelCategories) {
            novelCategories.associate { it.id.toString() to it.name.ifBlank { "Default" } }.toPersistentMap()
        }

        val heroSource by preferences.heroSource().collectPrefAsState()
        val heroSourceAnime by preferences.heroSourceAnime().collectPrefAsState()
        val heroSourceNovel by preferences.heroSourceNovel().collectPrefAsState()
        val showHeroManga by preferences.showHeroCarousel().collectPrefAsState()
        val showHeroAnime by preferences.showHeroCarouselAnime().collectPrefAsState()
        val showHeroNovel by preferences.showHeroCarouselNovel().collectPrefAsState()
        val heroRequireSelectedArtwork by preferences.heroRequireSelectedArtwork().collectPrefAsState()

        val styleEntries = persistentMapOf(
            0 to "Ambient Glow",
            1 to "Framed Poster Showcase",
            2 to "Minimal Backdrop",
            3 to "Cinematic Ambient Glow",
            4 to "Glassmorphic Translucent",
            5 to "Magazine Editorial",
            6 to "Split Dual-Tone",
        )

        return listOf(
            Preference.PreferenceGroup(
                title = "Home Media Switcher",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.homeActiveMedia(),
                        entries = persistentMapOf(
                            0 to "Manga & Comics",
                            1 to "Anime",
                            2 to "Light Novels",
                        ),
                        title = "Active Media Feed",
                        subtitle = "Select which media library is active by default on the Home screen",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.enableAnimeModule(),
                        title = "Enable Anime Feed",
                        subtitle = "Show Anime tab in Home Media Switcher",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.enableNovelModule(),
                        title = "Enable Novel Feed",
                        subtitle = "Show Novels tab in Home Media Switcher",
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Manga Hero Banner",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.showHeroCarousel(),
                        title = "Show Manga Hero Banner",
                        subtitle = stringResource(MR.strings.pref_nuvio_show_hero_summary),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroSource(),
                        entries = persistentMapOf(
                            0 to stringResource(MR.strings.pref_nuvio_hero_source_history),
                            1 to stringResource(MR.strings.pref_nuvio_hero_source_favorites),
                            2 to stringResource(MR.strings.pref_nuvio_hero_source_trackers),
                            3 to "Trending Manga (AniList Discovery)",
                            4 to "Trending Manhwa (AniList Discovery)",
                        ),
                        title = stringResource(MR.strings.pref_nuvio_hero_source),
                        subtitle = "%s",
                        enabled = showHeroManga,
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroStyle(),
                        entries = styleEntries,
                        title = "Manga Hero Visual Style",
                        subtitle = "%s",
                        enabled = showHeroManga,
                    ),
                    Preference.PreferenceItem.MultiSelectListPreference(
                        preference = preferences.heroCategories(),
                        entries = categoryEntries,
                        title = stringResource(MR.strings.pref_chimanew_hero_categories),
                        subtitle = stringResource(MR.strings.pref_chimanew_hero_categories_summary),
                        enabled = showHeroManga && heroSource == 1,
                    ),
                    Preference.PreferenceItem.MultiSelectListPreference(
                        preference = preferences.heroTrackerStatuses(),
                        entries = persistentMapOf(
                            "reading" to stringResource(MR.strings.pref_tracker_reading),
                            "plan_to_read" to stringResource(MR.strings.pref_tracker_plan_to_read),
                            "on_hold" to stringResource(MR.strings.pref_tracker_on_hold),
                            "completed" to stringResource(MR.strings.pref_tracker_completed),
                            "dropped" to stringResource(MR.strings.pref_tracker_dropped),
                        ),
                        title = stringResource(MR.strings.pref_chimanew_hero_tracker_statuses),
                        subtitle = stringResource(MR.strings.pref_chimanew_hero_tracker_statuses_summary),
                        enabled = showHeroManga && heroSource == 2,
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Anime Hero Banner",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.showHeroCarouselAnime(),
                        title = "Show Anime Hero Banner",
                        subtitle = "Display featured anime in a hero banner",
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroSourceAnime(),
                        entries = persistentMapOf(
                            0 to "Continue Watching (History)",
                            1 to "Anime Categories",
                            2 to "Tracker Statuses",
                            3 to "Trending Anime (AniList Discovery)",
                        ),
                        title = "Anime Hero Source",
                        subtitle = "%s",
                        enabled = showHeroAnime,
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroStyleAnime(),
                        entries = styleEntries,
                        title = "Anime Hero Visual Style",
                        subtitle = "%s",
                        enabled = showHeroAnime,
                    ),
                    Preference.PreferenceItem.MultiSelectListPreference(
                        preference = preferences.heroCategoriesAnime(),
                        entries = animeCategoryEntries,
                        title = "Anime Hero Categories",
                        subtitle = "Select categories to feature in Anime Hero",
                        enabled = showHeroAnime && heroSourceAnime == 1,
                    ),
                    Preference.PreferenceItem.MultiSelectListPreference(
                        preference = preferences.heroTrackerStatusesAnime(),
                        entries = persistentMapOf(
                            "reading" to stringResource(MR.strings.pref_tracker_reading),
                            "plan_to_read" to stringResource(MR.strings.pref_tracker_plan_to_read),
                            "on_hold" to stringResource(MR.strings.pref_tracker_on_hold),
                            "completed" to stringResource(MR.strings.pref_tracker_completed),
                            "dropped" to stringResource(MR.strings.pref_tracker_dropped),
                        ),
                        title = "Anime Hero Tracker Statuses",
                        subtitle = "Select tracker statuses to feature in Anime Hero",
                        enabled = showHeroAnime && heroSourceAnime == 2,
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Novel Hero Banner",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.showHeroCarouselNovel(),
                        title = "Show Novel Hero Banner",
                        subtitle = "Display featured light novels in a hero banner",
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroSourceNovel(),
                        entries = persistentMapOf(
                            0 to "Continue Reading (History)",
                            1 to "Novel Categories",
                            2 to "Library Novels",
                            3 to "Trending Light Novels (AniList Discovery)",
                        ),
                        title = "Novel Hero Source",
                        subtitle = "%s",
                        enabled = showHeroNovel,
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroStyleNovel(),
                        entries = styleEntries,
                        title = "Novel Hero Visual Style",
                        subtitle = "%s",
                        enabled = showHeroNovel,
                    ),
                    Preference.PreferenceItem.MultiSelectListPreference(
                        preference = preferences.heroCategoriesNovel(),
                        entries = novelCategoryEntries,
                        title = "Novel Hero Categories",
                        subtitle = "Select categories to feature in Novel Hero",
                        enabled = showHeroNovel && heroSourceNovel == 1,
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Hero Size, Motion & Auto-Rotate",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroHeightPreset(),
                        entries = persistentMapOf(
                            "COMPACT" to "Compact (340dp)",
                            "STANDARD" to "Standard (412dp)",
                            "TALL" to "Tall Cinema (472dp)",
                        ),
                        title = "Hero Banner Height",
                        subtitle = "%s",
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroBannerBlurLevel(),
                        entries = persistentMapOf(
                            0 to "Off (Crisp)",
                            1 to "Subtle Blur (6dp)",
                            2 to "Medium Blur (14dp)",
                            3 to "Heavy Blur (24dp)",
                        ),
                        title = "Wide Hero Banner Blur",
                        subtitle = "%s",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.heroSmartFraming(),
                        title = "Smart Auto-Framing",
                        subtitle = "Automatically center wide banners on the main subject when no custom reposition is set",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.heroAutoRotate(),
                        title = "Auto-Rotate Hero Slides",
                        subtitle = "Automatically cycle featured banners while the hero is visible on screen",
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroAutoRotateSeconds(),
                        entries = persistentMapOf(
                            4 to "Every 4 seconds",
                            6 to "Every 6 seconds",
                            9 to "Every 9 seconds",
                            12 to "Every 12 seconds",
                        ),
                        title = "Auto-Rotate Interval",
                        subtitle = "%s",
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Hero Artwork & Fallback Rules",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.heroAllowCroppedFallback(),
                        title = "Allow Cropped Cover Fallback in Hero",
                        subtitle = "When an entry has no landscape banner, crop and blur its portrait cover for the Hero banner. When disabled, uses clean procedural canvas.",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.heroRequireSelectedArtwork(),
                        title = "Strict Artwork Requirements",
                        subtitle = "Only display entries in the Hero carousel that have verified high-resolution artwork",
                    ),
                    Preference.PreferenceItem.MultiSelectListPreference(
                        preference = preferences.heroStrictArtworkRequirements(),
                        entries = persistentMapOf(
                            "banner" to "Require Landscape Banner",
                            "cover" to "Require High-Res Cover / Poster",
                        ),
                        title = "Required Artwork Assets",
                        subtitle = "Select which artwork elements must be present for an item to appear in Hero",
                        enabled = heroRequireSelectedArtwork,
                    ),
                ),
            ),
        )
    }
}
