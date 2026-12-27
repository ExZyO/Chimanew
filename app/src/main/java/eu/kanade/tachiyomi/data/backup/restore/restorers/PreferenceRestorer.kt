package eu.kanade.tachiyomi.data.backup.restore.restorers

import android.content.Context
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewHomeScreenModel
import eu.kanade.tachiyomi.ui.home.chimanew.data.CategoryArtworkRulesConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import eu.kanade.tachiyomi.data.backup.create.BackupCreateJob
import eu.kanade.tachiyomi.data.backup.create.creators.PreferenceBackupCreator
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.BooleanPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.FloatPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.IntPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.LongPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import eu.kanade.tachiyomi.data.library.anime.AnimeLibraryUpdateJob
import eu.kanade.tachiyomi.data.updater.AppUpdateJob
import eu.kanade.tachiyomi.source.sourcePreferences
import exh.EXHMigrations
import exh.log.xLogE
import tachiyomi.core.common.preference.AndroidPreferenceStore
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.plusAssign
import tachiyomi.domain.category.interactor.GetAnimeCategories
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.service.LibraryPreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class PreferenceRestorer(
    private val context: Context,
    private val getCategories: GetCategories = Injekt.get(),
    private val getAnimeCategories: GetAnimeCategories = Injekt.get(),
    private val preferenceStore: PreferenceStore = Injekt.get(),
) {
    suspend fun restoreApp(
        preferences: List<BackupPreference>,
        backupCategories: List<BackupCategory>?,
        backupAnimeCategories: List<BackupCategory>? = null,
    ) {
        restorePreferences(
            preferences,
            preferenceStore,
            backupCategories,
            backupAnimeCategories,
        )

        LibraryUpdateJob.setupTask(context)
        AnimeLibraryUpdateJob.setupTask(context)
        BackupCreateJob.setupTask(context)
        // KMK -->
        AppUpdateJob.setupTask(context)
        // KMK <--
        // EaZy Nuvio+ / Chimanew: Immediately refresh Home feed when synced/restored preferences are applied
        ChimanewHomeScreenModel.triggerRefresh()
    }

    suspend fun restoreSource(preferences: List<BackupSourcePreferences>) {
        preferences.forEach {
            val sourcePrefs = AndroidPreferenceStore(context, sourcePreferences(it.sourceKey))
            restorePreferences(it.prefs, sourcePrefs)
        }
    }

    private suspend fun restorePreferences(
        toRestore: List<BackupPreference>,
        preferenceStore: PreferenceStore,
        backupCategories: List<BackupCategory>? = null,
        backupAnimeCategories: List<BackupCategory>? = null,
    ) {
        val allCategories = if (backupCategories != null) getCategories.await() else emptyList()
        val categoriesByName = allCategories.associateBy { it.name }
        val backupCategoriesById = backupCategories?.associateBy { it.id.toString() }.orEmpty()
        val allAnimeCategories = if (backupAnimeCategories != null) getAnimeCategories.await() else emptyList()
        val animeCategoriesByName = allAnimeCategories.associateBy { it.name }
        val backupAnimeCategoriesById = backupAnimeCategories?.associateBy { it.id.toString() }.orEmpty()
        val prefs = preferenceStore.getAll()
        toRestore.forEach { (key, value) ->
            // Never restore legacy SQLite-row-ID-bound per-entry banner/framing/exclusion keys from
            // older backups — row IDs shift on restore and cause cross-entry mismatches (e.g. One Piece
            // banner on Your Throne). Per-entry artwork is restored cleanly by (source, url) via
            // BackupManga / BackupAnime instead.
            if (shouldSkipPerEntryIdPreferenceKey(key)) return@forEach
            try {
                when (value) {
                    is IntPreferenceValue -> {
                        if (prefs[key] is Int?) {
                            val newValue = when (key) {
                                LibraryPreferences.DEFAULT_CATEGORY_PREF_KEY -> {
                                    backupCategoriesById[value.value.toString()]
                                        ?.let { categoriesByName[it.name]?.id?.toInt() }
                                }
                                LibraryPreferences.DEFAULT_ANIME_CATEGORY_PREF_KEY -> {
                                    backupAnimeCategoriesById[value.value.toString()]
                                        ?.let { animeCategoriesByName[it.name]?.id?.toInt() }
                                }
                                else -> value.value
                            }

                            newValue?.let { preferenceStore.getInt(key).set(it) }
                        }
                    }
                    is LongPreferenceValue -> {
                        if (prefs[key] is Long?) {
                            preferenceStore.getLong(key).set(value.value)
                        }
                    }
                    is FloatPreferenceValue -> {
                        if (prefs[key] is Float?) {
                            preferenceStore.getFloat(key).set(value.value)
                        }
                    }
                    is StringPreferenceValue -> {
                        // Older backups stored this key publicly; restore either form into the private key.
                        if (key == JIMAKU_API_KEY || key == privateJimakuApiKey) {
                            preferenceStore.getString(privateJimakuApiKey).set(value.value)
                        } else if (key == CATEGORY_ARTWORK_RULES_CONFIG_KEY && backupCategories != null) {
                            val remapped = remapCategoryArtworkRulesJson(
                                rawJson = value.value,
                                backupCategoriesById = backupCategoriesById,
                                categoriesByName = categoriesByName,
                            )
                            preferenceStore.getString(key).set(remapped)
                        } else if (prefs[key] is String?) {
                            preferenceStore.getString(key).set(value.value)
                        }
                    }
                    is BooleanPreferenceValue -> {
                        if (prefs[key] is Boolean?) {
                            preferenceStore.getBoolean(key).set(value.value)
                        }
                    }
                    is StringSetPreferenceValue -> {
                        if (prefs[key] is Set<*>?) {
                            val restored = restoreCategoriesPreference(
                                key,
                                value.value,
                                preferenceStore,
                                backupCategoriesById,
                                categoriesByName,
                                backupAnimeCategoriesById,
                                animeCategoriesByName.mapValues { it.value.id },
                            )
                            if (!restored) {
                                // KMK -->
                                when (key) {
                                    SourcePreferences.PINNED_SOURCES_PREF_KEY ->
                                        restorePinnedSourcesPreference(
                                            key,
                                            value.value,
                                            preferenceStore,
                                        )
                                    else ->
                                        // KMK <--
                                        preferenceStore.getStringSet(key).set(value.value)
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                // KMK -->
                xLogE("Failed to restore preference <$key>", e)
                // KMK <--
            }
        }
    }

    private fun restoreCategoriesPreference(
        key: String,
        value: Set<String>,
        preferenceStore: PreferenceStore,
        backupCategoriesById: Map<String, BackupCategory>,
        categoriesByName: Map<String, Category>,
        backupAnimeCategoriesById: Map<String, BackupCategory>,
        animeCategoryIdsByName: Map<String, Long>,
    ): Boolean {
        if (key == HERO_CATEGORIES_PREF_KEY) {
            if (backupCategoriesById.isEmpty()) return false
            val ids = value.mapNotNull {
                backupCategoriesById[it]?.name?.let { name ->
                    categoriesByName[name]?.id?.toString()
                }
            }.toSet()
            preferenceStore.getStringSet(key).set(ids)
            return true
        }
        if (key == HERO_CATEGORIES_ANIME_PREF_KEY) {
            if (backupAnimeCategoriesById.isEmpty()) return false
            val ids = value.mapNotNull {
                backupAnimeCategoriesById[it]?.name?.let { name ->
                    animeCategoryIdsByName[name]?.toString()
                }
            }.toSet()
            preferenceStore.getStringSet(key).set(ids)
            return true
        }

        val categoryPreferences = LibraryPreferences.categoryPreferenceKeys + DownloadPreferences.categoryPreferenceKeys
        if (key !in categoryPreferences) return false

        val ids = value.mapNotNull {
            backupCategoriesById[it]?.name?.let { name ->
                categoriesByName[name]?.id?.toString()
            }
        }

        if (ids.isNotEmpty()) {
            preferenceStore.getStringSet(key) += ids
        }
        return true
    }

    private fun restorePinnedSourcesPreference(
        key: String,
        value: Set<String>,
        preferenceStore: PreferenceStore,
    ) {
        if (value.isEmpty()) return

        val valueToSet = EXHMigrations.migrateSourceIds(value)
        preferenceStore.getStringSet(key).set(valueToSet)
    }

    internal companion object {
        const val JIMAKU_API_KEY = "pref_jimaku_api_key"
        const val HERO_CATEGORIES_PREF_KEY = "pref_chimanew_hero_categories"
        const val HERO_CATEGORIES_ANIME_PREF_KEY = "pref_chimanew_hero_categories_anime"
        const val CATEGORY_ARTWORK_RULES_CONFIG_KEY = "pref_chimanew_category_artwork_rules_config"
        val privateJimakuApiKey = Preference.privateKey(JIMAKU_API_KEY)
        private val rulesJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = false
        }

        internal fun shouldSkipPerEntryIdPreferenceKey(key: String): Boolean {
            return PreferenceBackupCreator.isPerEntryIdPreferenceKey(key)
        }

        internal fun remapCategoryArtworkRulesJson(
            rawJson: String,
            backupCategoriesById: Map<String, BackupCategory>,
            categoriesByName: Map<String, Category>,
        ): String {
            if (rawJson.isBlank() || backupCategoriesById.isEmpty() || categoriesByName.isEmpty()) {
                return rawJson
            }
            return try {
                val parsed = rulesJson.decodeFromString<CategoryArtworkRulesConfig>(rawJson)
                val idRemap = backupCategoriesById.mapNotNull { (oldId, backupCat) ->
                    categoriesByName[backupCat.name]?.id?.let { newId -> oldId to newId }
                }.toMap()
                if (idRemap.isEmpty()) return rawJson

                val remappedPriority = parsed.priorityCategoryIds.mapNotNull { oldId ->
                    idRemap[oldId.toString()]
                }
                val remappedRules = parsed.rules.mapNotNull { (oldIdStr, rule) ->
                    val newId = idRemap[oldIdStr] ?: return@mapNotNull null
                    newId.toString() to rule.copy(categoryId = newId)
                }.toMap()

                rulesJson.encodeToString(
                    parsed.copy(
                        priorityCategoryIds = remappedPriority,
                        rules = remappedRules,
                    ),
                )
            } catch (_: Exception) {
                rawJson
            }
        }
    }
}
