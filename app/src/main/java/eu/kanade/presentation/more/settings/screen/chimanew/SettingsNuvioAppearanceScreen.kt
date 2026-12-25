// EaZy Nuvio+ / Chimanew
package eu.kanade.presentation.more.settings.screen.chimanew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.appearance.PosterCustomizationSettingsScreen
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.ui.home.chimanew.style.PosterCardStyleRepository
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object SettingsNuvioAppearanceScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsNuvioAppearanceScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_appearance

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val preferences = remember { Injekt.get<ChimanewPreferences>() }
        val posterState by PosterCardStyleRepository.uiState.collectAsState()
        val detailsBackgroundMode by preferences.detailsBackgroundMode().collectPrefAsState()
        val detailsPageLayout by preferences.detailsPageLayout().collectPrefAsState()

        val posterSizeLabel = when {
            posterState.widthDp <= 108 -> "Compact"
            posterState.widthDp <= 136 -> "Balanced"
            posterState.widthDp <= 162 -> "Large"
            else -> "Extra Large"
        }
        val cornerStyleLabel = when {
            posterState.cornerRadiusDp <= 4 -> "Sharp corners"
            posterState.cornerRadiusDp <= 12 -> "Rounded corners"
            else -> "Soft pill corners"
        }

        return listOf(
            Preference.PreferenceGroup(
                title = "Details Page Look",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.CustomPreference(
                        title = "Details Page Background",
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            VisualOptionSectionHeader(
                                title = "Background Atmosphere",
                                subtitle = "Applies to Manga, Anime, and Novel details pages",
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ChimanewVisualOptionTile(
                                    title = "Cinematic Blur",
                                    subtitle = "Blurred artwork canvas",
                                    isSelected = detailsBackgroundMode == 0,
                                    onClick = { preferences.detailsBackgroundMode().set(0) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    DetailsBackgroundWireframe(mode = 0)
                                }
                                ChimanewVisualOptionTile(
                                    title = "Ambient Glow",
                                    subtitle = "Cover color aura",
                                    isSelected = detailsBackgroundMode == 1,
                                    onClick = { preferences.detailsBackgroundMode().set(1) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    DetailsBackgroundWireframe(mode = 1)
                                }
                                ChimanewVisualOptionTile(
                                    title = "Solid Theme",
                                    subtitle = "Classic clean dark",
                                    isSelected = detailsBackgroundMode == 2,
                                    onClick = { preferences.detailsBackgroundMode().set(2) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    DetailsBackgroundWireframe(mode = 2)
                                }
                            }
                        }
                    },
                    Preference.PreferenceItem.CustomPreference(
                        title = "Details Header Layout",
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            VisualOptionSectionHeader(
                                title = "Header Layout",
                                subtitle = "Choose how the cover, title, and banner are arranged",
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ChimanewVisualOptionTile(
                                    title = "Hero Banner",
                                    subtitle = "Wide banner & cover",
                                    isSelected = detailsPageLayout == 0,
                                    onClick = { preferences.detailsPageLayout().set(0) },
                                    modifier = Modifier.weight(1f),
                                    previewHeight = 76.dp,
                                ) {
                                    DetailsLayoutWireframe(layout = 0)
                                }
                                ChimanewVisualOptionTile(
                                    title = "Centered Cover",
                                    subtitle = "Large solo cover, no banner",
                                    isSelected = detailsPageLayout == 3,
                                    onClick = { preferences.detailsPageLayout().set(3) },
                                    modifier = Modifier.weight(1f),
                                    previewHeight = 76.dp,
                                ) {
                                    DetailsLayoutWireframe(layout = 3)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ChimanewVisualOptionTile(
                                    title = "Stacked Banner",
                                    subtitle = "Banner above cover",
                                    isSelected = detailsPageLayout == 1,
                                    onClick = { preferences.detailsPageLayout().set(1) },
                                    modifier = Modifier.weight(1f),
                                    previewHeight = 76.dp,
                                ) {
                                    DetailsLayoutWireframe(layout = 1)
                                }
                                ChimanewVisualOptionTile(
                                    title = "Classic Split",
                                    subtitle = "Side-by-side layout",
                                    isSelected = detailsPageLayout == 2,
                                    onClick = { preferences.detailsPageLayout().set(2) },
                                    modifier = Modifier.weight(1f),
                                    previewHeight = 76.dp,
                                ) {
                                    DetailsLayoutWireframe(layout = 2)
                                }
                            }
                        }
                    },
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.detailsBackdropArtwork(),
                        entries = persistentMapOf(
                            0 to "Wide HD Banner",
                            1 to "HD Poster",
                            2 to "Library Cover",
                            3 to "No Banner",
                        ),
                        title = "Header Banner Artwork",
                        subtitle = "%s",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.detailsAllowCoverFallback(),
                        title = "Fallback to Cover When No Banner Exists",
                        subtitle = "Softly blur the cover behind the header when no wide banner is available",
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Home Poster Cards",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.CustomPreference(
                        title = "Poster Size Presets",
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            VisualOptionSectionHeader(
                                title = "Shelf Poster Size",
                                subtitle = "Pick a preset or fine-tune corners and depth below",
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ChimanewVisualOptionTile(
                                    title = "Compact",
                                    isSelected = posterState.widthDp <= 108,
                                    onClick = { PosterCardStyleRepository.setWidthDp(100) },
                                    modifier = Modifier.weight(1f),
                                    previewHeight = 54.dp,
                                ) {
                                    PosterSizeWireframe(cardCount = 4)
                                }
                                ChimanewVisualOptionTile(
                                    title = "Balanced",
                                    isSelected = posterState.widthDp in 109..136,
                                    onClick = { PosterCardStyleRepository.setWidthDp(126) },
                                    modifier = Modifier.weight(1f),
                                    previewHeight = 54.dp,
                                ) {
                                    PosterSizeWireframe(cardCount = 3)
                                }
                                ChimanewVisualOptionTile(
                                    title = "Large",
                                    isSelected = posterState.widthDp > 136,
                                    onClick = { PosterCardStyleRepository.setWidthDp(152) },
                                    modifier = Modifier.weight(1f),
                                    previewHeight = 54.dp,
                                ) {
                                    PosterSizeWireframe(cardCount = 2)
                                }
                            }
                        }
                    },
                    Preference.PreferenceItem.TextPreference(
                        title = "Fine-Tune Posters, Corners & Shadows",
                        subtitle = "$posterSizeLabel posters • $cornerStyleLabel",
                        onClick = { navigator.push(PosterCustomizationSettingsScreen()) },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.showProgressBars(),
                        title = stringResource(MR.strings.pref_nuvio_show_progress),
                        subtitle = "Show reading progress strip along the bottom of cards",
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.showUnreadBadges(),
                        title = stringResource(MR.strings.pref_nuvio_show_unread_badge),
                        subtitle = "Show unread chapter or episode counts on poster corners",
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Navigation & Motion",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.navbarAutoHideOnScroll(),
                        title = stringResource(MR.strings.pref_chimanew_navbar_autohide),
                        subtitle = stringResource(MR.strings.pref_chimanew_navbar_autohide_summary),
                    ),
                ),
            ),
        )
    }
}
