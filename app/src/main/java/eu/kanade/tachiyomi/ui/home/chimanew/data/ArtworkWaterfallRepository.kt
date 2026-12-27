// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.data

import android.app.Application
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_ANIME
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_MANGA
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_NOVEL
import eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.ChimanewDiagnostics
import eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.DiagnosticCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.track.repository.TrackRepository
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class CategoryArtworkRule(
    val categoryId: Long,
    val coverSources: List<String> = emptyList(), // e.g. ["MANGADEX", "ANILIST"]
    val bannerSources: List<String> = emptyList(), // e.g. ["ANILIST", "BANGUMI"]
    val coverFallback: String = FALLBACK_WATERFALL, // "waterfall", "default"
    val bannerFallback: String = FALLBACK_WATERFALL, // "waterfall", "none"
    // Backward compatibility with v2.6.54:
    val coverSource: String? = null,
    val bannerSource: String? = null,
    val fallbackMode: String? = null,
) {
    companion object {
        const val FALLBACK_WATERFALL = "waterfall"
        const val FALLBACK_DEFAULT = "default"
        const val FALLBACK_NONE = "none"
    }

    fun effectiveCoverSources(): List<String> {
        if (coverSources.isNotEmpty()) return coverSources
        if (!coverSource.isNullOrBlank()) {
            return when (coverSource.lowercase()) {
                "waterfall" -> emptyList()
                "default" -> listOf("DEFAULT")
                else -> listOf(coverSource.uppercase())
            }
        }
        return emptyList()
    }

    fun effectiveBannerSources(): List<String> {
        if (bannerSources.isNotEmpty()) return bannerSources
        if (!bannerSource.isNullOrBlank()) {
            return when (bannerSource.lowercase()) {
                "waterfall" -> emptyList()
                "none", "default" -> listOf("NONE")
                else -> listOf(bannerSource.uppercase())
            }
        }
        return emptyList()
    }

    fun effectiveCoverFallback(): String {
        if (coverFallback.isNotBlank()) return coverFallback.lowercase()
        return if (fallbackMode == "strict") FALLBACK_DEFAULT else FALLBACK_WATERFALL
    }

    fun effectiveBannerFallback(): String {
        if (bannerFallback.isNotBlank()) return bannerFallback.lowercase()
        return if (fallbackMode == "strict") FALLBACK_NONE else FALLBACK_WATERFALL
    }
}

@Serializable
data class CategoryArtworkRulesConfig(
    val priorityCategoryIds: List<Long> = emptyList(),
    val rules: Map<String, CategoryArtworkRule> = emptyMap(),
    // Backward compatibility:
    val defaultCoverSource: String? = null,
    val defaultBannerSource: String? = null,
    val defaultFallbackMode: String? = null,
) {
    fun getRuleForManga(categoryIds: List<Long>): CategoryArtworkRule? {
        if (rules.isEmpty()) return null
        val catSet = categoryIds.toSet()
        for (catId in priorityCategoryIds) {
            if (catId in catSet) {
                rules[catId.toString()]?.let { return it }
            }
        }
        for (catId in categoryIds) {
            rules[catId.toString()]?.let { return it }
        }
        return null
    }
}

@Serializable
data class PersistedRating(
    val score10: Float,
    val score100: Int,
    val source: String,
)

@Serializable
data class PersistedBannerOption(
    val url: String,
    val source: String,
)

@Serializable
data class PersistedCoverOption(
    val url: String,
    val source: String,
    val subtitle: String? = null,
)

@Serializable
data class PersistedArtworkEntry(
    val bannerUrl: String? = null,
    val posterUrl: String? = null,
    val allBanners: List<String> = emptyList(),
    val allCovers: List<PersistedCoverOption> = emptyList(),
    val bannerOptions: List<PersistedBannerOption> = emptyList(),
    val ratings: List<PersistedRating> = emptyList(),
    val queriedProviders: List<String> = emptyList(),
)

data class CommunityRating(
    val score10: Float,
    val score100: Int,
    val source: String,
)

data class ArtworkBannerOption(
    val url: String,
    val source: String,
)

data class ArtworkCoverOption(
    val url: String,
    val source: String,
    val subtitle: String? = null,
)

data class UnifiedArtwork(
    val bannerUrl: String? = null,
    val posterUrl: String? = null,
    val allAvailableBanners: List<String> = emptyList(),
    val allAvailableCovers: List<ArtworkCoverOption> = emptyList(),
    val bannerOptions: List<ArtworkBannerOption> = emptyList(),
    val ratings: List<CommunityRating> = emptyList(),
    val queriedProviders: Set<String> = emptySet(),
)

