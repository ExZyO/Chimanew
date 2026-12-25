// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.diagnostics

import android.os.Build
import android.os.StrictMode
import android.util.Log
import coil3.EventListener
import coil3.decode.DataSource
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.network.NetworkHelper
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure, testable counters for image cache hits vs misses in Debug builds.
 */
class ImageCacheHealthCounters {
    private val ramHitsCount = AtomicInteger(0)
    private val diskHitsCount = AtomicInteger(0)
    private val networkFetchesCount = AtomicInteger(0)
    private val errorsCount = AtomicInteger(0)

    fun recordHit(source: String): String {
        val bucket = when (source) {
            "RAM_HIT" -> {
                ramHitsCount.incrementAndGet()
                "RAM_HIT"
            }
            "DISK_HIT" -> {
                diskHitsCount.incrementAndGet()
                "DISK_HIT"
            }
            else -> {
                networkFetchesCount.incrementAndGet()
                "NET_FETCH"
            }
        }
        return bucket
    }

    fun recordError() {
        errorsCount.incrementAndGet()
    }

    fun ramHits(): Int = ramHitsCount.get()
    fun diskHits(): Int = diskHitsCount.get()
    fun networkFetches(): Int = networkFetchesCount.get()
    fun errors(): Int = errorsCount.get()

    fun summary(): String {
        val total = ramHits() + diskHits() + networkFetches()
        val ramPct = if (total > 0) (ramHits() * 100) / total else 0
        return "RAM=${ramHits()} ($ramPct%), DISK=${diskHits()}, NET=${networkFetches()}, ERR=${errors()}"
    }

    fun reset() {
        ramHitsCount.set(0)
        diskHitsCount.set(0)
        networkFetchesCount.set(0)
        errorsCount.set(0)
    }
}

/**
 * Debug-only watchdog and health telemetry suite for Chimanew:
 * 1. Android StrictMode main-thread disk/network/slow-call & VM resource-leak detection (logs only, never crashes).
 * 2. Coil 3 RAM-cache HIT vs DISK vs NETWORK telemetry listener so Details swiping & preloads have concrete proof.
 * 3. OkHttp duplicate-request & slow-call sink bridged into [ChimanewDiagnostics].
 *
 * Strictly gated behind [BuildConfig.DEBUG] — zero runtime overhead in Release builds.
 */
object ChimanewDebugWatchdog {
    private const val TAG = "ChimanewHealth"

    val imageCounters = ImageCacheHealthCounters()

