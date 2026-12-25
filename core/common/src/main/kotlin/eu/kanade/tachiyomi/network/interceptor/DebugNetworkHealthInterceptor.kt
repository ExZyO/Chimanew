package eu.kanade.tachiyomi.network.interceptor

import android.util.Log
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Pure, testable tracker for detecting duplicate network requests within a short window
 * and slow/failing network calls. Used strictly in debuggable builds.
 */
class DebugNetworkHealthTracker(
    private val duplicateWindowMs: Long = DEFAULT_DUPLICATE_WINDOW_MS,
    private val slowThresholdMs: Long = DEFAULT_SLOW_THRESHOLD_MS,
    private val maxTrackedKeys: Int = 512,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    data class DuplicateCheckResult(
        val isDuplicate: Boolean,
        val deltaMs: Long,
    )

    private val recentRequests = ConcurrentHashMap<String, Long>()

    fun recordRequestStart(method: String, url: String): DuplicateCheckResult {
        // Ignore DNS-over-HTTPS queries and GraphQL POST endpoints whose distinct queries share one URL
        if (isIgnoredForDuplicateCheck(method, url)) {
            return DuplicateCheckResult(isDuplicate = false, deltaMs = -1L)
        }

        val now = clockMs()
        val key = "${method.uppercase()} $url"
        val previous = recentRequests.put(key, now)

        if (recentRequests.size > maxTrackedKeys) {
            val cutoff = now - duplicateWindowMs * 2
            recentRequests.entries.removeIf { it.value < cutoff }
        }

        if (previous != null) {
            val delta = now - previous
            if (delta in 0..duplicateWindowMs) {
                return DuplicateCheckResult(isDuplicate = true, deltaMs = delta)
            }
        }
        return DuplicateCheckResult(isDuplicate = false, deltaMs = -1L)
    }

    private fun isIgnoredForDuplicateCheck(method: String, url: String): Boolean {
        if (url.contains("/dns-query", ignoreCase = true)) return true
        if (method.equals("POST", ignoreCase = true) && url.contains("graphql", ignoreCase = true)) return true
        return false
    }

    fun isSlow(elapsedMs: Long): Boolean = elapsedMs >= slowThresholdMs

    fun trackedCount(): Int = recentRequests.size

    fun clear() {
        recentRequests.clear()
    }

    companion object {
        const val DEFAULT_DUPLICATE_WINDOW_MS = 2_000L
        const val DEFAULT_SLOW_THRESHOLD_MS = 3_000L
    }
}

/**
 * Debug-only OkHttp interceptor that flags:
 * - Duplicate identical URL requests fired within 2 seconds ([DUP_NET])
 * - Slow responses taking >= 3 seconds ([SLOW_NET])
 * - HTTP 4xx/5xx errors or network IOExceptions ([ERR_NET])
 *
 * Never attached in release builds (zero production overhead).
 */
class DebugNetworkHealthInterceptor(
    private val tracker: DebugNetworkHealthTracker = DebugNetworkHealthTracker(),
    private val onEvent: (tag: String, message: String, error: Throwable?) -> Unit = { tag, msg, err ->
        if (err != null) {
            Log.w("ChimanewHealth", "[$tag] $msg", err)
        } else {
            Log.w("ChimanewHealth", "[$tag] $msg")
        }
    },
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val urlString = request.url.toString()
        val method = request.method

        val dup = tracker.recordRequestStart(method, urlString)
        if (dup.isDuplicate) {
            onEvent(
                "DUP_NET",
                "Duplicate $method within ${dup.deltaMs}ms: ${sanitizeUrl(urlString)}",
                null,
            )
        }

        val startNs = System.nanoTime()
        return try {
            val response = chain.proceed(request)
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            if (tracker.isSlow(elapsedMs)) {
                onEvent(
                    "SLOW_NET",
                    "Slow $method (${elapsedMs}ms, HTTP ${response.code}): ${sanitizeUrl(urlString)}",
                    null,
                )
            }
            if (response.code >= 400) {
                onEvent(
                    "ERR_NET",
                    "HTTP ${response.code} for $method (${elapsedMs}ms): ${sanitizeUrl(urlString)}",
                    null,
                )
            }
            response
        } catch (e: IOException) {
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            onEvent(
                "ERR_NET",
                "Network failure for $method (${elapsedMs}ms): ${sanitizeUrl(urlString)} — ${e.message ?: e.javaClass.simpleName}",
                e,
            )
            throw e
        }
    }

    private fun sanitizeUrl(url: String): String {
        val queryIdx = url.indexOf('?')
        return if (queryIdx > 0 && url.length > 160) {
            url.substring(0, queryIdx) + "?<trimmed>"
        } else if (url.length > 180) {
            url.take(180) + "..."
        } else {
            url
        }
    }
}
