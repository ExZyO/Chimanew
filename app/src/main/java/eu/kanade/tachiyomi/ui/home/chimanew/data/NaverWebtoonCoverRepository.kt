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
import okhttp3.OkHttpClient
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class NaverWebtoonArtwork(
    val bannerUrl: String? = null,
    val coverUrl: String? = null,
    val title: String? = null,
    val titleId: Long? = null,
    val extraBanners: List<String> = emptyList(),
    val extraCovers: List<String> = emptyList(),
)

class NaverWebtoonCoverRepository(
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
    private val cache = ConcurrentHashMap<String, NaverWebtoonArtwork>()

    @Volatile
    private var rateLimitedUntil: Long = 0L

    private fun isRateLimited(): Boolean {
        return System.currentTimeMillis() < rateLimitedUntil
    }

    fun clearCache() {
        cache.clear()
        rateLimitedUntil = 0L
    }

    fun getCached(query: String): NaverWebtoonArtwork? = cache[normalizeKey(query)]

    suspend fun fetchArtwork(query: String, globalQuery: String? = null): NaverWebtoonArtwork? {
        val cleanGlobal = globalQuery?.trim()?.takeIf { it.isNotBlank() && !containsHangul(it) }
        val key = if (cleanGlobal != null) "${normalizeKey(query)}|${normalizeKey(cleanGlobal)}" else normalizeKey(query)
        if (normalizeKey(query).isBlank()) return null
        cache[key]?.let { return it }
        if (isRateLimited()) return null

        val isHangul = containsHangul(query)
        return withContext(Dispatchers.IO) {
            try {
                val allBanners = mutableListOf<String>()
                val allCovers = mutableListOf<String>()
                var matchedTitle: String? = null
                var matchedTitleId: Long? = null

                fun absorb(art: NaverWebtoonArtwork?) {
                    if (art == null) return
                    art.bannerUrl?.takeIf { it.isNotBlank() && it !in allBanners }?.let { allBanners.add(it) }
                    art.coverUrl?.takeIf { it.isNotBlank() && it !in allCovers }?.let { allCovers.add(it) }
                    if (matchedTitle == null) matchedTitle = art.title
                    if (matchedTitleId == null) matchedTitleId = art.titleId
                }

                if (isHangul) {
                    absorb(fetchFromNaverComic(query))
                    // Also fetch Webtoons Global using English/Romaji title so users get BOTH Korean + Global artwork
                    val fallbackGlobal = cleanGlobal ?: if (allBanners.isEmpty() && allCovers.isEmpty()) query else null
                    if (fallbackGlobal != null) {
                        absorb(fetchFromWebtoonsGlobal(fallbackGlobal))
                    }
                } else {
                    absorb(fetchFromWebtoonsGlobal(query))
                    if (allBanners.isEmpty() || allCovers.isEmpty()) {
                        absorb(fetchFromNaverComic(query))
                    }
                }

                if (allBanners.isNotEmpty() || allCovers.isNotEmpty()) {
                    val merged = NaverWebtoonArtwork(
                        bannerUrl = allBanners.firstOrNull(),
                        coverUrl = allCovers.firstOrNull(),
                        title = matchedTitle ?: query,
                        titleId = matchedTitleId,
                        extraBanners = allBanners.drop(1),
                        extraCovers = allCovers.drop(1),
                    )
                    cache[key] = merged
                    cache[normalizeKey(query)] = merged
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Naver") {
                        "Found Naver/Webtoons artwork for '$query': banners=${allBanners.size}, covers=${allCovers.size}"
                    }
                    return@withContext merged
                }

                val empty = NaverWebtoonArtwork()
                cache[key] = empty
                cache[normalizeKey(query)] = empty
                ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Naver") {
                    "No Naver artwork found for '$query'"
                }
                empty
            } catch (e: Exception) {
                ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "Naver", e) {
                    "Failed to fetch Naver Webtoon artwork for '$query': ${e.message}"
                }
                val msg = e.message.orEmpty()
                if (msg.contains("429") || msg.contains("Too Many Requests", ignoreCase = true)) {
                    rateLimitedUntil = System.currentTimeMillis() + 60_000L
                    logcat(throwable = e) { "Naver Webtoon rate limited (429). Pausing calls for 60s." }
                } else {
                    logcat(throwable = e) { "Failed to fetch Naver Webtoon artwork for query: $query" }
                }
                null
            }
        }
    }

    private suspend fun fetchFromNaverComic(query: String): NaverWebtoonArtwork? {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val searchUrl = "https://comic.naver.com/api/search/all?keyword=$encoded"
        val request = GET(
            searchUrl,
            headers = okhttp3.Headers.Builder()
                .add("Referer", "https://comic.naver.com/webtoon")
                .add("User-Agent", USER_AGENT_DESKTOP)
                .build(),
        )

        val response = client.newCall(request).awaitSuccess()
        val bodyString = response.body.string()
        if (bodyString.isBlank()) return null

        val root = json.parseToJsonElement(bodyString) as? JsonObject ?: return null
        val searchWebtoonResult = root["searchWebtoonResult"] as? JsonObject
        val webtoonList = searchWebtoonResult?.get("searchViewList") as? JsonArray

        var titleId: Long? = null
        var thumbnailUrl: String? = null
        var matchedTitle: String? = null

        if (!webtoonList.isNullOrEmpty()) {
            val queryClean = query.replace(" ", "").lowercase()
            val matchedObj = webtoonList.firstNotNullOfOrNull { elem ->
                val obj = elem as? JsonObject ?: return@firstNotNullOfOrNull null
                val name = obj["titleName"]?.jsonPrimitive?.contentOrNull.orEmpty().replace(" ", "").lowercase()
                if (name == queryClean || (queryClean.length >= 4 && (name.startsWith(queryClean) || queryClean.startsWith(name)))) obj else null
            } ?: if (containsHangul(query)) {
                webtoonList.firstNotNullOfOrNull { elem ->
                    val obj = elem as? JsonObject ?: return@firstNotNullOfOrNull null
                    val name = obj["titleName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (name.contains(query.trim())) obj else null
                }
            } else null

            if (matchedObj != null) {
                titleId = matchedObj["titleId"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                thumbnailUrl = matchedObj["thumbnailUrl"]?.jsonPrimitive?.contentOrNull
                matchedTitle = matchedObj["titleName"]?.jsonPrimitive?.contentOrNull
            }
        }

        if (titleId == null) {
            // Check Nbooks comic/novel results as fallback
            val nbooks = (root["searchNbooksNovelResult"] as? JsonObject)?.get("searchViewList") as? JsonArray
                ?: (root["searchNbooksComicResult"] as? JsonObject)?.get("searchViewList") as? JsonArray
            if (!nbooks.isNullOrEmpty()) {
                val item = nbooks.firstOrNull() as? JsonObject
                matchedTitle = item?.get("titleName")?.jsonPrimitive?.contentOrNull
            }
        }

        if (titleId == null && thumbnailUrl.isNullOrBlank()) {
            return null
        }

        var bannerUrl: String? = null
        if (titleId != null) {
            bannerUrl = fetchNaverMobileHeaderBanner(titleId)
        }

        val bannerHttps = bannerUrl?.replace("http://", "https://")?.ifBlank { null }
        val coverHttps = thumbnailUrl?.replace("http://", "https://")?.ifBlank { null }

        logcat(priority = LogPriority.INFO) { "Fetched Naver Comic artwork for '$query': cover=$coverHttps, banner=$bannerHttps" }
        return NaverWebtoonArtwork(
            bannerUrl = bannerHttps,
            coverUrl = coverHttps,
            title = matchedTitle,
            titleId = titleId,
        )
    }

    private suspend fun fetchNaverMobileHeaderBanner(titleId: Long): String? {
        return try {
            val mobileUrl = "https://m.comic.naver.com/webtoon/list?titleId=$titleId"
            val request = GET(
                mobileUrl,
                headers = okhttp3.Headers.Builder()
                    .add("User-Agent", USER_AGENT_MOBILE)
                    .add("Referer", "https://m.comic.naver.com/")
                    .build(),
            )
            val response = client.newCall(request).awaitSuccess()
            val html = response.body.string()

            // Look for backImage high-res wide header
            val backImageMatch = BACK_IMAGE_REGEX.find(html)
            if (backImageMatch != null) {
                return backImageMatch.groupValues[1]
            }

            // Fallback: og:image
            val ogMatch = OG_IMAGE_REGEX.find(html)
            ogMatch?.groupValues?.get(1)
        } catch (e: Exception) {
            logcat(throwable = e) { "Failed to extract mobile header banner for Naver titleId $titleId" }
            null
        }
    }

    private suspend fun fetchFromWebtoonsGlobal(query: String): NaverWebtoonArtwork? {
        return try {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val searchUrl = "https://www.webtoons.com/en/search?keyword=$encoded"
            val request = GET(
                searchUrl,
                headers = okhttp3.Headers.Builder()
                    .add("User-Agent", USER_AGENT_DESKTOP)
                    .build(),
            )
            val response = client.newCall(request).awaitSuccess()
            val html = response.body.string()

            val cardMatches = WEBTOONS_CARD_LINK_REGEX.findAll(html).toList()
            if (cardMatches.isEmpty()) return null

            val qClean = query.replace(" ", "").lowercase()
            val queryWords = query.lowercase().split(Regex("""[^a-z0-9]+""")).filter { it.length >= 3 }
            val seriesUrl = cardMatches.map { it.groupValues[1] }.firstOrNull { u ->
                val slug = u.substringAfter("/en/").substringAfter("/").substringBefore("/list")
                val cleanSlug = slug.replace("-", "").lowercase()
                cleanSlug == qClean ||
                    (queryWords.size >= 2 && queryWords.count { slug.contains(it) } >= (queryWords.size * 0.7).toInt().coerceAtLeast(2)) ||
                    (queryWords.size == 1 && cleanSlug == queryWords[0])
            }
            if (seriesUrl == null) return null

            val seriesReq = GET(
                seriesUrl,
                headers = okhttp3.Headers.Builder()
                    .add("User-Agent", USER_AGENT_DESKTOP)
                    .add("Referer", "https://www.webtoons.com/")
                    .build(),
            )
            val seriesResp = client.newCall(seriesReq).awaitSuccess()
            val seriesHtml = seriesResp.body.string()

            val bannerUrl = WEBTOONS_BG_REGEX.find(seriesHtml)?.groupValues?.get(1)?.replace("http://", "https://")
            val rawCoverUrl = WEBTOONS_COVER_REGEX.find(seriesHtml)?.groupValues?.get(1)
            val coverUrl = rawCoverUrl?.replace(Regex("""\?type=crop\d+_\d+"""), "?type=q90")?.replace("http://", "https://")

            if (bannerUrl != null || coverUrl != null) {
                logcat(priority = LogPriority.INFO) { "Fetched Webtoons Global artwork for '$query': cover=$coverUrl, banner=$bannerUrl" }
                NaverWebtoonArtwork(
                    bannerUrl = bannerUrl,
                    coverUrl = coverUrl,
                    title = query,
                )
            } else null
        } catch (e: Exception) {
            logcat(priority = LogPriority.INFO, throwable = e) { "Failed to fetch from Webtoons Global for query: $query" }
            null
        }
    }

    companion object {
        private const val USER_AGENT_DESKTOP =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        private const val USER_AGENT_MOBILE =
            "Mozilla/5.0 (Linux; Android 14; Galaxy S24 Ultra) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

        private val BACK_IMAGE_REGEX = Regex("""src=["'](https://[^"']*backImage_[^"']+)["']""")
        private val OG_IMAGE_REGEX = Regex("""<meta\s+property=["']og:image["']\s+content=["']([^"']+)["']""")
        private val WEBTOONS_CARD_LINK_REGEX = Regex("""<a\s+href=["'](https://www\.webtoons\.com/en/[^"']+/list\?title_no=\d+)["']""")
        private val WEBTOONS_BG_REGEX = Regex("""class=["']detail_bg["']\s+style=["'][^"']*url\(['"]?([^'"\)]+)['"]?\)""")
        private val WEBTOONS_COVER_REGEX = Regex("""<meta\s+property=["']og:image["']\s+content=["']([^"']+)["']""")
        private val HANGUL_REGEX = Regex("""[\uAC00-\uD7AF\u1100-\u11FF\u3130-\u318F]""")

        fun containsHangul(text: String): Boolean = HANGUL_REGEX.containsMatchIn(text)

        fun normalizeKey(query: String): String {
            return query.trim().lowercase()
        }
    }
}
