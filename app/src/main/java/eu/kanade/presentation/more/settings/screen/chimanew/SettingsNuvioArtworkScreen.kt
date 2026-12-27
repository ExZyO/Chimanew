// EaZy Nuvio+ / Chimanew
package eu.kanade.presentation.more.settings.screen.chimanew

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_ANIME
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_MANGA
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_NOVEL
import eu.kanade.tachiyomi.ui.home.chimanew.data.ChimanewArtworkCleanup
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource as coreStringResource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object SettingsNuvioArtworkScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsNuvioArtworkScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_chimanew_artwork_category

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val preferences = remember { Injekt.get<ChimanewPreferences>() }
        var showResetDialog by rememberSaveable { mutableStateOf(false) }
        var showResetCustomBannersDialog by rememberSaveable { mutableStateOf(false) }
        var cacheSizeVersion by remember { mutableIntStateOf(0) }
        var readableCacheSize by remember { mutableStateOf("...") }

        LaunchedEffect(cacheSizeVersion) {
            readableCacheSize = withContext(Dispatchers.IO) {
                val bytes = ChimanewArtworkCleanup.computeArtworkCacheSizeBytes(context)
                ChimanewArtworkCleanup.formatCacheSize(context, bytes)
            }
        }

        if (showResetDialog) {
            AlertDialog(
                onDismissRequest = { showResetDialog = false },
                title = { Text(text = stringResource(MR.strings.pref_chimanew_reset_artwork_cache)) },
                text = {
                    Text(text = "Clear all cached artwork lookups and downloaded cover/banner image cache ($readableCacheSize)? Your chosen custom covers and banners will stay saved, and fresh artwork will load automatically when needed.")
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialog = false }) {
                        Text(text = stringResource(MR.strings.action_cancel))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showResetDialog = false
                            scope.launch {
                                val freed = ChimanewArtworkCleanup.clearAllArtworkCaches(context)
                                val freedText = ChimanewArtworkCleanup.formatCacheSize(context, freed)
                                cacheSizeVersion++
                                context.toast(context.coreStringResource(MR.strings.pref_chimanew_artwork_cache_cleared, freedText))
                            }
                        },
                    ) {
                        Text(text = "Clear")
                    }
                },
            )
        }

        if (showResetCustomBannersDialog) {
            AlertDialog(
                onDismissRequest = { showResetCustomBannersDialog = false },
                title = { Text(text = stringResource(MR.strings.pref_chimanew_reset_custom_banners)) },
                text = {
                    Text(text = "Remove all per-entry custom banner overrides and reposition settings across Manga, Anime, and Novels? This fixes any mismatched banners left over from older backups.")
                },
                dismissButton = {
                    TextButton(onClick = { showResetCustomBannersDialog = false }) {
                        Text(text = stringResource(MR.strings.action_cancel))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showResetCustomBannersDialog = false
                            scope.launch {
                                val count = ChimanewArtworkCleanup.resetAllCustomBanners(context)
                                cacheSizeVersion++
                                context.toast(context.coreStringResource(MR.strings.pref_chimanew_custom_banners_reset, count))
                            }
                        },
                    ) {
                        Text(text = "Reset")
                    }
                },
            )
        }

        return listOf(
            Preference.PreferenceGroup(
                title = "Artwork Priority & Waterfall",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = "Manga Artwork Priority & Waterfall",
                        subtitle = "Configure source waterfall order and toggle sources (MangaDex, AniList, Kitsu, Bangumi, BookWalker, Naver, Kuaikan)",
                        onClick = {
                            navigator.push(ArtworkPriorityCustomizerScreen(initialMediaType = MEDIA_TYPE_MANGA))
                        },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = "Anime Artwork Priority & Waterfall",
                        subtitle = "Configure anime-specific source waterfall order and toggle sources (AniList Anime, Kitsu Anime, Bangumi Anime)",
                        onClick = {
                            navigator.push(ArtworkPriorityCustomizerScreen(initialMediaType = MEDIA_TYPE_ANIME))
                        },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = "Novel Artwork Priority & Waterfall",
                        subtitle = "Configure novel-specific source waterfall order and toggle sources (BookWalker, Bangumi, AniList, Naver)",
                        onClick = {
                            navigator.push(ArtworkPriorityCustomizerScreen(initialMediaType = MEDIA_TYPE_NOVEL))
                        },
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Category Rules",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_chimanew_category_artwork_rules_title),
                        subtitle = stringResource(MR.strings.pref_chimanew_category_artwork_rules_summary),
                        onClick = {
                            navigator.push(CategoryArtworkRulesScreen())
                        },
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Display Settings",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.useAnilistArtworkInLibrary(),
                        title = stringResource(MR.strings.pref_nuvio_use_anilist_artwork_in_library),
                        subtitle = stringResource(MR.strings.pref_nuvio_use_anilist_artwork_in_library_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.useAnilistArtworkInDetails(),
                        title = stringResource(MR.strings.pref_chimanew_details_use_anilist),
                        subtitle = stringResource(MR.strings.pref_chimanew_details_use_anilist_summary),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = preferences.ambientCanvasStyle(),
                        entries = persistentMapOf(
                            0 to stringResource(MR.strings.pref_chimanew_artwork_ambient_cinematic_blur),
                            1 to stringResource(MR.strings.pref_chimanew_artwork_ambient_palette_mesh),
                            2 to stringResource(MR.strings.pref_chimanew_artwork_ambient_hybrid_texture),
                        ),
                        title = stringResource(MR.strings.pref_chimanew_artwork_ambient_style),
                        subtitle = stringResource(MR.strings.pref_chimanew_artwork_ambient_style_summary),
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Artwork Cache",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_chimanew_reset_artwork_cache),
                        subtitle = "${stringResource(MR.strings.used_cache, readableCacheSize)} - ${stringResource(MR.strings.pref_chimanew_reset_artwork_cache_summary)}",
                        onClick = {
                            showResetDialog = true
                        },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_chimanew_reset_custom_banners),
                        subtitle = stringResource(MR.strings.pref_chimanew_reset_custom_banners_summary),
                        onClick = {
                            showResetCustomBannersDialog = true
                        },
                    ),
                ),
            ),
        )
    }
}
