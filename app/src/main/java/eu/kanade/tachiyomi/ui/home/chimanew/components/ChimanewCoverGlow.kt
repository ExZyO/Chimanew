// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.components

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

private const val MAX_PALETTE_ENTRIES = 512
private const val PALETTE_FILE_NAME = "chimanew_cover_palettes_v1.tsv"
private const val PALETTE_DECODE_PX = 96
private const val PERSIST_DEBOUNCE_MS = 1_500L

/**
 * Bounded 2-tier (L1 LruCache + L2 disk TSV) palette cache for cover ambient glow colors.
 * Zero main-thread disk I/O and never pollutes Coil's shared RAM cache with tiny software bitmaps.
 */
object ChimanewCoverGlowCache {
    private val memoryCache = LruCache<String, Int>(MAX_PALETTE_ENTRIES)
    private val paletteMutex = Mutex()

    @Suppress("OPT_IN_USAGE")
    private val ioDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val hydrationStarted = AtomicBoolean(false)
    private val hydrationDone = CompletableDeferred<Unit>()
    internal val hydrationEpoch = MutableStateFlow(0)

    private val persistLock = Any()
    private var persistJob: Job? = null

    fun normalizeKey(model: Any?, explicitKey: String? = null): String? =
        canonicalArtworkKey(model, explicitKey)

    fun getCachedRgb(cacheKey: String): Int? = memoryCache.get(cacheKey)