    private val watchdogExecutor by lazy {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "ChimanewStrictModeLogger").apply { isDaemon = true }
        }
    }

    /**
     * Installs StrictMode thread & VM policies and attaches the NetworkHelper debug health sink.
     * No-op in non-debug builds.
     */
    fun install() {
        if (!BuildConfig.DEBUG) return

        // Bridge OkHttp duplicate/slow/error events into ChimanewDiagnostics
        NetworkHelper.debugHealthSink = { tag, message, error ->
            ChimanewDiagnostics.logHealth(tag, message, error)
        }

        val threadPolicyBuilder = StrictMode.ThreadPolicy.Builder()
            .detectDiskReads()
            .detectDiskWrites()
            .detectNetwork()
            .detectCustomSlowCalls()
            .penaltyLog()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            threadPolicyBuilder.detectUnbufferedIo()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            threadPolicyBuilder.penaltyListener(watchdogExecutor) { violation ->
                val summary = formatViolation(violation)
                // penaltyLog() already emits the full stack trace to logcat; keep Diagnostics lean in RAM
                ChimanewDiagnostics.logHealth("StrictModeThread", summary, null)
            }
        }
        StrictMode.setThreadPolicy(threadPolicyBuilder.build())

        val vmPolicyBuilder = StrictMode.VmPolicy.Builder()
            .detectLeakedSqlLiteObjects()
            .detectLeakedClosableObjects()
            .detectActivityLeaks()
            .detectLeakedRegistrationObjects()
            .detectFileUriExposure()
            .penaltyLog()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            vmPolicyBuilder.penaltyListener(watchdogExecutor) { violation ->
                val summary = formatViolation(violation)
                ChimanewDiagnostics.logHealth("StrictModeVm", summary, null)
            }
        }
        StrictMode.setVmPolicy(vmPolicyBuilder.build())

        Log.i(TAG, "Debug watchdogs active: StrictMode + LeakCanary + Image/Network Health Telemetry")
        ChimanewDiagnostics.logHealth(
            "Watchdog",
            "Debug watchdogs active (StrictMode Thread+VM, LeakCanary, Coil Cache Telemetry, Duplicate Network Detector)",
        )
    }

    /**
     * Creates a Coil 3 EventListener that logs RAM_HIT / DISK_HIT / NET_FETCH / ERROR for every image request.
     * Only called in Debug builds.
     */
    fun createImageTelemetryListener(): EventListener = ChimanewImageTelemetryEventListener(imageCounters)

    /**
     * Prints the cumulative Background Health Summary totals to logcat & diagnostics when the
     * Debug app is paused/backgrounded so PC log capture scripts get 100% of totals automatically.
     */
    fun logHealthSummaryOnPause() {
        if (!BuildConfig.DEBUG) return
        val summary = "=== BACKGROUND HEALTH SUMMARY (DEBUG) === ImageCache(${imageCounters.summary()})"
        Log.i(TAG, "[HealthSummary] $summary")
        ChimanewDiagnostics.logHealth("HealthSummary", summary)
    }

    /**
     * Records a background exception that would otherwise be swallowed silently.
     * No-op in release builds unless user explicitly enables diagnostics.
     */
    fun recordBackgroundException(tag: String, contextMessage: String, throwable: Throwable) {
        if (BuildConfig.DEBUG) {
            ChimanewDiagnostics.logHealth(tag, contextMessage, throwable)
        } else {
            ChimanewDiagnostics.log(DiagnosticCategory.HEALTH, tag, throwable) { contextMessage }
        }
    }

    private fun formatViolation(violation: Throwable): String {
        val topAppFrame = violation.stackTrace.firstOrNull { frame ->
            val cls = frame.className
            cls.startsWith("eu.kanade.") ||
                cls.startsWith("tachiyomi.") ||
                cls.startsWith("chimahon.") ||
                cls.startsWith("mihon.") ||
                cls.startsWith("exh.")
        }
        val location = topAppFrame?.let { "${it.fileName}:${it.lineNumber} (${it.methodName})" } ?: "framework"
        val detail = violation.message?.take(140)?.let { " — $it" }.orEmpty()
        return "${violation.javaClass.simpleName} at $location$detail"
    }
}

private class ChimanewImageTelemetryEventListener(
    private val counters: ImageCacheHealthCounters,
) : EventListener() {
    private val startTimesNs = ConcurrentHashMap<Int, Long>()

    override fun onStart(request: ImageRequest) {
        startTimesNs[System.identityHashCode(request)] = System.nanoTime()
        if (startTimesNs.size > 1024) {
            startTimesNs.clear()
        }
    }

    override fun onSuccess(request: ImageRequest, result: SuccessResult) {
        val startNs = startTimesNs.remove(System.identityHashCode(request))
        val elapsedMs = if (startNs != null) (System.nanoTime() - startNs) / 1_000_000L else 0L

        val sourceLabel = when (result.dataSource) {
            DataSource.MEMORY_CACHE, DataSource.MEMORY -> "RAM_HIT"
            DataSource.DISK -> "DISK_HIT"
            DataSource.NETWORK -> "NET_FETCH"
        }
        counters.recordHit(sourceLabel)

        val dims = "${result.image.width}x${result.image.height}"
        val targetLabel = describeData(request.data)
        ChimanewDiagnostics.logHealth(
            "ImageCache",
            "[$sourceLabel] ${elapsedMs}ms $dims | $targetLabel | totals(${counters.summary()})",
        )
    }

    override fun onError(request: ImageRequest, result: ErrorResult) {
        val startNs = startTimesNs.remove(System.identityHashCode(request))
        val elapsedMs = if (startNs != null) (System.nanoTime() - startNs) / 1_000_000L else 0L
        counters.recordError()

        val targetLabel = describeData(request.data)
        ChimanewDiagnostics.logHealth(
            "ImageCache",
            "[IMG_ERR] ${elapsedMs}ms | $targetLabel — ${result.throwable.message ?: result.throwable.javaClass.simpleName}",
            result.throwable,
        )
    }

    override fun onCancel(request: ImageRequest) {
        startTimesNs.remove(System.identityHashCode(request))
    }

    private fun describeData(data: Any?): String {
        val raw = data?.toString().orEmpty()
        return if (raw.length > 120) raw.take(120) + "..." else raw
    }
}
