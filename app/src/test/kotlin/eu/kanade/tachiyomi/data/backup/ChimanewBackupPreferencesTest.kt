package eu.kanade.tachiyomi.data.backup

import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.create.creators.PreferenceBackupCreator
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceRestorer
import eu.kanade.tachiyomi.ui.home.chimanew.data.CategoryArtworkRule
import eu.kanade.tachiyomi.ui.home.chimanew.data.CategoryArtworkRulesConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.model.Category

class ChimanewBackupPreferencesTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    @Test
    fun `filters per-entry ID preference keys while preserving all global home and caching settings`() {
        assertTrue(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_manga_banner_42"))
        assertTrue(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_manga_banner_fx_42"))
        assertTrue(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_manga_hero_banner_42"))
        assertTrue(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_manga_excluded_cover_sources_42"))
        assertTrue(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_anime_banner_zoom_7"))
        assertTrue(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_novel_banner_fy_9"))

        assertFalse(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_nuvio_show_hero"))
        assertFalse(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_home_shelf_order"))
        assertFalse(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_hero_categories"))
        assertFalse(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_artwork_cover_order"))
        assertFalse(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_category_artwork_rules_config"))
        assertFalse(PreferenceBackupCreator.isPerEntryIdPreferenceKey("pref_chimanew_details_background_mode"))
    }

    @Test
    fun `preference restorer skips legacy row-ID-bound per-entry banner keys from older backups`() {
        assertTrue(PreferenceRestorer.shouldSkipPerEntryIdPreferenceKey("pref_chimanew_manga_banner_15"))
        assertTrue(PreferenceRestorer.shouldSkipPerEntryIdPreferenceKey("pref_chimanew_manga_hero_banner_15"))
        assertTrue(PreferenceRestorer.shouldSkipPerEntryIdPreferenceKey("pref_chimanew_manga_banner_fx_15"))
        assertTrue(PreferenceRestorer.shouldSkipPerEntryIdPreferenceKey("pref_chimanew_anime_banner_8"))
        assertFalse(PreferenceRestorer.shouldSkipPerEntryIdPreferenceKey("pref_chimanew_details_background_mode"))
        assertFalse(PreferenceRestorer.shouldSkipPerEntryIdPreferenceKey("pref_chimanew_category_artwork_rules_config"))
    }

    @Test
    fun `backup and restore options round-trip artworkCache toggle with backward compatibility`() {
        val backupOff = BackupOptions(artworkCache = false)
        assertFalse(BackupOptions.fromBooleanArray(backupOff.asBooleanArray()).artworkCache)
        val backupOn = BackupOptions(artworkCache = true)
        assertTrue(BackupOptions.fromBooleanArray(backupOn.asBooleanArray()).artworkCache)
        // Older shorter array defaults artworkCache to true
        assertTrue(BackupOptions.fromBooleanArray(BooleanArray(17) { true }).artworkCache)

        val restoreOff = RestoreOptions(artworkCache = false)
        assertFalse(RestoreOptions.fromBooleanArray(restoreOff.asBooleanArray()).artworkCache)
        val restoreOn = RestoreOptions(artworkCache = true)
        assertTrue(RestoreOptions.fromBooleanArray(restoreOn.asBooleanArray()).artworkCache)
        assertTrue(RestoreOptions.fromBooleanArray(BooleanArray(9) { true }).artworkCache)
    }

    @Test
    fun `remaps category artwork rules to restored category IDs by category name`() {
        val originalConfig = CategoryArtworkRulesConfig(
            priorityCategoryIds = listOf(10L, 20L),
            rules = mapOf(
                "10" to CategoryArtworkRule(categoryId = 10L, coverSources = listOf("NAVER"), bannerSources = listOf("NAVER")),
                "20" to CategoryArtworkRule(categoryId = 20L, coverSources = listOf("MANGADEX"), bannerSources = listOf("ANILIST")),
            ),
        )
        val backupCategoriesById = mapOf(
            "10" to BackupCategory(name = "Manhwa", order = 0L, id = 10L),
            "20" to BackupCategory(name = "Manga", order = 1L, id = 20L),
        )
        val restoredCategoriesByName = mapOf(
            "Manhwa" to Category(id = 101L, name = "Manhwa", order = 0L, flags = 0L, hidden = false),
            "Manga" to Category(id = 202L, name = "Manga", order = 1L, flags = 0L, hidden = false),
        )

        val remappedJson = PreferenceRestorer.remapCategoryArtworkRulesJson(
            rawJson = json.encodeToString(originalConfig),
            backupCategoriesById = backupCategoriesById,
            categoriesByName = restoredCategoriesByName,
        )
        val remapped = json.decodeFromString<CategoryArtworkRulesConfig>(remappedJson)

        assertEquals(listOf(101L, 202L), remapped.priorityCategoryIds)
        assertEquals(101L, remapped.rules["101"]?.categoryId)
        assertEquals(listOf("NAVER"), remapped.rules["101"]?.coverSources)
        assertEquals(202L, remapped.rules["202"]?.categoryId)
        assertEquals(listOf("MANGADEX"), remapped.rules["202"]?.coverSources)
        assertEquals(2, remapped.rules.size)
    }
}
