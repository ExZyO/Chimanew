// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.data

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.POST
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.jsonMime
import eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.ChimanewDiagnostics
import eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.DiagnosticCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class BangumiArtwork(
    val bannerUrl: String? = null,
    val coverUrl: String? = null,
    val title: String? = null,
    val score10: Float? = null,
    val score100: Int? = null,
    val subjectId: Long? = null,
    val extraCovers: List<String> = emptyList(),
)

class BangumiCoverRepository(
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
    private val cache = ConcurrentHashMap<String, BangumiArtwork>()

    @Volatile
    private var rateLimitedUntil: Long = 0L

    private fun isRateLimited(): Boolean {
        return System.currentTimeMillis() < rateLimitedUntil
    }

    fun clearCache() {
        cache.clear()
        rateLimitedUntil = 0L
    }

    fun getCached(query: String, isAnime: Boolean = false): BangumiArtwork? {
        val key = normalizeKey(query)
        val cacheKey = if (isAnime) "anime:$key" else "manga:$key"
        return cache[cacheKey] ?: if (!isAnime) cache[key] else null
    }

    suspend fun fetchArtwork(query: String, isAnime: Boolean = false): BangumiArtwork? {
        val key = normalizeKey(query)
        if (key.isBlank()) return null
        val cacheKey = if (isAnime) "anime:$key" else "manga:$key"
        cache[cacheKey]?.let { return it }
        if (!isAnime) cache[key]?.let { return it }
        if (isRateLimited()) return null

        return withContext(Dispatchers.IO) {
            try {
                val typeVal = if (isAnime) 2 else 1 // 1 = Book / Manga, 2 = Anime
                val payload = buildJsonObject {
                    put("keyword", query.trim())
                    putJsonObject("filter") {
                        putJsonArray("type") {
                            add(typeVal)
                        }
                    }
                }

                val request = POST(
                    API_URL,
                    headers = okhttp3.Headers.Builder()
                        .add("User-Agent", USER_AGENT)
                        .build(),
                    body = payload.toString().toRequestBody(jsonMime),
                )

                val response = client.newCall(request).awaitSuccess()
                val bodyString = response.body.string()
                if (bodyString.isBlank()) return@withContext null

                val root = json.parseToJsonElement(bodyString) as? JsonObject ?: return@withContext null
                val data = root["data"] as? JsonArray

                if (!data.isNullOrEmpty()) {
                    val matchedSubjects = data.mapNotNull { elem ->
                        val obj = elem as? JsonObject ?: return@mapNotNull null
                        val name = obj["name"]?.jsonPrimitive?.contentOrNull
                        val nameCn = obj["name_cn"]?.jsonPrimitive?.contentOrNull
                        val candidateTitles = listOfNotNull(name, nameCn)
                        if (ArtworkWaterfallRepository.isTitleMatch(query, candidateTitles)) obj else null
                    }
                    val first = matchedSubjects.firstOrNull() ?: return@withContext null
                    val subjectId = first["id"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    val titleName = first["name"]?.jsonPrimitive?.contentOrNull
                        ?: first["name_cn"]?.jsonPrimitive?.contentOrNull

                    val allSubjectCovers = matchedSubjects.take(4).mapNotNull { subj ->
                        val imgs = subj["images"] as? JsonObject
                        val raw = imgs?.get("large")?.jsonPrimitive?.contentOrNull
                            ?: imgs?.get("common")?.jsonPrimitive?.contentOrNull
                            ?: subj["image"]?.jsonPrimitive?.contentOrNull
                        toHttps(raw)?.ifBlank { null }
                    }.distinct()
                    val coverUrl = allSubjectCovers.firstOrNull()
                    val extraCovers = allSubjectCovers.drop(1)

                    val ratingObj = first["rating"] as? JsonObject
                    val score = ratingObj?.get("score")?.jsonPrimitive?.floatOrNull?.takeIf { it > 0f }
                    val score100 = score?.let { (it * 10).toInt() }?.takeIf { it > 0 }

                    // Fetch anime adaptation visual if available for wide banner
                    var bannerUrl: String? = null
                    if (subjectId != null) {
                        try {
                            val relUrl = "https://api.bgm.tv/v0/subjects/$subjectId/subjects"
                            val relReq = GET(
                                relUrl,
                                headers = okhttp3.Headers.Builder().add("User-Agent", USER_AGENT).build(),
                            )
                            val relResp = client.newCall(relReq).awaitSuccess()
                            val relBody = relResp.body.string()
                            if (relBody.isNotBlank()) {
                                val relArray = json.parseToJsonElement(relBody) as? JsonArray
                                val animeSubject = relArray?.firstNotNullOfOrNull { elem ->
                                    val obj = elem as? JsonObject
                                    if (obj?.get("type")?.jsonPrimitive?.contentOrNull == "2") obj else null
                                }
                                val rawAnimeImg = (animeSubject?.get("images") as? JsonObject)?.get("large")?.jsonPrimitive?.contentOrNull
                                    ?: (animeSubject?.get("images") as? JsonObject)?.get("common")?.jsonPrimitive?.contentOrNull
                                val animeImg = toHttps(rawAnimeImg)
                                if (!animeImg.isNullOrBlank()) {
                                    bannerUrl = animeImg
                                }
                            }
                        } catch (_: Exception) {}
                    }

                    val artwork = BangumiArtwork(
                        bannerUrl = bannerUrl?.ifBlank { null },
                        coverUrl = coverUrl?.ifBlank { null },
                        title = titleName,
                        score10 = score,
                        score100 = score100,
                        subjectId = subjectId,
                        extraCovers = extraCovers,
                    )
                    cache[cacheKey] = artwork
                    if (!isAnime) cache[key] = artwork
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Bangumi") {
                        "Found Bangumi artwork for '$query': banner=$bannerUrl, cover=$coverUrl, score=$score"
                    }
                    logcat(priority = LogPriority.INFO) { "Fetched Bangumi artwork for '$query': cover=$coverUrl, banner=$bannerUrl" }
                    artwork
                } else {
                    val empty = BangumiArtwork()
                    cache[cacheKey] = empty
                    if (!isAnime) cache[key] = empty
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Bangumi") {
                        "No Bangumi hits for '$query'"
                    }
                    empty
                }
            } catch (e: Exception) {
                ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Bangumi", e) {
                    "Failed to fetch Bangumi artwork for '$query': ${e.message}"
                }
                val msg = e.message.orEmpty()
                if (msg.contains("429") || msg.contains("Too Many Requests", ignoreCase = true)) {
                    rateLimitedUntil = System.currentTimeMillis() + 60_000L
                    logcat(priority = LogPriority.WARN, throwable = e) { "Bangumi rate limited (429). Pausing calls for 60s." }
                } else {
                    logcat(priority = LogPriority.INFO, throwable = e) { "Failed to fetch Bangumi artwork for query: $query" }
                }
                null
            }
        }
    }

    private fun toHttps(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return if (url.startsWith("http://")) {
            url.replaceFirst("http://", "https://")
        } else {
            url
        }
    }

    companion object {
        private const val API_URL = "https://api.bgm.tv/v0/search/subjects"
        private const val USER_AGENT = "Chimanew/2.6.15 (Android; https://github.com/ExZyO/Chimanew)"

        fun normalizeKey(query: String): String {
            return query.trim().lowercase()
        }
    }
}