    fun warmUp(context: Context) {
        if (!hydrationStarted.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        scope.launch {
            try {
                val file = paletteFile(appContext)
                if (file.isFile) {
                    val lines = file.readLines(Charsets.UTF_8)
                    val startIdx = (lines.size - MAX_PALETTE_ENTRIES).coerceAtLeast(0)
                    for (i in startIdx until lines.size) {
                        val line = lines[i]
                        val tab = line.indexOf('\t')
                        if (tab <= 0 || tab >= line.lastIndex) continue
                        val rgb = line.substring(0, tab).toLongOrNull(16)?.toInt() ?: continue
                        val key = line.substring(tab + 1)
                        if (key.isNotEmpty()) memoryCache.put(key, rgb)
                    }
                }
            } catch (_: Exception) {
                // Ignore corrupt cache; will be overwritten cleanly on next flush
            } finally {
                hydrationEpoch.value = 1
                hydrationDone.complete(Unit)
            }
        }
    }

    internal suspend fun awaitHydrated(context: Context) {
        warmUp(context)
        hydrationDone.await()
    }

    internal suspend fun extractAndStore(
        context: Context,
        cacheKey: String,
        model: Any,
    ): Int? {
        memoryCache.get(cacheKey)?.let { return it }
        return paletteMutex.withLock {
            memoryCache.get(cacheKey)?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                try {
                    val request = ImageRequest.Builder(context)
                        .data(model)
                        .size(PALETTE_DECODE_PX)
                        .precision(Precision.INEXACT)
                        .allowHardware(false)
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .build()
                    val result = SingletonImageLoader.get(context).execute(request)
                    if (result !is SuccessResult) return@withContext null

                    val rawBitmap = result.image.toBitmap()
                    val softwareBitmap = if (rawBitmap.config == Bitmap.Config.HARDWARE) {
                        rawBitmap.copy(Bitmap.Config.ARGB_8888, false)
                    } else {
                        rawBitmap
                    }
                    try {
                        val palette = Palette.from(softwareBitmap)
                            .maximumColorCount(16)
                            .generate()
                        val targetRgb = palette.vibrantSwatch?.rgb
                            ?: palette.dominantSwatch?.rgb
                            ?: palette.mutedSwatch?.rgb
                        if (targetRgb != null) {
                            memoryCache.put(cacheKey, targetRgb)
                            schedulePersist(context.applicationContext)
                        }
                        targetRgb
                    } finally {
                        if (softwareBitmap !== rawBitmap) softwareBitmap.recycle()
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    private fun schedulePersist(appContext: Context) {
        synchronized(persistLock) {
            persistJob?.cancel()
            persistJob = scope.launch {
                delay(PERSIST_DEBOUNCE_MS)
                persistSnapshot(appContext)
            }
        }
    }

    private fun persistSnapshot(appContext: Context) {
        runCatching {
            val snapshot = memoryCache.snapshot()
            val target = paletteFile(appContext)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "$PALETTE_FILE_NAME.tmp")
            tmp.bufferedWriter(Charsets.UTF_8).use { writer ->
                for ((k, rgb) in snapshot) {
                    if (k.contains('\n') || k.contains('\r') || k.contains('\t')) continue
                    writer.write(Integer.toHexString(rgb))
                    writer.write('\t'.code)
                    writer.write(k)
                    writer.write('\n'.code)
                }
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    private fun paletteFile(appContext: Context): File {
        val dir = runCatching { appContext.noBackupFilesDir }.getOrNull() ?: appContext.cacheDir
        return File(dir, PALETTE_FILE_NAME)
    }
}

/**
 * Returns the dominant/vibrant glow tint for [model] with Frame-0 L1/disk cache hit
 * and zero-flash settle gating on misses.
 */
@Composable
fun rememberCoverDominantColor(
    model: Any?,
    cacheKey: String? = null,
    fallbackColor: Color = MaterialTheme.colorScheme.primary,
): Color {
    val context = LocalContext.current
    val normalizedKey = remember(model, cacheKey) { ChimanewCoverGlowCache.normalizeKey(model, cacheKey) }
    val hydrationEpoch by ChimanewCoverGlowCache.hydrationEpoch.collectAsState()

    val instantCachedRgb = remember(normalizedKey, hydrationEpoch) {
        normalizedKey?.let { ChimanewCoverGlowCache.getCachedRgb(it) }
    }

    val lastColorState = remember {
        mutableStateOf(instantCachedRgb?.let(::Color) ?: fallbackColor)
    }

    LaunchedEffect(normalizedKey, instantCachedRgb) {
        if (normalizedKey == null || model == null) {
            lastColorState.value = fallbackColor
            return@LaunchedEffect
        }
        if (instantCachedRgb != null) {
            lastColorState.value = Color(instantCachedRgb)
            return@LaunchedEffect
        }
        ChimanewCoverGlowCache.awaitHydrated(context)
        ChimanewCoverGlowCache.getCachedRgb(normalizedKey)?.let { hydrated ->
            lastColorState.value = Color(hydrated)
            return@LaunchedEffect
        }
        delay(120L)
        val extracted = ChimanewCoverGlowCache.extractAndStore(
            context = context,
            cacheKey = normalizedKey,
            model = model,
        )
        if (extracted != null) {
            lastColorState.value = Color(extracted)
        }
    }

    return when {
        normalizedKey == null -> fallbackColor
        instantCachedRgb != null -> Color(instantCachedRgb)
        else -> lastColorState.value
    }
}

/**
 * Continuous borderless ambient aura behind Details screens that fades smoothly into the theme background.
 */
@Composable
fun CoverGlowBox(
    model: Any?,
    cacheKey: String? = null,
    modifier: Modifier = Modifier,
    glowHeight: Dp = 680.dp,
    baseColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val extractedColor = rememberCoverDominantColor(model = model, cacheKey = cacheKey)
    val glowKey = remember(model, cacheKey) { ChimanewCoverGlowCache.normalizeKey(model, cacheKey) }
    val animatedGlowColor = key(glowKey) {
        val animated by animateColorAsState(
            targetValue = extractedColor.copy(alpha = 0.30f),
            animationSpec = tween(550),
            label = "chimanewAmbientGlowColor",
        )
        animated
    }

    Box(modifier = modifier.background(baseColor)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(glowHeight)
                .align(Alignment.TopCenter)
                .background(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.14f to animatedGlowColor.copy(alpha = 0.08f),
                            0.36f to animatedGlowColor,
                            0.58f to animatedGlowColor.copy(alpha = 0.18f),
                            0.78f to animatedGlowColor.copy(alpha = 0.04f),
                            1.00f to Color.Transparent,
                        ),
                    ),
                ),
        )
        content()
    }
}
