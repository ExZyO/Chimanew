// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.diagnostics

import android.util.Log
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import java.util.concurrent.atomic.AtomicLong

enum class DiagnosticCategory(val code: String, val label: String) {
    NETWORK("network", "Network & Payloads"),
    ARTWORK("artwork", "Artwork Waterfall & Cache"),
    HERO("hero", "Hero Carousel & Strict Mode"),
    DETAILS("details", "Details Page & Backdrops"),
    SHELVES("shelves", "Home Shelves & Trackers"),
    UPDATES("updates", "Library Updates & Tracker Engine"),
    HEALTH("health", "Health, Watchdog & Cache Telemetry"),
}

data class DiagnosticEntry(
    val id: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val category: DiagnosticCategory,
    val tag: String,
    val message: String,
    val error: String? = null,
) {
    private val timeStr: String get() = timeFormat.format(Date(timestamp))

    fun toFormattedString(): String {
        val err = if (!error.isNullOrBlank()) "\n  Exception: $error" else ""
        return "[$timeStr] [${category.code.uppercase()}] [$tag] $message$err"
    }

    companion object {
        private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    }
}

object ChimanewDiagnostics {
    private const val LOGCAT_TAG = "ChimanewDiag"
    private const val MAX_ENTRIES = 500
    private const val MAX_STORED_ERROR_CHARS = 600

    private val idGenerator = AtomicLong(0L)
    private val buffer = ArrayDeque<DiagnosticEntry>(MAX_ENTRIES)
    private val lock = Any()

    private val _entriesFlow = MutableStateFlow<List<DiagnosticEntry>>(emptyList())
    val entriesFlow = _entriesFlow.asStateFlow()

    @PublishedApi internal val preferences: ChimanewPreferences by lazy { Injekt.get() }

    inline fun log(
        category: DiagnosticCategory,
        tag: String,
        throwable: Throwable? = null,
        message: () -> String,
    ) {
        try {
            if (!preferences.enableDiagnostics().get()) return
            val activeCategories = preferences.diagnosticCategories().get()
            if (category.code !in activeCategories) return

            addEntry(category, tag, message(), throwable)
        } catch (_: Throwable) {
            // Fail silently to never disrupt core application functions
        }
    }

    inline fun log(
        category: DiagnosticCategory,
        tag: String,
        message: () -> String,
    ) {
        log(category, tag, null, message)
    }

    /**
     * Records a health/watchdog/telemetry event. Always active in Debug builds so
     * StrictMode violations, duplicate network calls, and image cache hits/misses are
     * captured automatically without toggling diagnostics manually; opt-in in Release builds.
     */
    fun logHealth(
        tag: String,
        message: String,
        throwable: Throwable? = null,
    ) {
        try {
            if (!BuildConfig.DEBUG) {
                if (!preferences.enableDiagnostics().get()) return
                if (DiagnosticCategory.HEALTH.code !in preferences.diagnosticCategories().get()) return
            }
            addEntry(DiagnosticCategory.HEALTH, tag, message, throwable)
        } catch (_: Throwable) {
            // Fail silently
        }
    }

    @PublishedApi internal fun addEntry(
        category: DiagnosticCategory,
        tag: String,
        msg: String,
        throwable: Throwable?,
    ) {
        val fullErrString = throwable?.let { Log.getStackTraceString(it).trimEnd() }
        val storedErrString = fullErrString?.let {
            if (it.length > MAX_STORED_ERROR_CHARS) it.take(MAX_STORED_ERROR_CHARS) + "..." else it
        }

        // 1. Android Logcat output
        if (fullErrString != null) {
            Log.e(LOGCAT_TAG, "[${category.code.uppercase()}] [$tag] $msg\n$fullErrString")
        } else {
            Log.d(LOGCAT_TAG, "[${category.code.uppercase()}] [$tag] $msg")
        }

        // 2. Thread-safe Ring Buffer (only snapshot to StateFlow when viewer is actively subscribed)
        val entry = DiagnosticEntry(
            id = idGenerator.incrementAndGet(),
            category = category,
            tag = tag,
            message = msg,
            error = storedErrString,
        )
        synchronized(lock) {
            if (buffer.size >= MAX_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(entry)
            if (_entriesFlow.subscriptionCount.value > 0) {
                _entriesFlow.value = buffer.toList()
            }
        }
    }

    fun refreshEntriesFlow() {
        synchronized(lock) {
            _entriesFlow.value = buffer.toList()
        }
    }

    fun getLogs(): List<DiagnosticEntry> = synchronized(lock) { buffer.toList() }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _entriesFlow.value = emptyList()
        }
    }

    fun exportText(): String {
        val body = synchronized(lock) {
            buffer.joinToString("\n") { it.toFormattedString() }
        }
        return if (BuildConfig.DEBUG) {
            val header = "=== BACKGROUND HEALTH SUMMARY (DEBUG) === ImageCache(${ChimanewDebugWatchdog.imageCounters.summary()})"
            if (body.isBlank()) header else "$header\n$body"
        } else {
            body
        }
    }
}
