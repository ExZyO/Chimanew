// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.data

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.POST
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.network.jsonMime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Additional artwork providers ported from OmniTrack:
 * - ComicK HD covers (strong coverage for manhwa, manhua, and manga)
 * - MyAnimeList / Jikan official gallery pictures
 * - AniList cross-format adaptation wide banners (e.g. anime banner for manga/novel)
 * - RanobeDB light novel volume covers
 * - Wikidata native-title Rosetta bridge fallback (Hangul / Hanzi / Japanese)
 *
 * Uses a fast-fail OkHttp client (4.5s call timeout) and cancellable suspending calls (`await()`)
 * so a slow or blocked host can never stall artwork discovery.
 */
class OmniArtworkExtraProviders(
    rawClient: OkHttpClient = Injekt.get<NetworkHelper>().client,
    private val json: Json = Injekt.get(),
) {
    private val fastClient: OkHttpClient by lazy {
        rawClient.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(4500, TimeUnit.MILLISECONDS)
            .build()
    }

    private val comickCache = ConcurrentHashMap<String, List<ArtworkCoverOption>>()
    private val jikanCache = ConcurrentHashMap<Long, List<ArtworkCoverOption>>()
    private val adaptationBannerCache = ConcurrentHashMap<String, List<ArtworkBannerOption>>()
    private val ranobeCache = ConcurrentHashMap<String, List<ArtworkCoverOption>>()
    private val wikidataCache = ConcurrentHashMap<String, List<String>>()

    // Circuit breaker for unreachable/blocked ComicK host: after 2 consecutive timeouts/IO errors,
    // pause ComicK lookups for 5 minutes instead of burning 4s sockets on every entry.
    @Volatile
    private var comickBlockedUntilMs: Long = 0L
    private val comickConsecutiveFailures = java.util.concurrent.atomic.AtomicInteger(0)

    fun clearCache() {
        comickCache.clear()
        jikanCache.clear()
        adaptationBannerCache.clear()
        ranobeCache.clear()
        wikidataCache.clear()
        comickBlockedUntilMs = 0L
        comickConsecutiveFailures.set(0)
    }

    private fun JsonElement?.cleanString(): String? {
        if (this == null || this is JsonNull) return null
        return (this as? JsonPrimitive)?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) && it != "N/A" }
    }

    suspend fun fetchComickCovers(title: String, altTitle: String? = null): List<ArtworkCoverOption> {
        val key = title.trim().lowercase()
        if (key.isBlank()) return emptyList()
        comickCache[key]?.let { return it }
        if (System.currentTimeMillis() < comickBlockedUntilMs) return emptyList()

        return withContext(Dispatchers.IO) {
            try {
                val queries = listOfNotNull(
                    title.trim(),
                    altTitle?.trim()?.takeIf { it.isNotBlank() && !it.equals(title.trim(), ignoreCase = true) },
                )
                val candidates = mutableListOf<ArtworkCoverOption>()
                val seenUrls = mutableSetOf<String>()
                val matchTargets = queries.distinct()

                for (q in queries) {
                    if (System.currentTimeMillis() < comickBlockedUntilMs) break
                    val encoded = URLEncoder.encode(q, "UTF-8")
                    val url = "https://api.comick.io/v1.0/search?q=$encoded&limit=6"
                    val request = GET(
                        url,
                        headers = Headers.Builder()
                            .add("User-Agent", "ExZyO/Chimanew/2.6.94 (Android)")
                            .add("Referer", "https://comick.io")
                            .build(),
                    )
                    fastClient.newCall(request).await().use { response ->
                        comickConsecutiveFailures.set(0)
                        if (!response.isSuccessful) return@use
                        val responseStr = response.body.string()
                        if (responseStr.isBlank()) return@use
                        val list = json.parseToJsonElement(responseStr) as? JsonArray ?: return@use
                        for (elem in list) {
                            val obj = elem as? JsonObject ?: continue
                            val comicTitle = obj["title"].cleanString() ?: continue
                            val mdTitles = (obj["md_titles"] as? JsonArray)?.mapNotNull {
                                (it as? JsonObject)?.get("title").cleanString()
                            }.orEmpty()
                            val allNames = listOf(comicTitle) + mdTitles
                            val matches = matchTargets.any { target ->
                                ArtworkWaterfallRepository.isTitleMatch(target, allNames)
                            }
                            if (!matches) continue

                            val b2key = obj["b2key"].cleanString()
                                ?: ((obj["md_covers"] as? JsonArray)?.firstOrNull() as? JsonObject)?.get("b2key").cleanString()
                            if (!b2key.isNullOrBlank()) {
                                val coverUrl = "https://meo.comick.picture/$b2key"
                                if (seenUrls.add(coverUrl)) {
                                    candidates.add(
                                        ArtworkCoverOption(
                                            url = coverUrl,
                                            source = "Comick",
                                            subtitle = comicTitle,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    if (candidates.isNotEmpty()) break
                }

                comickCache[key] = candidates
                candidates
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (comickConsecutiveFailures.incrementAndGet() >= 2) {
                    comickBlockedUntilMs = System.currentTimeMillis() + 300_000L
                }
                emptyList()
            }
        }
    }

    suspend fun fetchJikanMangaPictures(malId: Long): List<ArtworkCoverOption> {
        if (malId <= 0L) return emptyList()
        jikanCache[malId]?.let { return it }

        return withContext(Dispatchers.IO) {
            val urls = listOf(
                "https://jikanfortheweebs.midnightignite.me/v4/manga/$malId/pictures",
                "https://api.jikan.moe/v4/manga/$malId/pictures",
            )
            for (endpoint in urls) {
                try {
                    val request = GET(
                        endpoint,
                        headers = Headers.Builder()
                            .add("Accept", "application/json")
                            .add("User-Agent", "Chimanew/2.6.92 (Android)")
                            .build(),
                    )
                    fastClient.newCall(request).await().use { response ->
                        if (!response.isSuccessful) return@use
                        val body = response.body.string()
                        if (body.isBlank()) return@use
                        val root = json.parseToJsonElement(body) as? JsonObject ?: return@use
                        val data = root["data"] as? JsonArray ?: return@use

                        val pictures = data.mapIndexedNotNull { idx, elem ->
                            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
                            val url = (obj["jpg"] as? JsonObject)?.get("large_image_url").cleanString()
                                ?: (obj["webp"] as? JsonObject)?.get("large_image_url").cleanString()
                                ?: (obj["jpg"] as? JsonObject)?.get("image_url").cleanString()
                                ?: return@mapIndexedNotNull null
                            ArtworkCoverOption(
                                url = url,
                                source = "MyAnimeList",
                                subtitle = "MAL Picture #${idx + 1}",
                            )
                        }.distinctBy { it.url }

                        jikanCache[malId] = pictures
                        return@withContext pictures
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                }
            }
            emptyList()
        }
    }

    suspend fun fetchAniListAdaptationBanners(title: String, nativeTitle: String?): List<ArtworkBannerOption> {
        val key = "${title.trim().lowercase()}|${nativeTitle?.trim()?.lowercase().orEmpty()}"
        if (title.isBlank()) return emptyList()
        adaptationBannerCache[key]?.let { return it }
        if (AnilistCoverRepository.isGlobalRateLimited()) return emptyList()

        return withContext(Dispatchers.IO) {
            try {
                val gql = """
                    query (${'$'}search: String) {
                      Page(page: 1, perPage: 5) {
                        media(search: ${'$'}search, sort: [POPULARITY_DESC]) {
                          title { english romaji native }
                          format
                          bannerImage
                        }
                      }
                    }
                """.trimIndent()

                val banners = mutableListOf<ArtworkBannerOption>()
                val seen = mutableSetOf<String>()
                for (sq in listOfNotNull(title.trim().takeIf { it.isNotBlank() }, nativeTitle?.trim()?.takeIf { it.isNotBlank() }).distinct()) {
                    if (AnilistCoverRepository.isGlobalRateLimited()) break
                    val payload = buildJsonObject {
                        put("query", gql)
                        putJsonObject("variables") { put("search", sq) }
                    }.toString()
                    val request = POST(
                        url = "https://graphql.anilist.co",
                        headers = Headers.Builder().add("User-Agent", "Chimanew/2.6.99").build(),
                        body = payload.toRequestBody(jsonMime),
                    )
                    fastClient.newCall(request).await().use { resp ->
                        if (resp.code == 429) {
                            AnilistCoverRepository.markGlobalRateLimited(60_000L)
                            return@use
                        }
                        if (!resp.isSuccessful) return@use
                        val body = resp.body.string()
                        if (body.isBlank()) return@use
                        val list = (json.parseToJsonElement(body) as? JsonObject)
                            ?.get("data")?.let { it as? JsonObject }
                            ?.get("Page")?.let { it as? JsonObject }
                            ?.get("media")?.let { it as? JsonArray } ?: return@use
                        for (node in list) {
                            val o = node as? JsonObject ?: continue
                            val tObj = o["title"] as? JsonObject
                            val names = listOfNotNull(
                                tObj?.get("english").cleanString(),
                                tObj?.get("romaji").cleanString(),
                                tObj?.get("native").cleanString(),
                            )
                            val matches = ArtworkWaterfallRepository.isTitleMatch(title, names) ||
                                (nativeTitle != null && names.any { it.equals(nativeTitle, ignoreCase = true) })
                            if (!matches) continue

                            val banner = o["bannerImage"].cleanString()
                            if (!banner.isNullOrBlank() && seen.add(banner)) {
                                banners.add(ArtworkBannerOption(url = banner, source = "ANILIST"))
                            }
                        }
                    }
                    if (banners.isNotEmpty()) break
                }
                adaptationBannerCache[key] = banners
                banners
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emptyList()
            }
        }
    }

    suspend fun fetchRanobeDbCovers(title: String, nativeTitle: String?): List<ArtworkCoverOption> {
        val cleanQuery = title.trim()
        if (cleanQuery.isBlank()) return emptyList()
        val key = cleanQuery.lowercase()
        ranobeCache[key]?.let { return it }

        return withContext(Dispatchers.IO) {
            try {
                val subSeriesRegex = Regex(
                    """\s*[:\-–—]\s*(?:Year|Part|Act)\s*\d+.*$|\s*[:\-–—]\s*\d+-nensei.*$""",
                    RegexOption.IGNORE_CASE,
                )
                val baseQuery = cleanQuery.replace(subSeriesRegex, "").trim()
                    .takeIf { it.isNotBlank() && it != cleanQuery }

                suspend fun querySeriesList(q: String): List<JsonObject> {
                    val encoded = URLEncoder.encode(q, "UTF-8")
                    val req = GET(
                        "https://ranobedb.org/api/v0/series?q=$encoded&limit=8",
                        headers = Headers.Builder().add("User-Agent", "Chimanew/2.6.92 (Android)").build(),
                    )
                    return fastClient.newCall(req).await().use { resp ->
                        if (!resp.isSuccessful) return emptyList()
                        val body = resp.body.string()
                        if (body.isBlank()) return emptyList()
                        val arr = (json.parseToJsonElement(body) as? JsonObject)?.get("series") as? JsonArray
                            ?: return emptyList()
                        arr.mapNotNull { it as? JsonObject }
                    }
                }

                fun scoreNode(o: JsonObject): Int? {
                    val candNames = listOfNotNull(
                        o["title"].cleanString(),
                        o["romaji"].cleanString(),
                        o["romaji_orig"].cleanString(),
                        o["title_orig"].cleanString(),
                    )
                    if (candNames.isEmpty()) return null
                    val queries = listOfNotNull(cleanQuery, baseQuery, nativeTitle).distinct()
                    val matches = queries.any { q ->
                        ArtworkWaterfallRepository.isTitleMatch(q, candNames) || candNames.any { it.equals(q, ignoreCase = true) }
                    }
                    if (!matches) return null

                    fun normSimple(s: String): String = s.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")
                    val qNorms = queries.map(::normSimple).filter { it.isNotBlank() }
                    var score = if (candNames.any { normSimple(it) in qNorms }) 1000 else 0
                    val qLower = cleanQuery.lowercase()
                    val candJoinedLower = candNames.joinToString(" ").lowercase()
                    val spinoffTerms = listOf(
                        "guidebook", "character book", "special book", "recollection",
                        "short story", "artbook", "fanbook", "anthology", "side stor",
                    )
                    if (spinoffTerms.any { it in candJoinedLower && it !in qLower }) {
                        score -= 600
                    }
                    val cNumBooks = (o["c_num_books"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
                        ?: (o["volumes"] as? JsonObject)?.get("count")?.let { it as? JsonPrimitive }?.contentOrNull?.toIntOrNull()
                        ?: 0
                    score += minOf(cNumBooks, 50) * 6
                    return score
                }

                var list = querySeriesList(cleanQuery)
                var bestNode = list.mapNotNull { o -> scoreNode(o)?.let { it to o } }.maxByOrNull { it.first }?.second
                if (bestNode == null && baseQuery != null) {
                    list = querySeriesList(baseQuery)
                    bestNode = list.mapNotNull { o -> scoreNode(o)?.let { it to o } }.maxByOrNull { it.first }?.second
                }
                val seriesId = (bestNode?.get("id") as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
                if (seriesId == null) {
                    ranobeCache[key] = emptyList()
                    return@withContext emptyList()
                }

                val detailReq = GET(
                    "https://ranobedb.org/api/v0/series/$seriesId",
                    headers = Headers.Builder().add("User-Agent", "Chimanew/2.6.92 (Android)").build(),
                )
                val covers = fastClient.newCall(detailReq).await().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val body = resp.body.string()
                    if (body.isBlank()) return@use emptyList()
                    val seriesObj = (json.parseToJsonElement(body) as? JsonObject)
                        ?.get("series") as? JsonObject ?: return@use emptyList()
                    val books = seriesObj["books"] as? JsonArray ?: return@use emptyList()
                    val result = mutableListOf<ArtworkCoverOption>()
                    val seenUrls = mutableSetOf<String>()
                    books.reversed().forEachIndexed { revIdx, elem ->
                        val b = elem as? JsonObject ?: return@forEachIndexed
                        val filename = (b["image"] as? JsonObject)?.get("filename").cleanString() ?: return@forEachIndexed
                        val coverUrl = "https://images.ranobedb.org/$filename"
                        if (!seenUrls.add(coverUrl)) return@forEachIndexed
                        val bTitle = b["title"].cleanString()
                        val romajiOrig = b["romaji_orig"].cleanString()
                        val volNum = bTitle?.let {
                            Regex("""(?:Vol\.?|Volume)\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(it)?.groupValues?.getOrNull(1)
                        } ?: romajiOrig?.let {
                            Regex("""(?:Vol\.?|Volume)\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(it)?.groupValues?.getOrNull(1)
                        } ?: (books.size - revIdx).toString()
                        result.add(
                            ArtworkCoverOption(
                                url = coverUrl,
                                source = "RanobeDB",
                                subtitle = "Vol. $volNum LN",
                            ),
                        )
                    }
                    result
                }
                ranobeCache[key] = covers
                covers
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emptyList()
            }
        }
    }

    suspend fun fetchWikidataNativeTitles(title: String): List<String> {
        val key = title.trim().lowercase()
        if (key.isBlank()) return emptyList()
        wikidataCache[key]?.let { return it }

        return withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(title.trim(), "UTF-8")
                val req = GET(
                    "https://www.wikidata.org/w/api.php?action=wbsearchentities&search=$encoded&language=en&limit=1&format=json",
                    headers = Headers.Builder().add("User-Agent", "Chimanew/2.6.92 (Android)").build(),
                )
                val qid = fastClient.newCall(req).await().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body.string()
                    if (body.isBlank()) return@use null
                    ((json.parseToJsonElement(body) as? JsonObject)?.get("search") as? JsonArray)
                        ?.firstOrNull()?.jsonObject?.get("id").cleanString()
                }
                if (qid == null) {
                    wikidataCache[key] = emptyList()
                    return@withContext emptyList()
                }

                val entReq = GET(
                    "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=$qid&props=labels&languages=zh|zh-hans|ko|ja&format=json",
                    headers = Headers.Builder().add("User-Agent", "Chimanew/2.6.92 (Android)").build(),
                )
                val labelsList = fastClient.newCall(entReq).await().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val body = resp.body.string()
                    if (body.isBlank()) return@use emptyList()
                    val labels = (json.parseToJsonElement(body) as? JsonObject)
                        ?.get("entities")?.let { it as? JsonObject }
                        ?.get(qid)?.let { it as? JsonObject }
                        ?.get("labels")?.let { it as? JsonObject } ?: return@use emptyList()
                    listOfNotNull(
                        labels["zh-hans"]?.jsonObject?.get("value").cleanString()
                            ?: labels["zh"]?.jsonObject?.get("value").cleanString(),
                        labels["ko"]?.jsonObject?.get("value").cleanString(),
                        labels["ja"]?.jsonObject?.get("value").cleanString(),
                    ).distinct()
                }
                wikidataCache[key] = labelsList
                labelsList
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emptyList()
            }
        }
    }
}
