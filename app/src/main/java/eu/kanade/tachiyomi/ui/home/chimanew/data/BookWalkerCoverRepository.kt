// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.data

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.ChimanewDiagnostics
import eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.DiagnosticCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okhttp3.OkHttpClient
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class BookWalkerArtwork(
    val bannerUrl: String? = null,
    val coverUrl: String? = null,
    val title: String? = null,
    val bookId: String? = null,
    val extraCovers: List<String> = emptyList(),
)

class BookWalkerCoverRepository(
    rawClient: OkHttpClient = Injekt.get<NetworkHelper>().client,
) {
    private val client: OkHttpClient by lazy {
        rawClient.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(4500, TimeUnit.MILLISECONDS)
            .build()
    }
    private val cache = ConcurrentHashMap<String, BookWalkerArtwork>()

    @Volatile
    private var rateLimitedUntil: Long = 0L

    private fun isRateLimited(): Boolean {
        return System.currentTimeMillis() < rateLimitedUntil
    }

    fun clearCache() {
        cache.clear()
        rateLimitedUntil = 0L
    }

    fun getCached(query: String): BookWalkerArtwork? = cache[normalizeKey(query)]

    suspend fun fetchArtwork(query: String): BookWalkerArtwork? {
        val key = normalizeKey(query)
        if (key.isBlank()) return null
        if (ArtworkWaterfallRepository.containsHangul(query)) {
            return null
        }
        cache[key]?.let { return it }
        if (isRateLimited()) return null

        return withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(query.trim(), "UTF-8")
                // BookWalker Japan search expects 'word' parameter
                val searchUrl = "https://bookwalker.jp/search/?word=$encoded"
                val request = GET(
                    searchUrl,
                    headers = okhttp3.Headers.Builder()
                        .add("User-Agent", USER_AGENT)
                        .add("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .add("Accept-Language", "ja,en-US;q=0.7,en;q=0.3")
                        .build(),
                )

                val response = client.newCall(request).awaitSuccess()
                val html = response.body.string()
                if (html.isBlank()) return@withContext null

                // Extract up to 6 distinct BookWalker digital tankobon cover images (OmniTrack parity)
                val thumbMatches = THUMB_ID_REGEX.findAll(html).toList()
                val bookId = thumbMatches.firstOrNull()?.groupValues?.getOrNull(1)
                val thumbUrls = thumbMatches
                    .map { "https://c.bookwalker.jp/thumbnailImage_${it.groupValues[1]}.jpg" }
                    .distinct()
                    .take(6)
                val allUrls = if (thumbUrls.isNotEmpty()) {
                    thumbUrls
                } else {
                    DATA_ORIGINAL_REGEX.findAll(html)
                        .map { it.groupValues[1] }
                        .distinct()
                        .take(6)
                        .toList()
                }
                val coverUrl = allUrls.firstOrNull()

                if (!coverUrl.isNullOrBlank()) {
                    val artwork = BookWalkerArtwork(
                        bannerUrl = null, // BookWalker is a manga tankōbon bookstore and only provides portrait covers
                        coverUrl = coverUrl,
                        title = query,
                        bookId = bookId,
                        extraCovers = allUrls.drop(1),
                    )
                    cache[key] = artwork
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "BookWalker") {
                        "Found BookWalker cover for '$query': cover=$coverUrl (bookId=$bookId)"
                    }
                    logcat(priority = LogPriority.INFO) { "Fetched BookWalker artwork for '$query': cover=$coverUrl" }
                    artwork
                } else {
                    val empty = BookWalkerArtwork()
                    cache[key] = empty
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "BookWalker") {
                        "No BookWalker cover found for '$query'"
                    }
                    empty
                }
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                val is404 = msg.contains("404")
                val is429 = msg.contains("429") || msg.contains("Too Many Requests", ignoreCase = true)
                if (is404) {
                    val empty = BookWalkerArtwork()
                    cache[key] = empty
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "BookWalker") {
                        "No BookWalker match for '$query' (404 Not Found)"
                    }
                } else if (is429) {
                    rateLimitedUntil = System.currentTimeMillis() + 60_000L
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "BookWalker") {
                        "BookWalker Japan rate limited (429). Pausing calls for 60s."
                    }
                    logcat(priority = LogPriority.WARN, throwable = e) { "BookWalker Japan rate limited (429)." }
                } else {
                    ChimanewDiagnostics.log(DiagnosticCategory.NETWORK, "BookWalker", e) {
                        "Failed to fetch BookWalker artwork for '$query': ${e.message}"
                    }
                    logcat(priority = LogPriority.INFO, throwable = e) { "Failed to fetch BookWalker artwork for query: $query" }
                }
                null
            }
        }
    }

    companion object {
        // Mobile Safari User-Agent bypasses AWS WAF challenge without captcha
        private const val USER_AGENT =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"

        private val THUMB_ID_REGEX = Regex("""thumbnailImage_([a-zA-Z0-9]+)\.jpg""")
        private val DATA_ORIGINAL_REGEX = Regex("""data-original=["'](https://c\.bookwalker\.jp/[^"']+)["']""")

        fun normalizeKey(query: String): String {
            return query.trim().lowercase()
        }
    }
}
