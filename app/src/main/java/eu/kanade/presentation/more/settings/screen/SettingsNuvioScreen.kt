// EaZy Nuvio+ / Chimanew
package eu.kanade.presentation.more.settings.screen

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.chimanew.SettingsNuvioAppearanceScreen
import eu.kanade.presentation.more.settings.screen.chimanew.SettingsNuvioArtworkScreen
import eu.kanade.presentation.more.settings.screen.chimanew.SettingsNuvioDiagnosticsScreen
import eu.kanade.presentation.more.settings.screen.chimanew.SettingsNuvioHeroScreen
import eu.kanade.presentation.more.settings.screen.chimanew.SettingsNuvioRatingsScreen
import eu.kanade.presentation.more.settings.screen.chimanew.SettingsNuvioShelvesScreen
import eu.kanade.presentation.more.settings.screen.chimanew.SettingsNuvioUpdatesScreen
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR

object SettingsNuvioScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsNuvioScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_nuvio

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow

        return listOf(
            Preference.PreferenceGroup(
                title = "Look & Feel",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = "Details & Card Style",
                        subtitle = "Visual picker for Details background, header layout, poster size, and badges",
                        icon = Icons.Outlined.Palette,
                        onClick = { navigator.push(SettingsNuvioAppearanceScreen) },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = "Home Hero Banner",
                        subtitle = "Visual picker for banner height, style, blur, auto-rotate, and featured feeds",
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = { navigator.push(SettingsNuvioHeroScreen) },
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Home Layout",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = "Shelves & Rows",
                        subtitle = "Reorder shelves, show or hide rows, and choose what tapping a card opens",
                        icon = Icons.Outlined.DashboardCustomize,
                        onClick = { navigator.push(SettingsNuvioShelvesScreen) },
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Artwork & Scores",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = "Artwork Sources & Priority",
                        subtitle = "Choose cover and banner providers for Manga, Anime, and Novels",
                        icon = Icons.Outlined.Collections,
                        onClick = { navigator.push(SettingsNuvioArtworkScreen) },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = "Community Ratings",
                        subtitle = "Score badges from AniList, MyAnimeList, and Kitsu",
                        icon = Icons.Outlined.StarOutline,
                        onClick = { navigator.push(SettingsNuvioRatingsScreen) },
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = "Updates & Tools",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = "Library & Smart Updates",
                        subtitle = "Tracker-assisted updates, launch checks, and update behavior",
                        icon = Icons.Outlined.Sync,
                        onClick = { navigator.push(SettingsNuvioUpdatesScreen) },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = "Diagnostics & Logs",
                        subtitle = "View or export logs for troubleshooting",
                        icon = Icons.Outlined.BugReport,
                        onClick = { navigator.push(SettingsNuvioDiagnosticsScreen) },
                    ),
                ),
            ),
        )
    }
}
