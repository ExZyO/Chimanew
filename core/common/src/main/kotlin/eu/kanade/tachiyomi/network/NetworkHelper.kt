package eu.kanade.tachiyomi.network

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor
import eu.kanade.tachiyomi.network.interceptor.DebugNetworkHealthInterceptor
import eu.kanade.tachiyomi.network.interceptor.UncaughtExceptionInterceptor
import eu.kanade.tachiyomi.network.interceptor.UserAgentInterceptor
import exh.log.EHLogLevel
import exh.pref.DelegateSourcePreferences
import logcat.LogPriority
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import okio.IOException
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import kotlin.math.pow
import kotlin.random.Random

/* SY --> */ open /* SY <-- */ class NetworkHelper(
    private val context: Context,
    private val preferences: NetworkPreferences,
    // KMK -->
    val delegateSourcePreferences: DelegateSourcePreferences,
    // KMK <--
) {

    /* SY --> */ open /* SY <-- */val cookieJar = AndroidCookieJar()
    private val sharedDispatcher = okhttp3.Dispatcher().apply { maxRequests = 64; maxRequestsPerHost = 12 }
    private val sharedPool = ConnectionPool(30, 5, TimeUnit.MINUTES)
    private val sharedCache by lazy { Cache(File(context.cacheDir, "network_cache"), 64L * 1024 * 1024) }

    private val isDebuggable: Boolean =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    // KMK -->
    private val delegatedSourcesEnabled = delegateSourcePreferences.delegateSources().get()
    // KMK <--

    /**
     * Timeout in unit of seconds.
     */
    private /* KMK --> */ fun /* KMK <-- */ clientBuilder(
        // KMK -->
        connectTimeout: Long = 30,
        readTimeout: Long = 30,
        callTimeout: Long = 120,
        // KMK <--
    ): OkHttpClient.Builder = run {
        val builder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .dispatcher(sharedDispatcher)
            .connectionPool(sharedPool)
            // KMK -->
            .connectTimeout(connectTimeout, TimeUnit.SECONDS)
            .readTimeout(readTimeout, TimeUnit.SECONDS)
            .callTimeout(callTimeout, TimeUnit.SECONDS)
            // KMK <--
            .cache(sharedCache)
            .addInterceptor(UncaughtExceptionInterceptor())
            .addInterceptor(UserAgentInterceptor(::defaultUserAgentProvider))
            // EaZy Nuvio+ / Chimanew: Auto-attach required referers for Korean/Chinese CDN assets
            .addInterceptor { chain ->
                val request = chain.request()
                val host = request.url.host
                val newRequest = when {
                    host.contains("pstatic.net") -> {
                        request.newBuilder()
                            .header("Referer", if (host.contains("webtoon-phinf")) "https://www.webtoons.com/" else "https://comic.naver.com/")
                            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                            .build()
                    }
                    host.contains("naver.com") || host.contains("webtoons.com") -> {
                        if (request.header("Referer") == null) {
                            request.newBuilder()
                                .header("Referer", "https://www.webtoons.com/")
                                .build()
                        } else request
                    }
                    host.contains("kkmh.com") || host.contains("kuaikanmanhua.com") -> {
                        if (request.header("Referer") == null) {
                            request.newBuilder()
                                .header("Referer", "https://www.kuaikanmanhua.com/")
                                .build()
                        } else request
                    }
                    // EaZy Nuvio+ / Chimanew: MangaDex CDN & API require non-browser User-Agent to avoid POWBlock challenge
                    host.endsWith("mangadex.org") -> {
                        val builder = request.newBuilder()
                            .header("User-Agent", MANGADEX_USER_AGENT)
                        if (host == "uploads.mangadex.org") {
                            builder.header("Referer", "https://mangadex.org/")
                        }
                        builder.build()
                    }
                    else -> request
                }
                val response = chain.proceed(newRequest)
                if (host == "uploads.mangadex.org" && response.isSuccessful) {
                    val contentType = response.header("Content-Type")
                    if (contentType != null && contentType.contains("text/html", ignoreCase = true)) {
                        response.close()
                        throw IOException("MangaDex anti-bot verification returned HTML instead of image")
                    }
                }
                response
            }
            // Ensure the User-Agent that solved Cloudflare is also sent with cf_clearance at the wire level
            .addNetworkInterceptor { chain ->
                val original = chain.request()
                val cookieHeader = original.header("Cookie").orEmpty()
                val pinnedUa = solveUaFor(original.url.host)
                val req = if (
                    pinnedUa != null &&
                    cookieHeader.contains("cf_clearance") &&
                    original.header("User-Agent") != pinnedUa
                ) {
                    original.newBuilder().header("User-Agent", pinnedUa).build()
                } else {
                    original
                }
                chain.proceed(req)
            }

        // Debug-only duplicate-request, slow-call, and HTTP error telemetry (zero overhead in Release)
        if (isDebuggable) {
            builder.addInterceptor(
                DebugNetworkHealthInterceptor { tag, message, error ->
                    val sink = debugHealthSink
                    if (sink != null) {
                        sink(tag, message, error)
                    } else if (error != null) {
                        Log.w("ChimanewHealth", "[$tag] $message", error)
                    } else {
                        Log.w("ChimanewHealth", "[$tag] $message")
                    }
                },
            )
        }

        // KMK -->
        if (EHLogLevel.isExtraLogging()) {
            // KMK <--
            val httpLoggingInterceptor = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.HEADERS
            }
            builder.addNetworkInterceptor(httpLoggingInterceptor)
        }

        when (preferences.dohProvider().get()) {
            PREF_DOH_CLOUDFLARE -> builder.dohCloudflare()
            PREF_DOH_GOOGLE -> builder.dohGoogle()
            PREF_DOH_ADGUARD -> builder.dohAdGuard()
            PREF_DOH_QUAD9 -> builder.dohQuad9()
            PREF_DOH_ALIDNS -> builder.dohAliDNS()
            PREF_DOH_DNSPOD -> builder.dohDNSPod()
            PREF_DOH_360 -> builder.doh360()
            PREF_DOH_QUAD101 -> builder.dohQuad101()
            PREF_DOH_MULLVAD -> builder.dohMullvad()
            PREF_DOH_CONTROLD -> builder.dohControlD()
            PREF_DOH_NJALLA -> builder.dohNajalla()
            PREF_DOH_SHECAN -> builder.dohShecan()
            else -> builder
        }
    }

    /* SY --> */ open /* SY <-- */ val client /* KMK --> */ by lazy /* KMK <-- */ {
        clientBuilder()
            .addInterceptor(
                CloudflareInterceptor(context, cookieJar, ::defaultUserAgentProvider),
            )
            .build()
    }

    // KMK -->
    /**
     * Timeout in unit of seconds.
     */
    private fun clientWithTimeOut(
        connectTimeout: Long = 30,
        readTimeout: Long = 30,
        callTimeout: Long = 120,
    ) = clientBuilder(connectTimeout, readTimeout, callTimeout)
        .addInterceptor(
            CloudflareInterceptor(context, cookieJar, ::defaultUserAgentProvider),
        )
        .build()

    /**
     * Allow to download a big file with retry & resume capability because
     * normally it would get a Timeout exception.
     */
    fun downloadFileWithResume(
        url: String,
        outputFile: File,
        progressListener: ProgressListener,
        shouldCancel: () -> Boolean = { false },
        onCallCreated: ((okhttp3.Call) -> Unit)? = null,
    ) {
        val client = clientWithTimeOut(
            callTimeout = 120,
        )

        var downloadedBytes: Long

        var attempt = 0

        while (attempt < MAX_RETRY) {
            if (shouldCancel()) {
                throw java.util.concurrent.CancellationException("Download cancelled")
            }
            try {
                // Check how much has already been downloaded
                downloadedBytes = outputFile.length()
                // Set up request with Range header to resume from the last byte
                val request = GET(
                    url = url,
                    headers = Headers.Builder()
                        .add("Range", "bytes=$downloadedBytes-")
                        .build(),
                )

                var failed = false
                val call = client.newCachelessCallWithProgress(request, progressListener)
                onCallCreated?.invoke(call)
                if (shouldCancel()) {
                    call.cancel()
                    throw java.util.concurrent.CancellationException("Download cancelled")
                }
                call.execute().use { response ->
                    if (response.isSuccessful || response.code == 206) { // 206 indicates partial content
                        if (response.code == 200 && downloadedBytes > 0) {
                            // Server ignored range request; delete partial file and start fresh
                            outputFile.delete()
                            downloadedBytes = 0
                        }
                        saveResponseToFile(response, outputFile, downloadedBytes, shouldCancel)
                        if (shouldCancel()) {
                            throw java.util.concurrent.CancellationException("Download cancelled")
                        }
                        if (response.isSuccessful) {
                            return
                        }
                    } else {
                        attempt++
                        logcat(LogPriority.ERROR) { "Unexpected response code: ${response.code}. Retrying..." }
                        if (response.code == 416) {
                            // 416: Range Not Satisfiable
                            outputFile.delete()
                        }
                        failed = true
                    }
                }
                if (failed) {
                    if (shouldCancel()) {
                        throw java.util.concurrent.CancellationException("Download cancelled")
                    }
                    exponentialBackoff(attempt - 1, shouldCancel)
                }
            } catch (e: IOException) {
                if (shouldCancel()) {
                    throw java.util.concurrent.CancellationException("Download cancelled").apply { initCause(e) }
                }
                logcat(LogPriority.ERROR) { "Download interrupted: ${e.message}. Retrying..." }
                // Wait or handle as needed before retrying
                attempt++
                exponentialBackoff(attempt - 1, shouldCancel)
            }
        }
        throw IOException("Max retry attempts reached.")
    }

    // Helper function to save data incrementally
    private fun saveResponseToFile(
        response: Response,
        outputFile: File,
        startPosition: Long,
        shouldCancel: () -> Boolean,
    ) {
        val body = response.body

        // Use RandomAccessFile to write from specific position
        RandomAccessFile(outputFile, "rw").use { file ->
            file.seek(startPosition)
            body.byteStream().use { input ->
                val buffer = ByteArray(8 * 1024)
                var bytesRead: Int
                while (input.read(buffer).also { bytesRead = it } != -1) {
                    if (shouldCancel()) {
                        throw java.util.concurrent.CancellationException("Download cancelled")
                    }
                    file.write(buffer, 0, bytesRead)
                }
            }
        }
    }

    // Increment attempt and apply exponential backoff
    private fun exponentialBackoff(attempt: Int, shouldCancel: () -> Boolean) {
        val backoffDelay = calculateExponentialBackoff(attempt)
        var remaining = backoffDelay
        while (remaining > 0L) {
            if (shouldCancel()) {
                throw java.util.concurrent.CancellationException("Download cancelled")
            }
            val sleepMs = minOf(remaining, 100L)
            Thread.sleep(sleepMs)
            remaining -= sleepMs
        }
    }

    // Helper function to calculate exponential backoff with jitter
    private fun calculateExponentialBackoff(attempt: Int, baseDelay: Long = 1000L, maxDelay: Long = 32000L): Long {
        // Calculate the exponential delay
        val delay = baseDelay * 2.0.pow(attempt).toLong()
        logcat(LogPriority.ERROR) { "Exponential backoff delay: $delay ms" }
        // Apply jitter by adding a random value to avoid synchronized retries in distributed systems
        return (delay + Random.nextLong(0, 1000)).coerceAtMost(maxDelay)
    }
    // KMK <--

    /**
     * @deprecated Since extension-lib 1.5
     */
    @Deprecated("The regular client handles Cloudflare by default", ReplaceWith("client"))
    @Suppress("UNUSED")
    /* SY --> */
    open /* SY <-- */val cloudflareClient: OkHttpClient
        get() = client

    fun defaultUserAgentProvider() = preferences.defaultUserAgent().get().trim()

    companion object {
        const val MANGADEX_USER_AGENT = "Chimanew (https://github.com/ExZyO/Chimanew)"

        // KMK -->
        private const val MAX_RETRY = 5
        // KMK <--

        /**
         * Timestamp (ms) when a Cloudflare challenge was last successfully solved.
         */
        @Volatile
        var lastSolveAtMs: Long = 0L

        /**
         * Map of host -> User-Agent that solved Cloudflare for that host.
         * Prevents UA mismatch between requests that earned cf_clearance and requests that send it.
         */
        private val solveUaByHost = java.util.concurrent.ConcurrentHashMap<String, String>()

        fun rememberSolveUa(host: String, ua: String?) {
            if (!ua.isNullOrBlank()) {
                solveUaByHost[host] = ua
            }
        }

        fun solveUaFor(host: String): String? = solveUaByHost[host]

        /**
         * Optional debug-only sink receiving duplicate-request, slow-call, and network error telemetry.
         */
        @Volatile
        var debugHealthSink: ((tag: String, message: String, error: Throwable?) -> Unit)? = null
    }
}