class ArtworkWaterfallRepository(
    private val anilistRepo: AnilistCoverRepository = Injekt.get(),
    private val kitsuRepo: KitsuCoverRepository = Injekt.get(),
    private val mangadexRepo: MangadexCoverRepository = Injekt.get(),
    private val preferences: ChimanewPreferences = Injekt.get(),
    private val trackRepository: TrackRepository = Injekt.get(),
    private val json: Json = Injekt.get(),
    private val context: Application = Injekt.get(),
    private val naverRepo: NaverWebtoonCoverRepository = Injekt.get(),
    private val kuaikanRepo: KuaikanCoverRepository = Injekt.get(),
    private val bookwalkerRepo: BookWalkerCoverRepository = Injekt.get(),
    private val bangumiRepo: BangumiCoverRepository = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val getCategories: GetCategories = Injekt.get(),
    private val extraProviders: OmniArtworkExtraProviders = OmniArtworkExtraProviders(),
) {
    private val cache = ConcurrentHashMap<String, UnifiedArtwork>()
    private val mangaCategoriesCache = ConcurrentHashMap<Long, List<Long>>()
    private val inFlightResolutions = ConcurrentHashMap<String, Deferred<UnifiedArtwork>>()

    fun setMangaCategories(mangaId: Long, categoryIds: List<Long>) {
        mangaCategoriesCache[mangaId] = categoryIds
    }

    fun getMangaCategories(mangaId: Long): List<Long>? = mangaCategoriesCache[mangaId]

    @Volatile
    private var cachedRulesConfig: CategoryArtworkRulesConfig? = null
    @Volatile
    private var cachedRulesConfigTimestamp: Long = -1L

    fun getCategoryRulesConfig(): CategoryArtworkRulesConfig {
        val currentTimestamp = preferences.categoryArtworkRulesUpdated().get()
        val cached = cachedRulesConfig
        if (cached != null && cachedRulesConfigTimestamp == currentTimestamp) {
            return cached
        }
        val raw = preferences.categoryArtworkRulesConfig().get()
        val parsed = if (raw.isBlank()) {
            CategoryArtworkRulesConfig()
        } else {
            try {
                jsonHelper.decodeFromString<CategoryArtworkRulesConfig>(raw)
            } catch (_: Exception) {
                CategoryArtworkRulesConfig()
            }
        }
        cachedRulesConfig = parsed
        cachedRulesConfigTimestamp = currentTimestamp
        return parsed
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheFile by lazy { File(context.filesDir, "chimanew_artwork_waterfall_cache.json") }
    private val jsonHelper = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = false
        explicitNulls = false
        prettyPrint = false
    }
    private var saveJob: Job? = null

    init {
        scope.launch {
            if (preferences.artworkCacheSanitizedVersion().get() < 20682) {
                preferences.artworkCacheSanitizedVersion().set(20682)
                clearCache()
            } else {
                loadFromDisk()
            }
        }
    }

    private fun loadFromDisk() {
        try {
            if (cacheFile.exists()) {
                val content = cacheFile.readText()
                if (content.isNotBlank()) {
                    val persistedMap = jsonHelper.decodeFromString<Map<String, PersistedArtworkEntry>>(content)
                    for ((title, entry) in persistedMap) {
                        val bannersWithOptions = if (entry.bannerOptions.isNotEmpty()) {
                            entry.bannerOptions.map { ArtworkBannerOption(it.url, it.source) }
                        } else {
                            entry.allBanners.map { url ->
                                val inferredSource = when {
                                    url.contains("kitsu", ignoreCase = true) -> "KITSU"
                                    url.contains("pstatic", ignoreCase = true) || url.contains("naver", ignoreCase = true) -> "NAVER"
                                    url.contains("kkmh", ignoreCase = true) || url.contains("kuaikan", ignoreCase = true) -> "KUAIKAN"
                                    url.contains("bookwalker", ignoreCase = true) -> "BOOKWALKER"
                                    url.contains("bgm.tv", ignoreCase = true) || url.contains("bangumi", ignoreCase = true) -> "BANGUMI"
                                    url.contains("anilist", ignoreCase = true) -> "ANILIST"
                                    else -> "ANILIST"
                                }
                                ArtworkBannerOption(url, inferredSource)
                            }
                        }
                        // Purge any BookWalker portrait covers erroneously saved as banners
                        val cleanBannerOptions = bannersWithOptions.filterNot {
                            it.source.equals("BOOKWALKER", ignoreCase = true) || it.url.contains("bookwalker", ignoreCase = true)
                        }
                        val cleanAllBanners = (entry.allBanners.ifEmpty { bannersWithOptions.map { it.url } }).filterNot {
                            it.contains("bookwalker", ignoreCase = true)
                        }
                        val loadedQueried = if (entry.queriedProviders.isNotEmpty()) {
                            entry.queriedProviders.toSet()
                        } else {
                            val inferred = mutableSetOf<String>()
                            if (bannersWithOptions.any { it.source.equals("ANILIST", true) } || entry.allCovers.any { it.source.equals("AniList", true) }) inferred.add("ANILIST")
                            if (bannersWithOptions.any { it.source.equals("NAVER", true) } || entry.allCovers.any { it.source.equals("Naver", true) }) inferred.add("NAVER")
                            if (bannersWithOptions.any { it.source.equals("KUAIKAN", true) } || entry.allCovers.any { it.source.equals("Kuaikan", true) }) inferred.add("KUAIKAN")
                            if (bannersWithOptions.any { it.source.equals("BANGUMI", true) } || entry.allCovers.any { it.source.equals("Bangumi", true) }) inferred.add("BANGUMI")
                            if (bannersWithOptions.any { it.source.equals("KITSU", true) } || entry.allCovers.any { it.source.equals("Kitsu", true) }) inferred.add("KITSU")
                            if (entry.allCovers.any { it.source.equals("BookWalker", true) }) inferred.add("BOOKWALKER")
                            if (entry.allCovers.any { it.source.equals("MangaDex", true) }) inferred.add("MANGADEX")
                            if (entry.allCovers.any { it.source.equals("Comick", true) }) inferred.add("COMICK")
                            if (entry.allCovers.any { it.source.equals("MyAnimeList", true) || it.source.equals("MAL", true) }) inferred.add("MAL")
                            if (entry.allCovers.any { it.source.equals("RanobeDB", true) }) inferred.add("RANOBEDB")
                            inferred
                        }
                        val unified = UnifiedArtwork(
                            bannerUrl = null,
                            posterUrl = null,
                            allAvailableBanners = cleanAllBanners,
                            allAvailableCovers = entry.allCovers.map { ArtworkCoverOption(it.url, it.source, it.subtitle) },
                            bannerOptions = cleanBannerOptions,
                            ratings = entry.ratings.map { CommunityRating(it.score10, it.score100, it.source) },
                            queriedProviders = loadedQueried,
                        )
                        val finalKey = if (title.contains(":")) title else "manga:$title"
                        cache[finalKey] = unified
                        if (!title.contains(":")) {
                            cache[title] = unified
                        }
                    }
                }
            }
        } catch (e: Exception) {
            logcat(throwable = e) { "Failed to load persistent artwork cache from disk" }
        }
    }

    private fun scheduleSaveToDisk() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(1500L) // Debounce writes
            try {
                val snapshot = cache.mapValues { (_, value) ->
                    PersistedArtworkEntry(
                        bannerUrl = value.bannerUrl,
                        posterUrl = value.posterUrl,
                        allBanners = value.allAvailableBanners,
                        allCovers = value.allAvailableCovers.map { PersistedCoverOption(it.url, it.source, it.subtitle) },
                        bannerOptions = value.bannerOptions.map { PersistedBannerOption(it.url, it.source) },
                        ratings = value.ratings.map { PersistedRating(it.score10, it.score100, it.source) },
                        queriedProviders = value.queriedProviders.toList(),
                    )
                }
                val content = jsonHelper.encodeToString(snapshot)
                val tempFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
                tempFile.writeText(content)
                if (tempFile.exists()) {
                    if (cacheFile.exists()) {
                        cacheFile.delete()
                    }
                    tempFile.renameTo(cacheFile)
                }
            } catch (e: Exception) {
                logcat(throwable = e) { "Failed to save persistent artwork cache to disk" }
            }
        }
    }

    fun exportCacheJson(): String? {
        return try {
            if (cache.isNotEmpty()) {
                val snapshot = cache.mapValues { (_, value) ->
                    PersistedArtworkEntry(
                        bannerUrl = value.bannerUrl,
                        posterUrl = value.posterUrl,
                        allBanners = value.allAvailableBanners,
                        allCovers = value.allAvailableCovers.map { PersistedCoverOption(it.url, it.source, it.subtitle) },
                        bannerOptions = value.bannerOptions.map { PersistedBannerOption(it.url, it.source) },
                        ratings = value.ratings.map { PersistedRating(it.score10, it.score100, it.source) },
                        queriedProviders = value.queriedProviders.toList(),
                    )
                }
                jsonHelper.encodeToString(snapshot)
            } else if (cacheFile.exists()) {
                cacheFile.readText().takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (e: Exception) {
            logcat(throwable = e) { "Failed to export artwork waterfall cache for backup" }
            null
        }
    }

    fun importCacheJson(content: String?) {
        if (content.isNullOrBlank()) return
        try {
            // Validate JSON before overwriting disk cache
            jsonHelper.decodeFromString<Map<String, PersistedArtworkEntry>>(content)
            val tempFile = File(cacheFile.parentFile, "${cacheFile.name}.restore.tmp")
            tempFile.writeText(content)
            if (tempFile.exists()) {
                if (cacheFile.exists()) {
                    cacheFile.delete()
                }
                tempFile.renameTo(cacheFile)
            }
            loadFromDisk()
        } catch (e: Exception) {
            logcat(throwable = e) { "Failed to import artwork waterfall cache from backup" }
        }
    }

    fun makeKey(title: String, mediaType: Int = MEDIA_TYPE_MANGA): String {
        val clean = cleanTitle(title)
        val prefix = when (mediaType) {
            MEDIA_TYPE_ANIME -> "anime"
            MEDIA_TYPE_NOVEL -> "novel"
            else -> "manga"
        }
        return "$prefix:$clean"
    }

    fun isCached(title: String, mediaType: Int = MEDIA_TYPE_MANGA): Boolean =
        cache.containsKey(makeKey(title, mediaType)) || (mediaType == MEDIA_TYPE_MANGA && cache.containsKey(cleanTitle(title)))

    fun getEffectiveArtwork(
        raw: UnifiedArtwork,
        defaultCoverUrl: String? = null,
        mangaId: Long? = null,
        categoryIds: List<Long>? = null,
        mediaType: Int = MEDIA_TYPE_MANGA,
        entryTitle: String? = null,
    ): UnifiedArtwork {
        val excludedBanners = when {
            mangaId == null -> emptySet()
            mediaType == MEDIA_TYPE_ANIME -> preferences.animeExcludedBannerSources(mangaId).get()
            mediaType == MEDIA_TYPE_NOVEL -> preferences.novelExcludedBannerSources(mangaId).get()
            else -> preferences.mangaExcludedBannerSources(mangaId).get()
        }
        val excludedCovers = when {
            mangaId == null -> emptySet()
            mediaType == MEDIA_TYPE_ANIME -> preferences.animeExcludedCoverSources(mangaId).get()
            mediaType == MEDIA_TYPE_NOVEL -> preferences.novelExcludedCoverSources(mangaId).get()
            else -> preferences.mangaExcludedCoverSources(mangaId).get()
        }

        if (mangaId != null && categoryIds != null) {
            mangaCategoriesCache[mangaId] = categoryIds
        }
        val effCategories = categoryIds
            ?: (if (mangaId != null) mangaCategoriesCache[mangaId] else null)
            ?: emptyList()

        val rulesConfig = getCategoryRulesConfig()
        val rule = if (mediaType == MEDIA_TYPE_MANGA) rulesConfig.getRuleForManga(effCategories) else null

        val globalBannerOrder = when (mediaType) {
            MEDIA_TYPE_ANIME -> parsePriorityOrder(
                preferences.animeArtworkBannerOrder().get(),
                allowed = listOf("ANILIST", "KITSU", "BANGUMI", "DEFAULT"),
            )
            MEDIA_TYPE_NOVEL -> parsePriorityOrder(
                preferences.novelArtworkBannerOrder().get(),
                allowed = listOf("BOOKWALKER", "NAVER", "KUAIKAN", "BANGUMI", "ANILIST", "DEFAULT"),
            )
            else -> parsePriorityOrder(
                preferences.artworkBannerOrder().get().ifBlank { preferences.artworkWaterfallOrder().get() },
                allowed = listOf("NAVER", "KUAIKAN", "BANGUMI", "ANILIST", "KITSU"),
            )
        }.filterNot { it in excludedBanners }

        val globalCoverOrder = when (mediaType) {
            MEDIA_TYPE_ANIME -> parsePriorityOrder(
                preferences.animeArtworkCoverOrder().get(),
                allowed = listOf("ANILIST", "KITSU", "BANGUMI", "DEFAULT"),
            )
            MEDIA_TYPE_NOVEL -> parsePriorityOrder(
                preferences.novelArtworkCoverOrder().get(),
                allowed = listOf("RANOBEDB", "BOOKWALKER", "NAVER", "KUAIKAN", "BANGUMI", "ANILIST", "MAL", "DEFAULT"),
            )
            else -> parsePriorityOrder(
                preferences.artworkCoverOrder().get().ifBlank { preferences.artworkWaterfallOrder().get() },
                allowed = listOf("MANGADEX", "BOOKWALKER", "COMICK", "BANGUMI", "ANILIST", "NAVER", "KUAIKAN", "MAL", "KITSU", "DEFAULT"),
            )
        }.filterNot { it in excludedCovers }

        val defaultCover = defaultCoverUrl?.takeIf { it.isNotBlank() }
            ?: raw.allAvailableCovers.firstOrNull { it.source.equals("Default", ignoreCase = true) }?.url

        fun findBannerFromProvider(provider: String): String? {
            val p = provider.uppercase()
            val banner = raw.bannerOptions.firstOrNull { it.source.equals(p, ignoreCase = true) }?.url
                ?: when (p) {
                    "NAVER" -> raw.allAvailableBanners.firstOrNull { it.contains("pstatic", ignoreCase = true) || it.contains("naver", ignoreCase = true) }
                    "KUAIKAN" -> raw.allAvailableBanners.firstOrNull { it.contains("kkmh", ignoreCase = true) || it.contains("kuaikan", ignoreCase = true) }
                    "BANGUMI" -> raw.allAvailableBanners.firstOrNull { it.contains("bgm.tv", ignoreCase = true) || it.contains("bangumi", ignoreCase = true) }
                    "ANILIST" -> raw.allAvailableBanners.firstOrNull { it.contains("anilist", ignoreCase = true) }
                    "KITSU" -> raw.allAvailableBanners.firstOrNull { it.contains("kitsu", ignoreCase = true) }
                    else -> null
                }
            return if (!banner.isNullOrBlank() && !banner.contains("bookwalker", ignoreCase = true)) banner else null
        }

        fun findCoverFromProvider(provider: String): String? {
            val p = provider.uppercase()
            return when (p) {
                "DEFAULT" -> defaultCover
                else -> {
                    raw.allAvailableCovers.firstOrNull { it.source.equals(p, ignoreCase = true) }?.url
                        ?: when (p) {
                            "BOOKWALKER" -> raw.allAvailableCovers.firstOrNull { it.url.contains("bookwalker", ignoreCase = true) }?.url
                            "BANGUMI" -> raw.allAvailableCovers.firstOrNull { it.url.contains("bgm.tv", ignoreCase = true) || it.url.contains("bangumi", ignoreCase = true) }?.url
                            "NAVER" -> raw.allAvailableCovers.firstOrNull { it.url.contains("pstatic", ignoreCase = true) || it.url.contains("naver", ignoreCase = true) }?.url
                            "KUAIKAN" -> raw.allAvailableCovers.firstOrNull { it.url.contains("kkmh", ignoreCase = true) || it.url.contains("kuaikan", ignoreCase = true) }?.url
                            "MANGADEX" -> raw.allAvailableCovers.firstOrNull { it.url.contains("mangadex", ignoreCase = true) }?.url
                            "COMICK" -> raw.allAvailableCovers.firstOrNull { it.source.equals("Comick", ignoreCase = true) || it.url.contains("comick", ignoreCase = true) }?.url
                            "MAL" -> raw.allAvailableCovers.firstOrNull { it.source.equals("MyAnimeList", ignoreCase = true) || it.url.contains("myanimelist", ignoreCase = true) }?.url
                            "RANOBEDB" -> raw.allAvailableCovers.firstOrNull { it.source.equals("RanobeDB", ignoreCase = true) || it.url.contains("ranobedb", ignoreCase = true) }?.url
                            "ANILIST" -> raw.allAvailableCovers.firstOrNull { it.url.contains("anilist", ignoreCase = true) }?.url
                            "KITSU" -> raw.allAvailableCovers.firstOrNull { it.url.contains("kitsu", ignoreCase = true) }?.url
                            else -> null
                        }
                }
            }
        }

        val customBanner = if (mangaId != null) {
            val rawPref = when (mediaType) {
                MEDIA_TYPE_ANIME -> preferences.animeCustomBannerUrl(mangaId).get()
                MEDIA_TYPE_NOVEL -> preferences.novelCustomBannerUrl(mangaId).get()
                else -> preferences.mangaCustomBannerUrl(mangaId).get()
            }.takeIf { it.isNotBlank() }

            if (rawPref != null && !entryTitle.isNullOrBlank() && !isCustomBannerMatchedToEntry(rawPref, entryTitle, mediaType)) {
                logcat(LogPriority.WARN) { "Discarding mismatched custom banner '$rawPref' for '$entryTitle' (id=$mangaId)" }
                when (mediaType) {
                    MEDIA_TYPE_ANIME -> {
                        preferences.animeCustomBannerUrl(mangaId).delete()
                        preferences.animeBannerFocalX(mangaId).delete()
                        preferences.animeBannerFocalY(mangaId).delete()
                        preferences.animeBannerZoom(mangaId).delete()
                    }
                    MEDIA_TYPE_NOVEL -> {
                        preferences.novelCustomBannerUrl(mangaId).delete()
                        preferences.novelBannerFocalX(mangaId).delete()
                        preferences.novelBannerFocalY(mangaId).delete()
                        preferences.novelBannerZoom(mangaId).delete()
                    }
                    else -> {
                        preferences.mangaCustomBannerUrl(mangaId).delete()
                        preferences.mangaBannerFocalX(mangaId).delete()
                        preferences.mangaBannerFocalY(mangaId).delete()
                        preferences.mangaBannerZoom(mangaId).delete()
                    }
                }
                null
            } else {
                rawPref
            }
        } else null

        val isBannerDisabled = customBanner.equals("NONE", ignoreCase = true) || excludedBanners.contains("ALL")
        var effectiveBanner: String? = when {
            customBanner == null -> null
            customBanner.equals("NONE", ignoreCase = true) -> null
            customBanner.equals("COVER", ignoreCase = true) -> defaultCoverUrl
            else -> customBanner
        }
        if (effectiveBanner.isNullOrBlank() && !isBannerDisabled) {
            if (rule != null) {
                val candidateBannerSources = rule.effectiveBannerSources().filterNot { it in excludedBanners }
                for (source in candidateBannerSources) {
                    if (source.equals("NONE", ignoreCase = true) || source.equals("DEFAULT", ignoreCase = true)) {
                        effectiveBanner = null
                        break
                    }
                    val banner = findBannerFromProvider(source)
                    if (!banner.isNullOrBlank()) {
                        effectiveBanner = banner
                        break
                    }
                }
                if (effectiveBanner.isNullOrBlank() && !candidateBannerSources.any { it.equals("NONE", ignoreCase = true) || it.equals("DEFAULT", ignoreCase = true) }) {
                    if (rule.effectiveBannerFallback() == CategoryArtworkRule.FALLBACK_WATERFALL) {
                        for (provider in globalBannerOrder) {
                            val banner = findBannerFromProvider(provider)
                            if (!banner.isNullOrBlank()) {
                                effectiveBanner = banner
                                break
                            }
                        }
                    }
                }
            } else {
                for (provider in globalBannerOrder) {
                    val banner = findBannerFromProvider(provider)
                    if (!banner.isNullOrBlank()) {
                        effectiveBanner = banner
                        break
                    }
                }
            }
        }

        var effectivePoster: String? = null
        if (!excludedCovers.contains("ALL")) {
            if (rule != null) {
                val candidateCoverSources = rule.effectiveCoverSources().filterNot { it in excludedCovers }
                for (source in candidateCoverSources) {
                    if (source.equals("DEFAULT", ignoreCase = true)) {
                        effectivePoster = defaultCover
                        break
                    }
                    val cover = findCoverFromProvider(source)
                    if (!cover.isNullOrBlank()) {
                        effectivePoster = cover
                        break
                    }
                }
                if (effectivePoster.isNullOrBlank() && !candidateCoverSources.any { it.equals("DEFAULT", ignoreCase = true) }) {
                    if (rule.effectiveCoverFallback() == CategoryArtworkRule.FALLBACK_WATERFALL) {
                        for (provider in globalCoverOrder) {
                            val cover = findCoverFromProvider(provider)
                            if (!cover.isNullOrBlank()) {
                                effectivePoster = cover
                                break
                            }
                        }
                    } else {
                        effectivePoster = defaultCover
                    }
                }
            } else {
                for (provider in globalCoverOrder) {
                    val cover = findCoverFromProvider(provider)
                    if (!cover.isNullOrBlank()) {
                        effectivePoster = cover
                        break
                    }
                }
            }
        }

        if (effectivePoster.isNullOrBlank() && !defaultCover.isNullOrBlank()) {
            effectivePoster = defaultCover
        }

        return raw.copy(
            bannerUrl = effectiveBanner,
            posterUrl = effectivePoster,
        )
    }

    fun getCached(
        title: String,
        defaultCoverUrl: String? = null,
        mangaId: Long? = null,
        categoryIds: List<Long>? = null,
        mediaType: Int = MEDIA_TYPE_MANGA,
    ): UnifiedArtwork? {
        val key = makeKey(title, mediaType)
        val raw = cache[key] ?: (if (mediaType == MEDIA_TYPE_MANGA) cache[cleanTitle(title)] else null) ?: return null
        val effective = getEffectiveArtwork(raw, defaultCoverUrl, mangaId, categoryIds, mediaType, entryTitle = title)
        ChimanewDiagnostics.log(DiagnosticCategory.ARTWORK, "Cache") {
            "Memory cache HIT for '[$mediaType] $title': banner=${effective.bannerUrl}, poster=${effective.posterUrl}"
        }
        return effective
    }

    fun putCached(title: String, artwork: UnifiedArtwork, mediaType: Int = MEDIA_TYPE_MANGA) {
        val clean = cleanTitle(title)
        if (clean.isNotBlank()) {
            val key = makeKey(title, mediaType)
            cache[key] = artwork
            if (mediaType == MEDIA_TYPE_MANGA) {
                cache[clean] = artwork
            }
            scheduleSaveToDisk()
        }
    }

    fun isCustomBannerMatchedToEntry(
        bannerUrl: String,
        entryTitle: String,
        mediaType: Int = MEDIA_TYPE_MANGA,
    ): Boolean {
        if (bannerUrl.isBlank() || bannerUrl.equals("NONE", ignoreCase = true) || bannerUrl.equals("COVER", ignoreCase = true)) {
            return true
        }
        if (bannerUrl.startsWith("file:", ignoreCase = true) || bannerUrl.startsWith("content:", ignoreCase = true)) {
            return true
        }
        if (entryTitle.isBlank()) return true

        val key = makeKey(entryTitle, mediaType)
        val ownRaw = cache[key] ?: (if (mediaType == MEDIA_TYPE_MANGA) cache[cleanTitle(entryTitle)] else null)
        val ownBanners = ownRaw?.let { raw ->
            (raw.allAvailableBanners + raw.bannerOptions.map { it.url }).toSet()
        }.orEmpty()

        val prefix = when (mediaType) {
            MEDIA_TYPE_ANIME -> "anime:"
            MEDIA_TYPE_NOVEL -> "novel:"
            else -> "manga:"
        }
        val otherEntries = HashMap<String, Collection<String>>()
        for ((cacheKey, art) in cache) {
            if (art.allAvailableBanners.isEmpty() && art.bannerOptions.isEmpty()) continue
            val isSameMedia = cacheKey.startsWith(prefix) || (mediaType == MEDIA_TYPE_MANGA && !cacheKey.contains(":"))
            if (!isSameMedia) continue
            val otherTitle = cacheKey.substringAfter(':', cacheKey)
            val urls = if (art.bannerOptions.isNotEmpty()) {
                art.allAvailableBanners + art.bannerOptions.map { it.url }
            } else {
                art.allAvailableBanners
            }
            if (urls.isNotEmpty()) {
                otherEntries[otherTitle] = urls
            }
        }

        return !isCustomBannerOwnedByDifferentEntry(
            bannerUrl = bannerUrl,
            entryTitle = entryTitle,
            ownBanners = ownBanners,
            otherEntriesByTitle = otherEntries,
            anilistCachedTitlesById = { alId ->
                anilistRepo.getCached(alId)?.let { al ->
                    listOfNotNull(al.englishTitle, al.romajiTitle, al.nativeTitle) + al.synonyms
                }
            },
        )
    }

    fun clearCache() {
        cache.clear()
        mangaCategoriesCache.clear()
        try {
            if (cacheFile.exists()) {
                cacheFile.delete()
            }
        } catch (_: Exception) {}
        anilistRepo.clearCache()
        kitsuRepo.clearCache()
        mangadexRepo.clearCache()
        naverRepo.clearCache()
        kuaikanRepo.clearCache()
        bookwalkerRepo.clearCache()
        bangumiRepo.clearCache()
        extraProviders.clearCache()
        ChimanewDiagnostics.log(DiagnosticCategory.ARTWORK, "Cache") {
            "Cleared entire persistent artwork waterfall cache and all provider caches"
        }
    }

    fun checkAndHandlePriorityChange(): Boolean {
        val currentHash = "${getActiveBannerOrder().joinToString(",")}|${getActiveCoverOrder().joinToString(",")}"
        val savedHash = preferences.artworkPriorityOrderHash().get()
        if (savedHash.isNotBlank() && savedHash != currentHash) {
            preferences.artworkPriorityOrderHash().set(currentHash)
            ChimanewDiagnostics.log(DiagnosticCategory.ARTWORK, "Waterfall") {
                "Priority order changed. Marking artwork to re-evaluate according to new hierarchy."
            }
            return true
        } else if (savedHash.isBlank()) {
            preferences.artworkPriorityOrderHash().set(currentHash)
        }
        return false
    }

    fun getActiveBannerOrder(): List<String> = parsePriorityOrder(
        preferences.artworkBannerOrder().get().ifBlank { preferences.artworkWaterfallOrder().get() },
        allowed = listOf("NAVER", "KUAIKAN", "BANGUMI", "ANILIST", "KITSU"),
    )

    fun getActiveCoverOrder(): List<String> = parsePriorityOrder(
        preferences.artworkCoverOrder().get().ifBlank { preferences.artworkWaterfallOrder().get() },
        allowed = listOf("MANGADEX", "BOOKWALKER", "COMICK", "BANGUMI", "ANILIST", "NAVER", "KUAIKAN", "MAL", "KITSU", "DEFAULT"),
    )

    suspend fun resolveArtwork(
        rawTitle: String,
        anilistRemoteId: Long? = null,
        kitsuRemoteId: Long? = null,
        malRemoteId: Long? = null,
        mangaId: Long? = null,
        defaultCoverUrl: String? = null,
        forceRefresh: Boolean = false,
        altTitle: String? = null,
        categoryIds: List<Long>? = null,
        mediaType: Int = MEDIA_TYPE_MANGA,
        onProgress: ((UnifiedArtwork) -> Unit)? = null,
    ): UnifiedArtwork = withContext(Dispatchers.IO) {
        val title = cleanTitle(rawTitle)
        if (title.isBlank()) return@withContext UnifiedArtwork()

        val cacheKey = makeKey(title, mediaType)

        if (mangaId != null) {
            if (categoryIds != null) {
                mangaCategoriesCache[mangaId] = categoryIds
            } else if (!mangaCategoriesCache.containsKey(mangaId)) {
                try {
                    val cats = getCategories.await(mangaId).map { it.id }
                    mangaCategoriesCache[mangaId] = cats
                } catch (_: Exception) {}
            }
        }
        val effCategories = categoryIds
            ?: (if (mangaId != null) mangaCategoriesCache[mangaId] else null)
            ?: emptyList()

        if (forceRefresh) {
            cache.remove(cacheKey)
            if (mediaType == MEDIA_TYPE_MANGA) {
                cache.remove(title)
                mangadexRepo.removeTitleFromCache(title)
                if (!altTitle.isNullOrBlank()) {
                    mangadexRepo.removeTitleFromCache(altTitle)
                }
                mangadexRepo.resetRateLimit()
            }
        }

        if (mediaType == MEDIA_TYPE_ANIME) {
            val cachedEntry = cache[cacheKey]
            if (cachedEntry != null && !forceRefresh) {
                return@withContext getEffectiveArtwork(
                    raw = cachedEntry,
                    defaultCoverUrl = defaultCoverUrl,
                    mangaId = mangaId,
                    categoryIds = effCategories,
                    mediaType = MEDIA_TYPE_ANIME,
                    entryTitle = title,
                )
            }

            val inFlightKey = "$cacheKey|anime"
            val existing = if (!forceRefresh) inFlightResolutions[inFlightKey]?.takeIf { it.isActive } else null
            val rawUnified = if (existing != null) {
                existing.await()
            } else {
                val created = scope.async {
                    val banners = mutableListOf<String>()
                    val bannerOptions = mutableListOf<ArtworkBannerOption>()
                    val covers = mutableListOf<ArtworkCoverOption>()
                    val ratings = mutableListOf<CommunityRating>()

                    if (!defaultCoverUrl.isNullOrBlank()) {
                        covers.add(ArtworkCoverOption(url = defaultCoverUrl, source = "Default", subtitle = "Source Cover"))
                    }

                    coroutineScope {
                        val alDeferred = async {
                            withTimeoutOrNull(5000L) {
                                try {
                                    if (anilistRemoteId != null && anilistRemoteId > 0) {
                                        anilistRepo.fetchBatch(listOf(anilistRemoteId), isAnime = true)[anilistRemoteId]
                                    } else if (malRemoteId != null && malRemoteId > 0) {
                                        anilistRepo.fetchByMalId(malRemoteId, isAnime = true)
                                    } else {
                                        anilistRepo.fetchByTitle(title, isAnime = true)
                                    }
                                } catch (e: Exception) {
                                    logcat(LogPriority.WARN, e) { "Failed AniList anime fetch for $title" }
                                    null
                                }
                            }
                        }
                        val kitsuDeferred = async {
                            withTimeoutOrNull(5000L) {
                                try {
                                    if (kitsuRemoteId != null && kitsuRemoteId > 0) {
                                        kitsuRepo.fetchByKitsuId(kitsuRemoteId, isAnime = true)
                                    } else {
                                        kitsuRepo.fetchByTitle(title, isAnime = true)
                                    }
                                } catch (e: Exception) {
                                    logcat(LogPriority.WARN, e) { "Failed Kitsu anime fetch for $title" }
                                    null
                                }
                            }
                        }
                        val bangumiDeferred = async {
                            withTimeoutOrNull(5000L) {
                                try {
                                    bangumiRepo.fetchArtwork(title, isAnime = true)
                                } catch (e: Exception) {
                                    logcat(LogPriority.WARN, e) { "Failed Bangumi anime fetch for $title" }
                                    null
                                }
                            }
                        }

                        val alArt = alDeferred.await()
                        val kitsuArt = kitsuDeferred.await()
                        val bangumiArt = bangumiDeferred.await()

                        alArt?.bannerUrl?.takeIf { it.isNotBlank() }?.let {
                            banners.add(it)
                            bannerOptions.add(ArtworkBannerOption(it, "ANILIST"))
                        }
                        alArt?.extraLargeCoverUrl?.takeIf { it.isNotBlank() }?.let {
                            covers.add(ArtworkCoverOption(url = it, source = "AniList", subtitle = "TV Anime Poster"))
                        }
                        if (alArt?.score10 != null && alArt.score100 != null) {
                            ratings.add(CommunityRating(score10 = alArt.score10, score100 = alArt.score100, source = "AniList"))
                        }

                        kitsuArt?.bannerUrl?.takeIf { it.isNotBlank() }?.let {
                            banners.add(it)
                            bannerOptions.add(ArtworkBannerOption(it, "KITSU"))
                        }
                        kitsuArt?.extraBanners?.forEach { extraBanner ->
                            if (extraBanner.isNotBlank()) {
                                banners.add(extraBanner)
                                bannerOptions.add(ArtworkBannerOption(extraBanner, "KITSU"))
                            }
                        }
                        kitsuArt?.posterUrl?.takeIf { it.isNotBlank() }?.let {
                            covers.add(ArtworkCoverOption(url = it, source = "Kitsu", subtitle = "Key Visual"))
                        }
                        kitsuArt?.extraPosters?.forEachIndexed { idx, extraPoster ->
                            if (extraPoster.isNotBlank()) {
                                covers.add(ArtworkCoverOption(url = extraPoster, source = "Kitsu", subtitle = "Key Visual #${idx + 2}"))
                            }
                        }
                        if (kitsuArt?.score10 != null && kitsuArt.score100 != null) {
                            ratings.add(CommunityRating(score10 = kitsuArt.score10, score100 = kitsuArt.score100, source = "Kitsu"))
                        }

                        bangumiArt?.bannerUrl?.takeIf { it.isNotBlank() }?.let {
                            banners.add(it)
                            bannerOptions.add(ArtworkBannerOption(it, "BANGUMI"))
                        }
                        bangumiArt?.coverUrl?.takeIf { it.isNotBlank() }?.let {
                            covers.add(ArtworkCoverOption(url = it, source = "Bangumi", subtitle = "Official Anime Art"))
                        }
                        bangumiArt?.extraCovers?.forEachIndexed { idx, extraUrl ->
                            if (extraUrl.isNotBlank()) {
                                covers.add(ArtworkCoverOption(url = extraUrl, source = "Bangumi", subtitle = "Anime Visual #${idx + 2}"))
                            }
                        }
                        if (bangumiArt?.score10 != null && bangumiArt.score100 != null) {
                            ratings.add(CommunityRating(score10 = bangumiArt.score10, score100 = bangumiArt.score100, source = "Bangumi"))
                        }
                    }

                    val unified = UnifiedArtwork(
                        bannerUrl = null,
                        posterUrl = null,
                        allAvailableBanners = banners.distinct(),
                        allAvailableCovers = covers.distinctBy { it.url },
                        bannerOptions = bannerOptions.distinctBy { it.url },
                        ratings = ratings,
                        queriedProviders = setOf("ANILIST", "KITSU", "BANGUMI"),
                    )
                    cache[cacheKey] = unified
                    scheduleSaveToDisk()
                    unified
                }
                inFlightResolutions[inFlightKey] = created
                try {
                    created.await()
                } finally {
                    inFlightResolutions.remove(inFlightKey, created)
                }
            }

            return@withContext getEffectiveArtwork(
                raw = rawUnified,
                defaultCoverUrl = defaultCoverUrl,
                mangaId = mangaId,
                categoryIds = effCategories,
                mediaType = MEDIA_TYPE_ANIME,
                entryTitle = title,
            )
        }

        val rulesConfig = getCategoryRulesConfig()
        val rule = rulesConfig.getRuleForManga(effCategories)

        val excludedBanners = if (mangaId != null) preferences.mangaExcludedBannerSources(mangaId).get() else emptySet()
        val excludedCovers = if (mangaId != null) preferences.mangaExcludedCoverSources(mangaId).get() else emptySet()

        // If ALL sources excluded for both banner and cover, return default immediately
        if (excludedBanners.contains("ALL") && excludedCovers.contains("ALL")) {
            return@withContext UnifiedArtwork(
                bannerUrl = null,
                posterUrl = defaultCoverUrl,
                allAvailableBanners = emptyList(),
                allAvailableCovers = if (!defaultCoverUrl.isNullOrBlank()) {
                    listOf(ArtworkCoverOption(url = defaultCoverUrl, source = "Default", subtitle = "Source Cover"))
                } else emptyList(),
                bannerOptions = emptyList(),
                ratings = emptyList(),
                queriedProviders = setOf("ALL"),
            )
        }

        val bannerOrder = getActiveBannerOrder().filterNot { it in excludedBanners }
        val coverOrder = getActiveCoverOrder().filterNot { it in excludedCovers }

        val ruleCoverSources = rule?.effectiveCoverSources() ?: emptyList()
        val ruleBannerSources = rule?.effectiveBannerSources() ?: emptyList()
        val ruleCoverFallback = rule?.effectiveCoverFallback() ?: CategoryArtworkRule.FALLBACK_WATERFALL
        val ruleBannerFallback = rule?.effectiveBannerFallback() ?: CategoryArtworkRule.FALLBACK_WATERFALL

        val neededCoverSources = when {
            excludedCovers.contains("ALL") -> emptySet()
            rule != null -> {
                val explicit = ruleCoverSources.filterNot { it.equals("DEFAULT", ignoreCase = true) }.toSet()
                if (ruleCoverFallback == CategoryArtworkRule.FALLBACK_WATERFALL) {
                    explicit + coverOrder.filterNot { it.equals("DEFAULT", ignoreCase = true) }
                } else {
                    explicit
                }
            }
            else -> coverOrder.filterNot { it.equals("DEFAULT", ignoreCase = true) }.toSet()
        }

        val neededBannerSources = when {
            excludedBanners.contains("ALL") -> emptySet()
            rule != null -> {
                val explicit = ruleBannerSources.filterNot { it.equals("NONE", ignoreCase = true) || it.equals("DEFAULT", ignoreCase = true) }.toSet()
                if (ruleBannerFallback == CategoryArtworkRule.FALLBACK_WATERFALL) {
                    explicit + bannerOrder
                } else {
                    explicit
                }
            }
            else -> bannerOrder.toSet()
        }

        val requestedProviders = (neededCoverSources + neededBannerSources).map { it.uppercase() }.toSet()

        if (requestedProviders.isEmpty()) {
            return@withContext UnifiedArtwork(
                bannerUrl = null,
                posterUrl = defaultCoverUrl,
                allAvailableBanners = emptyList(),
                allAvailableCovers = if (!defaultCoverUrl.isNullOrBlank()) {
                    listOf(ArtworkCoverOption(url = defaultCoverUrl, source = "Default", subtitle = "Source Cover"))
                } else emptyList(),
                bannerOptions = emptyList(),
                ratings = emptyList(),
                queriedProviders = setOf("DEFAULT"),
            )
        }

        val isNaverRequested = "NAVER" in requestedProviders
        val isKuaikanRequested = "KUAIKAN" in requestedProviders
        val isBangumiRequested = "BANGUMI" in requestedProviders
        val isBookWalkerRequested = "BOOKWALKER" in requestedProviders
        val isKitsuRequested = "KITSU" in requestedProviders
        val isMangaDexRequested = "MANGADEX" in requestedProviders
        val isAniListRequested = "ANILIST" in requestedProviders
        val isComickRequested = "COMICK" in requestedProviders
        val isMalRequested = "MAL" in requestedProviders
        val isRanobeDbRequested = "RANOBEDB" in requestedProviders || mediaType == MEDIA_TYPE_NOVEL
        val needsAsianBridge = isNaverRequested || isKuaikanRequested || isBangumiRequested || isBookWalkerRequested || isMalRequested || isMangaDexRequested || isRanobeDbRequested

        val cachedEntry = cache[cacheKey] ?: (if (mediaType == MEDIA_TYPE_MANGA) cache[title] else null)
        if (cachedEntry != null && !forceRefresh) {
            val missingProviders = requestedProviders - cachedEntry.queriedProviders
            if (missingProviders.isEmpty()) {
                val cached = getEffectiveArtwork(cachedEntry, defaultCoverUrl, mangaId, effCategories, mediaType, entryTitle = title)
                ChimanewDiagnostics.log(DiagnosticCategory.ARTWORK, "Waterfall") {
                    "Resolved from cache for '$title': banner=${cached.bannerUrl}, poster=${cached.posterUrl}"
                }
                return@withContext cached
            }
        }

        // Coalesce concurrent requests for the same title so recompositions/scrolling never spawn duplicate cancelled network waterfalls.
        // If caller wants live streaming (onProgress != null), emit cached snapshot immediately and run with live callbacks when forced.
        val inFlightKey = "$cacheKey|${requestedProviders.sorted().joinToString(",")}"
        if (cachedEntry != null && onProgress != null) {
            onProgress(getEffectiveArtwork(cachedEntry, defaultCoverUrl, mangaId, effCategories, mediaType, entryTitle = title))
        }
        val existingDeferred = if (!forceRefresh && onProgress == null) inFlightResolutions[inFlightKey]?.takeIf { it.isActive } else null
        if (existingDeferred != null) {
            val sharedRaw = existingDeferred.await()
            return@withContext getEffectiveArtwork(sharedRaw, defaultCoverUrl, mangaId, effCategories, mediaType, entryTitle = title)
        }

        val missingProviders = if (cachedEntry != null) {
            requestedProviders - cachedEntry.queriedProviders
        } else {
            requestedProviders
        }

        ChimanewDiagnostics.log(DiagnosticCategory.ARTWORK, "Waterfall") {
            "Starting parallel network discovery for '$rawTitle' (clean='$title', missing=$missingProviders, AL=$anilistRemoteId, MAL=$malRemoteId, Kitsu=$kitsuRemoteId)"
        }

        val resolutionDeferred = scope.async {
            var effectiveAniListId = anilistRemoteId
            var effectiveKitsuId = kitsuRemoteId
            var effectiveMalId = malRemoteId
            var effectiveMangadexId: String? = null
            var effectiveAltTitle = altTitle

            if (mangaId != null) {
                try {
                    val mangaObj = getManga.await(mangaId)
                    if (mangaObj != null) {
                        if (effectiveMangadexId == null && mangaObj.url.contains("/manga/")) {
                            effectiveMangadexId = mangaObj.url.substringAfter("/manga/").substringBefore("/").substringBefore("?").trim().takeIf { it.length >= 32 }
                        }
                        if (effectiveAltTitle == null) {
                            val cTitle = cleanTitle(rawTitle)
                            val mTitle = mangaObj.title.trim()
                            val mOgTitle = mangaObj.ogTitle?.trim()
                            if (cTitle == cleanTitle(mTitle) && !mOgTitle.isNullOrBlank()) {
                                effectiveAltTitle = mOgTitle
                            } else if (!mTitle.isBlank() && cTitle != cleanTitle(mTitle)) {
                                effectiveAltTitle = mTitle
                            }
                        }
                    }

                    val tracks = trackRepository.getTracksByMangaId(mangaId)
                    val cleanRaw = cleanTitle(rawTitle)
                    val candidateMangaTitles = listOfNotNull(rawTitle, cleanRaw, mangaObj?.title, mangaObj?.ogTitle, effectiveAltTitle).distinct()
                    fun isTrackValid(trackTitle: String): Boolean {
                        if (trackTitle.isBlank()) return true
                        return isTitleMatch(trackTitle, candidateMangaTitles)
                    }

                    if (effectiveAniListId == null) {
                        effectiveAniListId = tracks.firstOrNull { it.trackerId == 2L && isTrackValid(it.title) }?.remoteId?.takeIf { it > 0 }
                    }
                    if (effectiveMalId == null) {
                        effectiveMalId = tracks.firstOrNull { it.trackerId == 1L && isTrackValid(it.title) }?.remoteId?.takeIf { it > 0 }
                    }
                    if (effectiveKitsuId == null) {
                        effectiveKitsuId = tracks.firstOrNull { it.trackerId == 3L && isTrackValid(it.title) }?.remoteId?.takeIf { it > 0 }
                    }
                    val mdTrack = tracks.firstOrNull { it.trackerId == 60L }
                    val mdUrlId = mdTrack?.remoteUrl?.substringAfter("/manga/")?.substringBefore("/")?.substringBefore("?")?.trim()?.takeIf { it.length >= 32 }
                    if (mdUrlId != null && isTrackValid(mdTrack.title)) {
                        effectiveMangadexId = mdUrlId
                    }
                } catch (_: Exception) {}
            }

            val mergeLock = Any()
            val banners = mutableListOf<String>()
            val bannerOptions = mutableListOf<ArtworkBannerOption>()
            val covers = mutableListOf<ArtworkCoverOption>()
            val ratings = mutableListOf<CommunityRating>()
            if (!defaultCoverUrl.isNullOrBlank()) {
                covers.add(ArtworkCoverOption(url = defaultCoverUrl, source = "Default", subtitle = "Source Cover"))
                bannerOptions.add(ArtworkBannerOption(url = defaultCoverUrl, source = "DEFAULT"))
            }

            fun emitProgressSnapshot() {
                val cb = onProgress ?: return
                val snapshot = synchronized(mergeLock) {
                    UnifiedArtwork(
                        bannerUrl = null,
                        posterUrl = null,
                        allAvailableBanners = (banners + (cachedEntry?.allAvailableBanners ?: emptyList())).distinct(),
                        allAvailableCovers = (covers + (cachedEntry?.allAvailableCovers ?: emptyList())).distinctBy { it.url },
                        bannerOptions = (bannerOptions + (cachedEntry?.bannerOptions ?: emptyList())).distinctBy { it.url },
                        ratings = (ratings + (cachedEntry?.ratings ?: emptyList())).distinctBy { it.source },
                        queriedProviders = (cachedEntry?.queriedProviders ?: emptySet()),
                    )
                }
                cb(getEffectiveArtwork(snapshot, defaultCoverUrl, mangaId, effCategories, mediaType, entryTitle = title))
            }

            // 1. ANILIST (Primary metadata & Rosetta Stone bridge for native Hangul/Hanzi/Japanese names + exact AniList/MAL IDs)
            val shouldQueryAniList = ("ANILIST" in missingProviders) ||
                (needsAsianBridge && ("ANILIST" !in (cachedEntry?.queriedProviders ?: emptySet()) || effectiveMalId == null))
            var alArt = if (shouldQueryAniList) {
                var art = if (effectiveAniListId != null && effectiveAniListId > 0) {
                    anilistRepo.getCached(effectiveAniListId) ?: anilistRepo.fetchBatch(listOf(effectiveAniListId))[effectiveAniListId]
                } else null

                if ((art == null || (art.bannerUrl == null && art.extraLargeCoverUrl == null)) && effectiveMalId != null && effectiveMalId > 0) {
                    art = anilistRepo.getCachedByMalId(effectiveMalId) ?: anilistRepo.fetchByMalId(effectiveMalId)
                }

                if (art == null || (art.bannerUrl == null && art.extraLargeCoverUrl == null)) {
                    art = anilistRepo.getCachedByTitle(title) ?: anilistRepo.fetchByTitle(title)
                }

                if (art != null && art.countryOfOrigin == null) {
                    val refreshed = if (effectiveAniListId != null && effectiveAniListId > 0) {
                        anilistRepo.fetchBatch(listOf(effectiveAniListId))[effectiveAniListId]
                    } else if (effectiveMalId != null && effectiveMalId > 0) {
                        anilistRepo.fetchByMalId(effectiveMalId)
                    } else {
                        anilistRepo.fetchByTitle(title)
                    }
                    if (refreshed != null) art = refreshed
                }
                art
            } else {
                if (effectiveAniListId != null && effectiveAniListId > 0) {
                    anilistRepo.getCached(effectiveAniListId)
                } else {
                    anilistRepo.getCachedByTitle(title)
                }
            }

            // Enrich exact AniList/MAL IDs from AniList Rosetta response even if user hasn't tracked the entry
            if (effectiveAniListId == null && alArt?.anilistId != null && alArt.anilistId > 0) {
                effectiveAniListId = alArt.anilistId
            }
            if (effectiveMalId == null && alArt?.malId != null && alArt.malId > 0) {
                effectiveMalId = alArt.malId
            }

            if (isAniListRequested && "ANILIST" in missingProviders) {
                var addedAniList = false
                synchronized(mergeLock) {
                    alArt?.bannerUrl?.takeIf { it.isNotBlank() }?.let {
                        banners.add(it)
                        bannerOptions.add(ArtworkBannerOption(it, "ANILIST"))
                        addedAniList = true
                    }
                    alArt?.extraLargeCoverUrl?.takeIf { it.isNotBlank() }?.let {
                        covers.add(ArtworkCoverOption(url = it, source = "AniList", subtitle = "HD Poster"))
                        addedAniList = true
                    }
                    if (alArt?.score10 != null && alArt.score100 != null) {
                        ratings.add(CommunityRating(score10 = alArt.score10, score100 = alArt.score100, source = "AniList"))
                    }
                }
                if (addedAniList) emitProgressSnapshot()
            }

            // Wikidata native-title fallback when AniList didn't provide Hangul/Hanzi/Japanese titles
            val wikidataNativeTitles = if (alArt?.nativeTitle.isNullOrBlank() && needsAsianBridge) {
                withTimeoutOrNull(2000L) { extraProviders.fetchWikidataNativeTitles(title) }.orEmpty()
            } else {
                emptyList()
            }
            val allNativeCandidates = listOfNotNull(alArt?.nativeTitle) + (alArt?.synonyms ?: emptyList()) + wikidataNativeTitles

            val globalEnglishQuery = listOfNotNull(
                alArt?.englishTitle?.takeIf { !containsHangul(it) && !containsHanzi(it) && !containsJapanese(it) },
                title.takeIf { !containsHangul(it) && !containsHanzi(it) && !containsJapanese(it) },
                alArt?.romajiTitle?.takeIf { !containsHangul(it) },
            ).firstOrNull()

            val japaneseQuery = allNativeCandidates.firstOrNull { containsJapanese(it) }
                ?: title.takeIf { containsJapanese(it) }
                ?: alArt?.romajiTitle?.takeIf { !containsHangul(it) }
                ?: title.takeIf { !containsHangul(it) }

            // Run ALL secondary providers IN PARALLEL and stream each provider live the instant it finishes!
            coroutineScope {
                // Jikan / MAL Pictures (usually ~25-150ms!)
                if (isMalRequested && "MAL" in missingProviders && effectiveMalId != null && effectiveMalId > 0L) {
                    launch {
                        val malCovers = withTimeoutOrNull(4500L) {
                            extraProviders.fetchJikanMangaPictures(effectiveMalId)
                        }.orEmpty()
                        if (malCovers.isNotEmpty()) {
                            synchronized(mergeLock) { covers.addAll(malCovers) }
                            emitProgressSnapshot()
                        }
                    }
                }

                // MangaDex (usually ~150-300ms!)
                val hasExistingMdCovers = cachedEntry?.allAvailableCovers?.any { it.source.equals("MangaDex", true) } == true
                val shouldQueryMangaDex = isMangaDexRequested && ("MANGADEX" in missingProviders || !hasExistingMdCovers || forceRefresh)
                if (shouldQueryMangaDex) {
                    launch {
                        val mdArt = withTimeoutOrNull(5500L) {
                            val byId = if (!effectiveMangadexId.isNullOrBlank()) {
                                if (forceRefresh) mangadexRepo.fetchCoversByMangaId(effectiveMangadexId, forceRefresh = true)
                                else mangadexRepo.getCached(effectiveMangadexId) ?: mangadexRepo.fetchCoversByMangaId(effectiveMangadexId)
                            } else null
                            byId
                                ?: (if (!forceRefresh) mangadexRepo.getCachedByTitle(title) else null)
                                ?: mangadexRepo.fetchCoversByTitle(
                                    rawTitle = title,
                                    forceRefresh = forceRefresh,
                                    anilistId = effectiveAniListId,
                                    malId = effectiveMalId,
                                )
                                ?: (if (!effectiveAltTitle.isNullOrBlank() && effectiveAltTitle != title) {
                                    mangadexRepo.fetchCoversByTitle(
                                        rawTitle = effectiveAltTitle,
                                        forceRefresh = forceRefresh,
                                        anilistId = effectiveAniListId,
                                        malId = effectiveMalId,
                                    )
                                } else null)
                        }
                        mdArt?.covers?.takeIf { it.isNotEmpty() }?.let { mdCovers ->
                            synchronized(mergeLock) {
                                mdCovers.forEach { c ->
                                    val volPart = c.volume?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }?.let { "Vol. $it" }
                                    val locPart = c.locale?.takeIf { it.isNotBlank() }?.uppercase()
                                    val sub = listOfNotNull(volPart, locPart).joinToString(" ").ifBlank { null }
                                    covers.add(ArtworkCoverOption(url = c.url, source = "MangaDex", subtitle = sub))
                                }
                            }
                            emitProgressSnapshot()
                        }
                    }
                }

                // Kitsu (multi-result, usually ~250ms!)
                if (isKitsuRequested && "KITSU" in missingProviders) {
                    launch {
                        val kitsuArt = withTimeoutOrNull(4500L) {
                            if (effectiveKitsuId != null && effectiveKitsuId > 0) {
                                kitsuRepo.getCached(effectiveKitsuId) ?: kitsuRepo.fetchByKitsuId(effectiveKitsuId)
                            } else {
                                kitsuRepo.getCachedByTitle(title) ?: kitsuRepo.fetchByTitle(title)
                            }
                        }
                        if (kitsuArt != null) {
                            var added = false
                            synchronized(mergeLock) {
                                kitsuArt.bannerUrl?.takeIf { it.isNotBlank() }?.let {
                                    banners.add(it)
                                    bannerOptions.add(ArtworkBannerOption(it, "KITSU"))
                                    added = true
                                }
                                kitsuArt.extraBanners.forEach { extraBanner ->
                                    if (extraBanner.isNotBlank()) {
                                        banners.add(extraBanner)
                                        bannerOptions.add(ArtworkBannerOption(extraBanner, "KITSU"))
                                        added = true
                                    }
                                }
                                kitsuArt.posterUrl?.takeIf { it.isNotBlank() }?.let {
                                    covers.add(ArtworkCoverOption(url = it, source = "Kitsu", subtitle = "Official Poster"))
                                    added = true
                                }
                                kitsuArt.extraPosters.forEachIndexed { idx, extraPoster ->
                                    if (extraPoster.isNotBlank()) {
                                        covers.add(ArtworkCoverOption(url = extraPoster, source = "Kitsu", subtitle = "Official Poster #${idx + 2}"))
                                        added = true
                                    }
                                }
                                if (kitsuArt.score10 != null && kitsuArt.score100 != null) {
                                    ratings.add(CommunityRating(score10 = kitsuArt.score10, score100 = kitsuArt.score100, source = "Kitsu"))
                                }
                            }
                            if (added) emitProgressSnapshot()
                        }
                    }
                }

                // ComicK
                if (isComickRequested && "COMICK" in missingProviders) {
                    launch {
                        val comickCovers = withTimeoutOrNull(4500L) {
                            extraProviders.fetchComickCovers(title, effectiveAltTitle ?: alArt?.romajiTitle)
                        }.orEmpty()
                        if (comickCovers.isNotEmpty()) {
                            synchronized(mergeLock) { covers.addAll(comickCovers) }
                            emitProgressSnapshot()
                        }
                    }
                }

                // AniList cross-format adaptation wide banners
                if (isAniListRequested && ("ANILIST" in missingProviders || forceRefresh)) {
                    launch {
                        val adaptBanners = withTimeoutOrNull(4500L) {
                            extraProviders.fetchAniListAdaptationBanners(title, alArt?.nativeTitle)
                        }.orEmpty()
                        if (adaptBanners.isNotEmpty()) {
                            synchronized(mergeLock) {
                                adaptBanners.forEach { opt ->
                                    banners.add(opt.url)
                                    bannerOptions.add(opt)
                                }
                            }
                            emitProgressSnapshot()
                        }
                    }
                }

                // Naver Comic + Webtoons Global
                if (isNaverRequested && "NAVER" in missingProviders) {
                    val isNotJapanese = alArt?.countryOfOrigin != "JP" && !containsJapanese(title)
                    val koreanQuery = (allNativeCandidates.firstOrNull { containsHangul(it) }
                        ?: title.takeIf { containsHangul(it) }
                        ?: if (isNotJapanese) title else null)
                    if (koreanQuery != null) {
                        launch {
                            val naverArt = withTimeoutOrNull(5000L) {
                                naverRepo.fetchArtwork(koreanQuery, globalQuery = globalEnglishQuery)
                            }
                            if (naverArt != null) {
                                var added = false
                                synchronized(mergeLock) {
                                    naverArt.bannerUrl?.takeIf { it.isNotBlank() }?.let {
                                        banners.add(it)
                                        bannerOptions.add(ArtworkBannerOption(it, "NAVER"))
                                        added = true
                                    }
                                    naverArt.extraBanners.forEach { extraBanner ->
                                        if (extraBanner.isNotBlank()) {
                                            banners.add(extraBanner)
                                            bannerOptions.add(ArtworkBannerOption(extraBanner, "NAVER"))
                                            added = true
                                        }
                                    }
                                    naverArt.coverUrl?.takeIf { it.isNotBlank() }?.let {
                                        covers.add(ArtworkCoverOption(url = it, source = "Naver", subtitle = "Official Korean Art"))
                                        added = true
                                    }
                                    naverArt.extraCovers.forEach { extraCover ->
                                        if (extraCover.isNotBlank()) {
                                            covers.add(ArtworkCoverOption(url = extraCover, source = "Naver", subtitle = "Webtoons Global Art"))
                                            added = true
                                        }
                                    }
                                }
                                if (added) emitProgressSnapshot()
                            }
                        }
                    }
                }

                // Kuaikan Manhua
                if (isKuaikanRequested && "KUAIKAN" in missingProviders) {
                    val isChinese = alArt?.countryOfOrigin == "CN" ||
                        containsHanzi(title) ||
                        allNativeCandidates.any { containsHanzi(it) }
                    val chineseQuery = allNativeCandidates.firstOrNull { containsHanzi(it) }
                        ?: title.takeIf { containsHanzi(it) }
                        ?: if (isChinese) title else null
                    if (chineseQuery != null) {
                        launch {
                            val kkArt = withTimeoutOrNull(4500L) {
                                kuaikanRepo.getCached(chineseQuery) ?: kuaikanRepo.fetchArtwork(chineseQuery)
                            }
                            if (kkArt != null) {
                                var added = false
                                synchronized(mergeLock) {
                                    kkArt.bannerUrl?.takeIf { it.isNotBlank() }?.let {
                                        banners.add(it)
                                        bannerOptions.add(ArtworkBannerOption(it, "KUAIKAN"))
                                        added = true
                                    }
                                    kkArt.coverUrl?.takeIf { it.isNotBlank() }?.let {
                                        covers.add(ArtworkCoverOption(url = it, source = "Kuaikan", subtitle = "Official Chinese Art"))
                                        added = true
                                    }
                                }
                                if (added) emitProgressSnapshot()
                            }
                        }
                    }
                }

                // BookWalker Japan (up to 6 volume covers)
                if (isBookWalkerRequested && "BOOKWALKER" in missingProviders && japaneseQuery != null && !containsHangul(japaneseQuery)) {
                    launch {
                        val bwArt = withTimeoutOrNull(4500L) {
                            bookwalkerRepo.getCached(japaneseQuery) ?: bookwalkerRepo.fetchArtwork(japaneseQuery)
                        }
                        if (bwArt != null) {
                            var added = false
                            synchronized(mergeLock) {
                                bwArt.coverUrl?.takeIf { it.isNotBlank() }?.let {
                                    covers.add(ArtworkCoverOption(url = it, source = "BookWalker", subtitle = "Official Tankōbon Art"))
                                    added = true
                                }
                                bwArt.extraCovers.forEachIndexed { idx, extraUrl ->
                                    if (extraUrl.isNotBlank()) {
                                        covers.add(ArtworkCoverOption(url = extraUrl, source = "BookWalker", subtitle = "Tankōbon Edition ${idx + 2}"))
                                        added = true
                                    }
                                }
                            }
                            if (added) emitProgressSnapshot()
                        }
                    }
                }

                // Bangumi (up to 4 subjects + anime visual banner)
                val bgmQuery = japaneseQuery
                    ?: allNativeCandidates.firstOrNull { containsHanzi(it) }
                    ?: allNativeCandidates.firstOrNull { containsHangul(it) }
                    ?: title
                if (isBangumiRequested && "BANGUMI" in missingProviders && bgmQuery.isNotBlank()) {
                    launch {
                        val bgmArt = withTimeoutOrNull(4500L) {
                            bangumiRepo.getCached(bgmQuery) ?: bangumiRepo.fetchArtwork(bgmQuery)
                        }
                        if (bgmArt != null) {
                            var added = false
                            synchronized(mergeLock) {
                                bgmArt.coverUrl?.takeIf { it.isNotBlank() }?.let {
                                    covers.add(ArtworkCoverOption(url = it, source = "Bangumi", subtitle = "Official Series Art"))
                                    added = true
                                }
                                bgmArt.extraCovers.forEachIndexed { idx, extraUrl ->
                                    if (extraUrl.isNotBlank()) {
                                        covers.add(ArtworkCoverOption(url = extraUrl, source = "Bangumi", subtitle = "Series Edition #${idx + 2}"))
                                        added = true
                                    }
                                }
                                bgmArt.bannerUrl?.takeIf { it.isNotBlank() && it != bgmArt.coverUrl }?.let {
                                    banners.add(it)
                                    bannerOptions.add(ArtworkBannerOption(it, "BANGUMI"))
                                    added = true
                                }
                                if (bgmArt.score10 != null && bgmArt.score100 != null) {
                                    ratings.add(CommunityRating(score10 = bgmArt.score10, score100 = bgmArt.score100, source = "Bangumi"))
                                }
                            }
                            if (added) emitProgressSnapshot()
                        }
                    }
                }

                // RanobeDB Light Novel covers
                if (isRanobeDbRequested && ("RANOBEDB" in missingProviders || forceRefresh)) {
                    launch {
                        val ranobeCovers = withTimeoutOrNull(4500L) {
                            extraProviders.fetchRanobeDbCovers(title, alArt?.nativeTitle)
                        }.orEmpty()
                        if (ranobeCovers.isNotEmpty()) {
                            synchronized(mergeLock) { covers.addAll(ranobeCovers) }
                            emitProgressSnapshot()
                        }
                    }
                }
            }

            val updatedQueriedProviders = (cachedEntry?.queriedProviders ?: emptySet()) + requestedProviders
            val rawResult = synchronized(mergeLock) {
                val mergedBanners = (banners + (cachedEntry?.allAvailableBanners ?: emptyList())).distinct()
                val mergedCovers = (covers + (cachedEntry?.allAvailableCovers ?: emptyList())).distinctBy { it.url }
                val mergedBannerOptions = (bannerOptions + (cachedEntry?.bannerOptions ?: emptyList())).distinctBy { it.url }
                val mergedRatings = (ratings + (cachedEntry?.ratings ?: emptyList())).distinctBy { it.source }

                UnifiedArtwork(
                    bannerUrl = null,
                    posterUrl = null,
                    allAvailableBanners = mergedBanners,
                    allAvailableCovers = mergedCovers,
                    bannerOptions = mergedBannerOptions,
                    ratings = mergedRatings,
                    queriedProviders = updatedQueriedProviders,
                )
            }
            if (rawResult.allAvailableBanners.isNotEmpty() || rawResult.allAvailableCovers.isNotEmpty() || rawResult.ratings.isNotEmpty()) {
                cache[cacheKey] = rawResult
                if (mediaType == MEDIA_TYPE_MANGA) {
                    cache[title] = rawResult
                }
                scheduleSaveToDisk()
            }
            rawResult
        }

        inFlightResolutions[inFlightKey] = resolutionDeferred
        val rawResult = try {
            resolutionDeferred.await()
        } finally {
            inFlightResolutions.remove(inFlightKey, resolutionDeferred)
        }

        val effective = getEffectiveArtwork(rawResult, defaultCoverUrl, mangaId, effCategories, mediaType, entryTitle = title)
        ChimanewDiagnostics.log(DiagnosticCategory.ARTWORK, "Waterfall") {
            "Parallel network discovery completed for '$title' -> banner=${effective.bannerUrl}, cover=${effective.posterUrl} (covers=${rawResult.allAvailableCovers.size}, banners=${rawResult.allAvailableBanners.size})"
        }
        logcat(priority = LogPriority.INFO) { "Resolved waterfall artwork for '$title': banner=${effective.bannerUrl}, cover=${effective.posterUrl}, coversCount=${rawResult.allAvailableCovers.size}, bannersCount=${rawResult.allAvailableBanners.size}" }
        return@withContext effective
    }

    companion object {
        private val HANGUL_REGEX = Regex("""[\uAC00-\uD7AF\u1100-\u11FF\u3130-\u318F]""")
        private val HANZI_REGEX = Regex("""[\u4E00-\u9FFF\u3400-\u4DBF]""")
        private val JAPANESE_REGEX = Regex("""[\u3040-\u309F\u30A0-\u30FF\u4E00-\u9FFF]""")

        fun containsHangul(text: String): Boolean = HANGUL_REGEX.containsMatchIn(text)
        fun containsHanzi(text: String): Boolean = HANZI_REGEX.containsMatchIn(text)
        fun containsJapanese(text: String): Boolean = JAPANESE_REGEX.containsMatchIn(text)

        private val TITLE_STOP_WORDS = setOf(
            "the", "a", "an", "and", "or", "of", "in", "to", "for", "with",
            "on", "at", "by", "from", "is", "it", "s", "no", "not", "i", "me", "my",
        )

        private val ANILIST_BANNER_ID_REGEX = Regex(
            """anilistcdn/media/(?:manga|anime)/banner/(\d+)(?:[-/.]|$)""",
            RegexOption.IGNORE_CASE,
        )

        fun extractAnilistMediaIdFromBannerUrl(bannerUrl: String): Long? {
            return ANILIST_BANNER_ID_REGEX.find(bannerUrl)?.groupValues?.getOrNull(1)?.toLongOrNull()
        }

        fun isCustomBannerOwnedByDifferentEntry(
            bannerUrl: String,
            entryTitle: String,
            ownBanners: Collection<String>,
            otherEntriesByTitle: Map<String, Collection<String>>,
            anilistCachedTitlesById: (Long) -> List<String>? = { null },
        ): Boolean {
            val candidate = bannerUrl.trim()
            if (candidate.isEmpty() || candidate.equals("NONE", ignoreCase = true) || candidate.equals("COVER", ignoreCase = true)) {
                return false
            }
            if (candidate.startsWith("file:", ignoreCase = true) || candidate.startsWith("content:", ignoreCase = true)) {
                return false
            }
            if (!isCustomBannerValidForEntry(candidate, entryTitle)) {
                return true
            }
            if (ownBanners.any { it.trim() == candidate }) {
                return false
            }

            // 1. Exact AniList media ID check (catches numeric filenames like 30013-xyz.jpg)
            val alId = extractAnilistMediaIdFromBannerUrl(candidate)
            if (alId != null) {
                val alTitles = anilistCachedTitlesById(alId)?.filter { it.isNotBlank() }.orEmpty()
                if (alTitles.isNotEmpty() && !isTitleMatch(entryTitle, alTitles)) {
                    return true
                }
            }

            // 2. Cross-entry waterfall ownership check (catches AniList, Kitsu, Naver, Webtoons, Kuaikan, Bangumi)
            val normalizedEntry = cleanTitle(entryTitle)
            for ((otherTitle, otherBanners) in otherEntriesByTitle) {
                if (otherBanners.any { it.trim() == candidate }) {
                    if (!isTitleMatch(normalizedEntry, listOf(otherTitle))) {
                        return true
                    }
                }
            }

            return false
        }

        fun isCustomBannerValidForEntry(bannerUrl: String, title: String): Boolean {
            if (bannerUrl.isBlank() || bannerUrl.equals("NONE", ignoreCase = true) || bannerUrl.equals("COVER", ignoreCase = true)) {
                return true
            }
            if (bannerUrl.startsWith("file:", ignoreCase = true) || bannerUrl.startsWith("content:", ignoreCase = true)) {
                return true
            }
            val filename = bannerUrl.substringAfterLast('/').substringBefore('?')
            // If filename contains a UUID or long hex string, it is opaque and cannot be matched against a title slug
            if (filename.contains(Regex("""[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}"""))) {
                return true
            }
            val rawSlug = filename.substringBeforeLast('.')
                .replace(Regex("""\.[a-f0-9]{5,}$""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""[-_]"""), " ")
                .trim()
                .lowercase()

            val slugTokens = rawSlug.split(" ")
                .filter { it.isNotBlank() && it.length > 2 && !it.all { ch -> ch.isDigit() } }

            // Require at least 2 readable word tokens (containing letters outside basic hex) to form a title slug
            val readableWordTokens = slugTokens.filter { token -> token.any { ch -> ch in 'g'..'z' } }
            if (readableWordTokens.size < 2) return true

            val cleanTitleTokens = normalizeForComparison(cleanTitle(title))
                .split(" ")
                .filter { it.isNotBlank() && it.length > 2 }
                .toSet()

            val latinTitleTokens = cleanTitleTokens.filter { token -> token.any { ch -> ch in 'a'..'z' } }
            if (latinTitleTokens.isEmpty()) {
                // Non-Latin title (Hangul, Japanese, Chinese, etc.). Cannot compare Latin slug against non-Latin script.
                return true
            }

            return readableWordTokens.any { it in latinTitleTokens }
        }

        fun isTitleMatch(queryTitle: String, candidateTitles: List<String>): Boolean {
            val qNorm = normalizeForComparison(queryTitle)
            if (qNorm.isBlank()) return false
            val qTokens = qNorm.split(" ").filter { it.isNotBlank() && it !in TITLE_STOP_WORDS }.toSet()

            for (candidate in candidateTitles) {
                val cNorm = normalizeForComparison(candidate)
                if (cNorm.isBlank()) continue
                if (qNorm == cNorm) return true
                val cTokens = cNorm.split(" ").filter { it.isNotBlank() && it !in TITLE_STOP_WORDS }.toSet()
                if (qTokens.isNotEmpty() && cTokens.isNotEmpty()) {
                    if (qTokens == cTokens) return true
                    val intersection = qTokens.intersect(cTokens).size
                    val shorterLen = minOf(qTokens.size, cTokens.size)
                    val longerLen = maxOf(qTokens.size, cTokens.size)
                    if (intersection.toFloat() / shorterLen >= 0.75f && intersection.toFloat() / longerLen >= 0.50f) {
                        return true
                    }
                } else if (qNorm.length >= 4 && cNorm.length >= 4) {
                    if (qNorm == cNorm) return true
                }
            }
            return false
        }

        fun normalizeForComparison(s: String): String {
            return s.lowercase()
                .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
        }

        fun cleanTitle(title: String): String {
            val cleaned = title
                .replace(Regex("""\s*[\(\[\{].*?[\)\]\}]"""), " ")
                .replace(Regex("""(?i)\s*-\s*(webtoon|manhwa|manga|comic|scanlations?|scan).*"""), " ")
                .replace(Regex("""(?i)\s+(?:season|s)\s*\d+.*"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            return cleaned.ifBlank { title.trim() }
        }

        fun parsePriorityOrder(
            raw: String,
            allowed: List<String> = listOf("NAVER", "KUAIKAN", "BOOKWALKER", "COMICK", "BANGUMI", "ANILIST", "MAL", "KITSU", "MANGADEX", "RANOBEDB", "DEFAULT"),
        ): List<String> {
            if (raw.isBlank()) return allowed
            val result = mutableListOf<String>()
            val mentioned = mutableSetOf<String>()
            var anySpecified = false
            for (token in raw.split(",")) {
                val trimmed = token.trim()
                if (trimmed.contains(":")) {
                    val parts = trimmed.split(":", limit = 2)
                    val id = parts[0].uppercase()
                    val enabled = parts[1].toBooleanStrictOrNull() ?: true
                    if (id in allowed) {
                        anySpecified = true
                        mentioned.add(id)
                        if (enabled && id !in result) {
                            result.add(id)
                        }
                    }
                } else if (trimmed.isNotBlank()) {
                    val id = trimmed.uppercase()
                    if (id in allowed) {
                        anySpecified = true
                        mentioned.add(id)
                        if (id !in result) {
                            result.add(id)
                        }
                    }
                }
            }
            if (!anySpecified) return allowed
            // Automatically enable newly added providers that weren't present in an older saved preference
            val unmentioned = allowed.filter { it !in mentioned && it != "DEFAULT" }
            if (unmentioned.isNotEmpty()) {
                val defaultIdx = result.indexOf("DEFAULT")
                if (defaultIdx >= 0) {
                    result.addAll(defaultIdx, unmentioned)
                } else {
                    result.addAll(unmentioned)
                }
            }
            return result
        }
    }
}
