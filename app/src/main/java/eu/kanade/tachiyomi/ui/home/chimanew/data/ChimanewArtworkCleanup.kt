package eu.kanade.tachiyomi.ui.home.chimanew.data

import android.content.Context
import android.net.Uri
import coil3.imageLoader
import eu.kanade.tachiyomi.ui.home.chimanew.components.ChimanewDetailsPreloadCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.File

/**
 * Immediate background cleanup when a user swaps or resets a custom cover or banner.
 * Evicts replaced online URLs from Coil memory + disk cache and deletes orphaned local
 * gallery banner files under filesDir/custom_banners without touching preserved default art.
 */
object ChimanewArtworkCleanup {

    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun shouldEvictUrl(
        oldUrl: String?,
        newUrl: String? = null,
        preserveUrls: Set<String> = emptySet(),
    ): Boolean {
        val candidate = oldUrl?.trim().orEmpty()
        if (candidate.isEmpty()) return false
        if (candidate.equals("NONE", ignoreCase = true) || candidate.equals("COVER", ignoreCase = true)) {
            return false
        }
        if (newUrl != null && candidate == newUrl.trim()) return false
        if (preserveUrls.any { it.isNotBlank() && it.trim() == candidate }) return false
        return true
    }

    internal fun resolveOwnedCustomBannerFile(customBannersDir: File, url: String): File? {
        val trimmed = url.trim()
        val rawPath = when {
            trimmed.startsWith("file:", ignoreCase = true) -> {
                runCatching { java.net.URI(trimmed).path }.getOrNull()
                    ?: trimmed.removePrefix("file://").removePrefix("file:")
            }
            trimmed.startsWith("/") -> trimmed
            else -> return null
        }
        if (rawPath.isBlank()) return null
        return runCatching {
            val baseCanonical = customBannersDir.canonicalFile
            val targetCanonical = File(rawPath).canonicalFile
            if (targetCanonical.parentFile == baseCanonical) targetCanonical else null
        }.getOrNull()
    }

    fun evictReplacedArtwork(
        context: Context,
        oldUrl: String?,
        newUrl: String? = null,
        preserveUrls: Set<String> = emptySet(),
    ) {
        if (!shouldEvictUrl(oldUrl, newUrl, preserveUrls)) return
        val targetUrl = oldUrl!!.trim()
        val appContext = context.applicationContext

        cleanupScope.launch {
            try {
                // 1. Delete orphaned local gallery banner file if it lives inside filesDir/custom_banners
                val customBannersDir = appContext.filesDir.resolve("custom_banners")
                val localFile = resolveOwnedCustomBannerFile(customBannersDir, targetUrl)
                if (localFile != null && localFile.exists()) {
                    localFile.delete()
                }

                // 2. Evict replaced URL from Coil disk cache
                val loader = appContext.imageLoader
                loader.diskCache?.remove(targetUrl)

                // 3. Evict matching keys from Coil memory cache without nuking unrelated cached covers
                val memCache = loader.memoryCache
                if (memCache != null) {
                    val keysToRemove = memCache.keys.filter { key ->
                        key.key == targetUrl || key.key.contains(targetUrl)
                    }
                    keysToRemove.forEach { memCache.remove(it) }
                }

                // 4. Clear stale details preload snapshots referencing replaced artwork
                ChimanewDetailsPreloadCache.clear()
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Failed to evict replaced artwork: $targetUrl" }
            }
        }
    }

    fun deleteOwnedCustomBannerIfUnreferenced(
        context: Context,
        fileName: String,
        stillReferencedUrls: Set<String> = emptySet(),
    ) {
        val appContext = context.applicationContext
        cleanupScope.launch {
            try {
                val file = appContext.filesDir.resolve("custom_banners").resolve(fileName)
                if (!file.exists()) return@launch
                val uriStr = Uri.fromFile(file).toString()
                val canonicalUri = file.toURI().toString()
                if (stillReferencedUrls.any { it == uriStr || it == canonicalUri || it == file.absolutePath }) {
                    return@launch
                }
                file.delete()
                appContext.imageLoader.diskCache?.remove(canonicalUri)
                appContext.imageLoader.diskCache?.remove(uriStr)
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Failed to clean up local custom banner: $fileName" }
            }
        }
    }
}
