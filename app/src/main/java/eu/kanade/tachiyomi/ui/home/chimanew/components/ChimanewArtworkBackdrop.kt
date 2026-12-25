// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.components

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val backdropCache = LruCache<String, ImageBitmap>(24)

private val backdropScrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.34f),
    0.55f to Color.Black.copy(alpha = 0.48f),
    1f to Color.Black.copy(alpha = 0.68f),
)

private val backdropInFlight = ConcurrentHashMap<String, Deferred<ImageBitmap?>>()
private val backdropScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

internal fun canonicalArtworkKey(model: Any?, explicitKey: String? = null): String? {
    val raw = explicitKey?.takeIf { it.isNotBlank() }
        ?: (model as? String)?.takeIf { it.isNotBlank() }
        ?: model?.toString()?.takeIf { it.isNotBlank() }
        ?: return null
    return raw.trim()
        .removeSuffix(".512.jpg")
        .removeSuffix(".256.jpg")
        .replace("/large/", "/original/")
}

/**
 * Decodes, 3-pass box-blurs at 128px, and caches a backdrop ImageBitmap in a bounded LRU.
 * Concurrent calls coalesce onto one in-flight job, and the 128px software decode never enters
 * Coil's shared RAM cache.
 */
suspend fun prefetchArtworkBackdrop(
    context: Context,
    model: Any?,
    explicitKey: String? = null,
): ImageBitmap? {
    if (model == null) return null
    val cacheKey = canonicalArtworkKey(model, explicitKey) ?: return null
    backdropCache.get(cacheKey)?.let { return it }
    val appContext = context.applicationContext
    val deferred = backdropInFlight.computeIfAbsent(cacheKey) {
        backdropScope.async { loadArtworkBackdrop(appContext, model, cacheKey) }
    }
    deferred.invokeOnCompletion { backdropInFlight.remove(cacheKey, deferred) }
    return deferred.await()
}

private suspend fun loadArtworkBackdrop(
    context: Context,
    model: Any,
    cacheKey: String,
): ImageBitmap? {
    backdropCache.get(cacheKey)?.let { return it }
    val request = ImageRequest.Builder(context)
        .data(model)
        .size(128)
        .precision(Precision.INEXACT)
        .allowHardware(false)
        .memoryCachePolicy(CachePolicy.DISABLED)
        .build()
    val result = try {
        SingletonImageLoader.get(context).execute(request) as? SuccessResult
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Throwable) {
        null
    } ?: return null
    val blurred = withContext(Dispatchers.Default) {
        try {
            val srcBitmap = result.image.toBitmap()
            val readable = if (srcBitmap.config == Bitmap.Config.HARDWARE) {
                srcBitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                srcBitmap
            }
            val w = readable.width
            val h = readable.height
            if (w <= 0 || h <= 0) {
                if (readable !== srcBitmap) readable.recycle()
                null
            } else {
                val pixels = IntArray(w * h)
                readable.getPixels(pixels, 0, w, 0, 0, w, h)
                if (readable !== srcBitmap) readable.recycle()
                blurBackdropPixels(pixels, w, h)
                val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                out.setPixels(pixels, 0, w, 0, 0, w, h)
                out.asImageBitmap()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    } ?: return null

    backdropCache.put(cacheKey, blurred)
    return blurred
}

/**
 * Loads a micro-thumbnail of the artwork, runs a fast 3-pass box-blur, and caches it in LRU RAM.
 * Retains previous bitmap across transitions until the next is ready (zero-flash).
 */
@Composable
fun rememberArtworkBackdrop(
    model: Any?,
    cacheKey: String? = null,
    enabled: Boolean = true,
): ImageBitmap? {
    val context = LocalContext.current
    val effectiveKey = remember(model, cacheKey) { canonicalArtworkKey(model, cacheKey) }
    var image by remember {
        mutableStateOf(if (enabled && effectiveKey != null) backdropCache.get(effectiveKey) else null)
    }
    LaunchedEffect(effectiveKey, enabled, context) {
        if (!enabled || effectiveKey == null || model == null) {
            image = null
            return@LaunchedEffect
        }
        backdropCache.get(effectiveKey)?.let {
            image = it
            return@LaunchedEffect
        }
        image = prefetchArtworkBackdrop(context, model, effectiveKey)
    }

    if (!enabled || effectiveKey == null) return null
    backdropCache.get(effectiveKey)?.let { return it }
    return image
}

/**
 * Full-screen blurred backdrop canvas with gentle vertical scrim for text legibility.
 */
@Composable
fun ArtworkBackdrop(
    image: ImageBitmap?,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    baseColor: Color = MaterialTheme.colorScheme.background,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor),
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                alignment = alignment,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdropScrim),
        )
    }
}

