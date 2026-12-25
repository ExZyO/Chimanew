// EaZy Nuvio+ / Chimanew
package eu.kanade.presentation.more.settings.screen.chimanew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
        val heroHeightPreset by preferences.heroHeightPreset().collectPrefAsState()
        val heroBannerBlurLevel by preferences.heroBannerBlurLevel().collectPrefAsState()
        val activeHeroStyle by preferences.heroStyle().collectPrefAsState()

        val styleItems = remember {
            listOf(
                0 to "Ambient Glow",
                1 to "Framed Poster",
                2 to "Minimal",
                3 to "Cinematic Glow",
                4 to "Glassmorphic",
                5 to "Editorial",
                6 to "Dual-Tone",
            )
        }
        val styleEntries = remember(styleItems) { styleItems.toMap().toPersistentMap() }

        return listOf(
            Preference.PreferenceGroup(
                title = "Hero Visual Appearance",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.CustomPreference(
                        title = "Hero Banner Size",
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            VisualOptionSectionHeader(
                                title = "Hero Banner Height",
                                subtitle = "Choose how much of the Home screen the hero banner fills",
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ChimanewVisualOptionTile(
                                    title = "Compact",
                                    subtitle = "More shelves visible",
                                    isSelected = heroHeightPreset == "COMPACT",
                                    onClick = { preferences.heroHeightPreset().set("COMPACT") },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    HeroHeightWireframe(preset = "COMPACT")
                                }
                                ChimanewVisualOptionTile(
                                    title = "Balanced",
                                    subtitle = "Classic showcase",
                                    isSelected = heroHeightPreset == "STANDARD",
                                    onClick = { preferences.heroHeightPreset().set("STANDARD") },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    HeroHeightWireframe(preset = "STANDARD")
                                }
                                ChimanewVisualOptionTile(
                                    title = "Tall Cinema",
                                    subtitle = "Immersive full hero",
                                    isSelected = heroHeightPreset == "TALL",
                                    onClick = { preferences.heroHeightPreset().set("TALL") },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    HeroHeightWireframe(preset = "TALL")
                                }
                            }
                        }
                    },
                    Preference.PreferenceItem.CustomPreference(
                        title = "Hero Visual Style",
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            VisualOptionSectionHeader(
                                title = "Hero Banner Style",
                                subtitle = "Tap a style to apply across your Home hero banner",
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(styleItems) { (id, label) ->
                                    ChimanewVisualOptionTile(
                                        title = label,
                                        isSelected = activeHeroStyle == id,
                                        onClick = {
                                            preferences.heroStyle().set(id)
                                            preferences.heroStyleAnime().set(id)
                                            preferences.heroStyleNovel().set(id)
                                        },
                                        modifier = Modifier.width(126.dp),
                                        previewHeight = 64.dp,
                                    ) {
                                        HeroStyleWireframe(style = id)
                                    }
                                }
                            }
                        }
                    },
                    Preference.PreferenceItem.CustomPreference(
                        title = "Hero Banner Blur",
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            VisualOptionSectionHeader(
                                title = "Backdrop Softness",
                                subtitle = "Soften busy banners behind titles and action buttons",
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    0 to "Crisp",
                                    1 to "Subtle",
                                    2 to "Medium",
                                    3 to "Heavy",
                                ).forEach { (level, label) ->
                                    ChimanewVisualOptionTile(
                                        title = label,
                                        isSelected = heroBannerBlurLevel == level,
                                        onClick = { preferences.heroBannerBlurLevel().set(level) },
                                        modifier = Modifier.weight(1f),
                                        previewHeight = 46.dp,
                                    ) {
                                        HeroBlurWireframe(level = level)
                                    }
                                }
                            }
                        }
                    },
                ),
            ),
            Preference.PreferenceGroup(
                title = "Motion & Auto-Rotate",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.heroSmartFraming(),
                        title = "Smart Auto-Framing",
                        subtitle = "Automatically focus wide banners on the main subject when no custom crop is set",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.heroAutoRotate(),
                        title = "Auto-Rotate Slides",
                        subtitle = "Automatically cycle featured banners while visible on screen",
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroAutoRotateSeconds(),
                        entries = persistentMapOf(
                            4 to "Every 4 seconds",
                            6 to "Every 6 seconds",
                            9 to "Every 9 seconds",
                            12 to "Every 12 seconds",
                        ),
                        title = "Rotation Speed",
                        subtitle = "%s",
                    ),
                ),
            ),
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
                        title = "Default Home Feed",
                        subtitle = "%s",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.enableAnimeModule(),
                        title = "Show Anime Feed",
                        subtitle = "Include Anime in the Home switcher",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.enableNovelModule(),
                        title = "Show Novels Feed",
                        subtitle = "Include Light Novels in the Home switcher",
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Featured Manga Hero",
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
                            3 to "Trending Manga (AniList)",
                            4 to "Trending Manhwa (AniList)",
                        ),
                        title = stringResource(MR.strings.pref_nuvio_hero_source),
                        subtitle = "%s",
                        enabled = showHeroManga,
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroStyle(),
                        entries = styleEntries,
                        title = "Manga Style Override",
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
                title = "Featured Anime Hero",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.showHeroCarouselAnime(),
                        title = "Show Anime Hero Banner",
                        subtitle = "Display featured anime at the top of the Anime Home feed",
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroSourceAnime(),
                        entries = persistentMapOf(
                            0 to "Continue Watching (History)",
                            1 to "Anime Categories",
                            2 to "Tracker Statuses",
                            3 to "Trending Anime (AniList)",
                        ),
                        title = "Anime Hero Source",
                        subtitle = "%s",
                        enabled = showHeroAnime,
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroStyleAnime(),
                        entries = styleEntries,
                        title = "Anime Style Override",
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
                title = "Featured Novel Hero",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.showHeroCarouselNovel(),
                        title = "Show Novel Hero Banner",
                        subtitle = "Display featured light novels at the top of the Novels Home feed",
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroSourceNovel(),
                        entries = persistentMapOf(
                            0 to "Continue Reading (History)",
                            1 to "Novel Categories",
                            2 to "Library Novels",
                            3 to "Trending Light Novels (AniList)",
                        ),
                        title = "Novel Hero Source",
                        subtitle = "%s",
                        enabled = showHeroNovel,
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.heroStyleNovel(),
                        entries = styleEntries,
                        title = "Novel Style Override",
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
                title = "Artwork Fallback Rules",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.heroAllowCroppedFallback(),
                        title = "Allow Cover Fallback in Hero",
                        subtitle = "When an entry has no wide banner, crop and softly blur its cover instead of using an ambient canvas",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.heroRequireSelectedArtwork(),
                        title = "Strict High-Res Artwork Only",
                        subtitle = "Only feature entries that have verified high-resolution artwork",
                    ),
                    Preference.PreferenceItem.MultiSelectListPreference(
                        preference = preferences.heroStrictArtworkRequirements(),
                        entries = persistentMapOf(
                            "banner" to "Require Landscape Banner",
                            "cover" to "Require High-Res Cover / Poster",
                        ),
                        title = "Required Artwork Assets",
                        subtitle = "Choose which artwork must be available to appear in Hero",
                        enabled = heroRequireSelectedArtwork,
                    ),
                ),
            ),
        )
    }
}
