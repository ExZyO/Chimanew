// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.data

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.ChimanewDiagnostics
import eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.DiagnosticCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Headers
import okhttp3.OkHttpClient
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class KitsuMediaArtwork(
    val bannerUrl: String? = null,
    val posterUrl: String? = null,
    val score10: Float? = null,
    val score100: Int? = null,
    val extraBanners: List<String> = emptyList(),
    val extraPosters: List<String> = emptyList(),
)

class KitsuCoverRepository(
    rawClient: OkHttpClient = Injekt.get<NetworkHelper>().client,
    private val json: Json = Injekt.get(),
) {
    private val client: OkHttpClient by lazy {
        rawClient.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(4500, TimeUnit.MILLISECONDS)
            .build()
    }
    private val titleCache = ConcurrentHashMap<String, KitsuMediaArtwork>()
    private val idCache = ConcurrentHashMap<Long, KitsuMediaArtwork>()

    @Volatile
    private var rateLimitedUntil: Long = 0L

    private fun isRateLimited(): Boolean = System.currentTimeMillis() < rateLimitedUntil

    fun clearCache() {
        titleCache.clear()
        idCache.clear()
        rateLimitedUntil = 0L
    }

    fun getCached(kitsuId: Long): KitsuMediaArtwork? = idCache[kitsuId]

    fun getCachedByTitle(rawTitle: String, isAnime: Boolean = false): KitsuMediaArtwork? {
        val clean = cleanTitle(rawTitle)
        val key = if (isAnime) "anime:$clean" else "manga:$clean"
        return titleCache[key] ?: if (!isAnime) titleCache[clean] else null
    }

    suspend fun fetchByKitsuId(kitsuId: Long, isAnime: Boolean = false): KitsuMediaArtwork? {
        idCache[kitsuId]?.let { return it }
        if (isRateLimited()) return null
        val endpoint = if (isAnime) "anime" else "manga"
        return withContext(Dispatchers.IO) {
            try {
                val url = "$API_URL/$endpoint/$kitsuId"
                val headers = Headers.Builder()
                    .add("Accept", "application/vnd.api+json")
                    .add("User-Agent", "Chimanew/2.6.1")
                    .build()

                val response = client.newCall(GET(url, headers)).awaitSuccess()
                val body = response.body.string()
                val root = json.parseToJsonElement(body) as? JsonObject
                val dataObj = root?.get("data") as? JsonObject ?: return@withContext null
                val attributes = dataObj["attributes"] as? JsonObject ?: return@withContext null

                val bannerUrl = (attributes["coverImage"] as? JsonObject)?.let {
                    it["original"]?.jsonPrimitive?.contentOrNull.cleanString() ?: it["large"]?.jsonPrimitive?.contentOrNull.cleanString()
                }
                val posterUrl = (attributes["posterImage"] as? JsonObject)?.let {
                    it["original"]?.jsonPrimitive?.contentOrNull.cleanString() ?: it["large"]?.jsonPrimitive?.contentOrNull.cleanString()
                }
                val avgRating = attributes["averageRating"]?.jsonPrimitive?.contentOrNull?.toFloatOrNull()
                val score10 = avgRating?.let { it / 10f }
                val score100 = avgRating?.toInt()

                val artwork = KitsuMediaArtwork(bannerUrl, posterUrl, score10, score100)
                idCache[kitsuId] = artwork
                artwork
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                if (msg.contains("429") || msg.contains("Too Many Requests", ignoreCase = true)) {
                    rateLimitedUntil = System.currentTimeMillis() + 60_000L
                }
                logcat(throwable = e) { "Failed to fetch Kitsu artwork for ID: $kitsuId" }
                null
            }
        }
    }

    suspend fun fetchByTitle(rawTitle: String, isAnime: Boolean = false): KitsuMediaArtwork? {
        val title = cleanTitle(rawTitle)
        if (title.isBlank()) return null
        val cacheKey = if (isAnime) "anime:$title" else "manga:$title"
        titleCache[cacheKey]?.let { return it }
        if (!isAnime) {
            titleCache[title]?.let { return it }
        }
        if (isRateLimited()) return null

        val endpoint = if (isAnime) "anime" else "manga"
        return withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(title, "UTF-8")
                val url = "$API_URL/$endpoint?filter[text]=$encoded&page[limit]=5"
                val headers = Headers.Builder()
                    .add("Accept", "application/vnd.api+json")
                    .add("User-Agent", "Chimanew/2.6.1")
                    .build()

                val response = client.newCall(GET(url, headers)).awaitSuccess()
                val body = response.body.string()
                val root = json.parseToJsonElement(body) as? JsonObject
                val dataArr = root?.get("data") as? JsonArray ?: return@withContext null
                if (dataArr.isEmpty()) {
                    val empty = KitsuMediaArtwork()
                    titleCache[cacheKey] = empty
                    if (!isAnime) titleCache[title] = empty
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Kitsu") {
                        "No Kitsu results returned for '$title'"
                    }
                    return@withContext null
                }

                val candidateSummaries = mutableListOf<String>()
                val matchedAttrsList = dataArr.mapNotNull { item ->
                    val obj = item as? JsonObject ?: return@mapNotNull null
                    val attrs = obj["attributes"] as? JsonObject ?: return@mapNotNull null
                    val canonical = attrs["canonicalTitle"]?.jsonPrimitive?.contentOrNull
                    val titlesList = (attrs["titles"] as? JsonObject)?.values?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
                    val abbrevList = (attrs["abbreviatedTitles"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
                    val candidateTitles = listOfNotNull(canonical) + titlesList + abbrevList

                    candidateSummaries.add(canonical ?: "unknown")
                    if (isTitleMatch(title, candidateTitles)) attrs else null
                }

                if (matchedAttrsList.isEmpty()) {
                    val empty = KitsuMediaArtwork()
                    titleCache[cacheKey] = empty
                    if (!isAnime) titleCache[title] = empty
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Kitsu") {
                        "No title match for '$title' among Kitsu candidates: $candidateSummaries"
                    }
                    return@withContext null
                }

                val matchedObj = matchedAttrsList.first()
                val allBanners = matchedAttrsList.mapNotNull { attrs ->
                    (attrs["coverImage"] as? JsonObject)?.let {
                        it["original"]?.jsonPrimitive?.contentOrNull.cleanString()
                            ?: it["large"]?.jsonPrimitive?.contentOrNull.cleanString()
                    }
                }.distinct()
                val allPosters = matchedAttrsList.mapNotNull { attrs ->
                    (attrs["posterImage"] as? JsonObject)?.let {
                        it["original"]?.jsonPrimitive?.contentOrNull.cleanString()
                            ?: it["large"]?.jsonPrimitive?.contentOrNull.cleanString()
                    }
                }.distinct()

                val bannerUrl = allBanners.firstOrNull()
                val posterUrl = allPosters.firstOrNull()
                val avgRating = matchedObj["averageRating"]?.jsonPrimitive?.contentOrNull?.toFloatOrNull()
                val score10 = avgRating?.let { it / 10f }?.takeIf { it > 0f }
                val score100 = avgRating?.toInt()?.takeIf { it > 0 }

                val artwork = KitsuMediaArtwork(
                    bannerUrl = bannerUrl,
                    posterUrl = posterUrl,
                    score10 = score10,
                    score100 = score100,
                    extraBanners = allBanners.drop(1),
                    extraPosters = allPosters.drop(1),
                )
                titleCache[cacheKey] = artwork
                if (!isAnime) titleCache[title] = artwork
                ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Kitsu") {
                    "Found Kitsu match for '$title': canonical='${matchedObj["canonicalTitle"]?.jsonPrimitive?.contentOrNull}', banner=${!bannerUrl.isNullOrBlank()}, poster=${!posterUrl.isNullOrBlank()}"
                }
                artwork
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                if (msg.contains("429") || msg.contains("Too Many Requests", ignoreCase = true)) {
                    rateLimitedUntil = System.currentTimeMillis() + 60_000L
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Kitsu") {
                        "Kitsu rate limited (429). Pausing calls for 60s."
                    }
                } else {
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Kitsu", e) {
                        "Failed Kitsu search for '$title': ${e.message}"
                    }
                }
                logcat(throwable = e) { "Failed to fetch Kitsu artwork for title: $title" }
                null
            }
        }
    }

    companion object {
        private const val API_URL = "https://kitsu.io/api/edge"

        fun cleanTitle(title: String): String {
            val cleaned = title
                .replace(Regex("""\s*[\(\[\{].*?[\)\]\}]"""), " ")
                .replace(Regex("""(?i)\s*-\s*(webtoon|manhwa|manga|comic|scanlations?|scan).*"""), " ")
                .replace(Regex("""(?i)\s+(?:season|s)\s*\d+.*"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            return cleaned.ifBlank { title.trim() }
        }

        fun isTitleMatch(queryTitle: String, candidateTitles: List<String>): Boolean {
            val qNorm = normalizeForComparison(queryTitle)
            if (qNorm.isBlank()) return false
            val qTokens = qNorm.split(" ").filter { it.length > 2 }.toSet()

            for (candidate in candidateTitles) {
                val cNorm = normalizeForComparison(candidate)
                if (cNorm.isBlank()) continue
                if (qNorm == cNorm) return true
                if (qNorm.contains(cNorm) || cNorm.contains(qNorm)) {
                    val minLen = minOf(qNorm.length, cNorm.length)
                    val maxLen = maxOf(qNorm.length, cNorm.length)
                    if (minLen.toFloat() / maxLen >= 0.55f) return true
                }
                val cTokens = cNorm.split(" ").filter { it.length > 2 }.toSet()
                if (qTokens.isNotEmpty() && cTokens.isNotEmpty()) {
                    val intersection = qTokens.intersect(cTokens).size
                    val union = qTokens.union(cTokens).size
                    if (intersection.toFloat() / union >= 0.5f) return true
                }
            }
            return false
        }

        fun String?.cleanString(): String? {
            return this?.takeIf { it.isNotBlank() && it != "null" && it != "N/A" }
        }

        private fun normalizeForComparison(s: String): String {
            return s.lowercase()
                .replace(Regex("""[^a-z0-9\s]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
        }
    }
}