/**
 * Shared Details page background state provided to toolbars and headers so the scrolled
 * top bar blends seamlessly into Cinematic Blur / Ambient Glow canvases like OmniTrack.
 */
@Immutable
data class DetailsBackdropState(
    val mode: Int = 2, // 0 = Cinematic Blur, 1 = Ambient Glow, 2 = Solid Theme
    val blurredImage: ImageBitmap? = null,
    val dominantColor: Color? = null,
)

val LocalDetailsBackdropState = compositionLocalOf { DetailsBackdropState() }

/**
 * Direct pixel alpha masking using a 17-stop quintic smoothstep curve and DstIn compositing.
 * Feathers the lower portion of the hero banner seamlessly into the blurred background canvas
 * with zero hard boundary lines.
 */
fun Modifier.featherArtwork(startYRatio: Float = 0.56f): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}.drawWithCache {
    val fade = Brush.verticalGradient(
        colorStops = Array(17) { index ->
            val t = index / 16f
            val progress = t * t * t * (t * (t * 6f - 15f) + 10f)
            t to Color.Black.copy(alpha = 1f - progress)
        },
        startY = size.height * startYRatio,
        endY = size.height,
    )
    onDrawWithContent {
        drawContent()
        drawRect(fade, blendMode = BlendMode.DstIn)
    }
}

/**
 * Soft alpha fade for collapsed descriptions over transparent Cinematic Blur / Ambient Glow canvases.
 * Dissolves the bottom edge of the text directly into whatever backdrop is behind it with zero black box.
 */
fun Modifier.featherCollapsedDescription(fadeRatio: Float = 0.58f): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}.drawWithCache {
    val fade = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to Color.Black,
            0.55f to Color.Black.copy(alpha = 0.72f),
            0.85f to Color.Black.copy(alpha = 0.18f),
            1.0f to Color.Transparent,
        ),
        startY = size.height * fadeRatio,
        endY = size.height,
    )
    onDrawWithContent {
        drawContent()
        drawRect(fade, blendMode = BlendMode.DstIn)
    }
}

/**
 * High-performance 3-pass box blur across raw pixel arrays in linear time O(N).
 */
internal fun blurBackdropPixels(pixels: IntArray, width: Int, height: Int) {
    require(width > 0 && height > 0 && pixels.size == width * height)
    val scratch = IntArray(pixels.size)
    val radius = (minOf(width, height) / 12).coerceAtLeast(2)
    repeat(3) {
        blurBackdropPass(pixels, scratch, width, height, radius, horizontal = true)
        blurBackdropPass(scratch, pixels, width, height, radius, horizontal = false)
    }
}

private fun blurBackdropPass(
    source: IntArray,
    target: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    horizontal: Boolean,
) {
    val length = if (horizontal) width else height
    val lines = if (horizontal) height else width
    val stride = if (horizontal) 1 else width
    val count = radius * 2 + 1

    repeat(lines) { line ->
        val start = if (horizontal) line * width else line
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val pixel = source[start + offset.coerceIn(0, length - 1) * stride]
            alpha += pixel ushr 24
            red += (pixel ushr 16) and 255
            green += (pixel ushr 8) and 255
            blue += pixel and 255
        }
        repeat(length) { position ->
            target[start + position * stride] = ((alpha / count) shl 24) or
                ((red / count) shl 16) or ((green / count) shl 8) or (blue / count)
            val leaving = source[start + (position - radius).coerceAtLeast(0) * stride]
            val entering = source[start + (position + radius + 1).coerceAtMost(length - 1) * stride]
            alpha += (entering ushr 24) - (leaving ushr 24)
            red += ((entering ushr 16) and 255) - ((leaving ushr 16) and 255)
            green += ((entering ushr 8) and 255) - ((leaving ushr 8) and 255)
            blue += (entering and 255) - (leaving and 255)
        }
    }
}
