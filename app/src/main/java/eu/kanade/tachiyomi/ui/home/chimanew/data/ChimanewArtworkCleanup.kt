package eu.kanade.tachiyomi.ui.home.chimanew.data

import android.content.Context
import android.net.Uri
import android.text.format.Formatter
import coil3.imageLoader
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewHomeScreenModel
import eu.kanade.tachiyomi.ui.home.chimanew.components.ChimanewDetailsPreloadCache
import eu.kanade.tachiyomi.ui.home.chimanew.components.NuvioPaletteColorCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

/**
 * Immediate background cleanup when a user swaps or resets a custom cover or banner, plus
 * full artwork-cache inspection/clearing and custom-banner reset utilities.
 * Evicts replaced online URLs (including common preview/thumbnail variants) from Coil memory +
 * disk cache and deletes orphaned local gallery banner files under filesDir/custom_banners
 * without touching preserved default art.
 */
object ChimanewArtworkCleanup {

    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val CUSTOM_BANNER_PREF_PREFIXES = listOf(
        "pref_chimanew_manga_banner_",
        "pref_chimanew_manga_hero_banner_",
        "pref_chimanew_anime_banner_",
        "pref_chimanew_anime_hero_banner_",
        "pref_chimanew_novel_banner_",
        "pref_chimanew_novel_hero_banner_",
    )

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

    /**
     * Expands a replaced artwork URL into its closely related preview/full-res variants
     * (e.g. MangaDex .512.jpg / .256.jpg and Kitsu /large/ vs /original/) so picker
     * thumbnails don't linger on disk after the user swaps artwork.
     */
    internal fun expandEvictionUrls(url: String): Set<String> {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return emptySet()
        val variants = linkedSetOf(trimmed)
        if (trimmed.contains("uploads.mangadex.org", ignoreCase = true)) {
            val base = trimmed.removeSuffix(".512.jpg").removeSuffix(".256.jpg")
            variants.add(base)
            variants.add("$base.512.jpg")
            variants.add("$base.256.jpg")
        } else if (trimmed.contains("media.kitsu.", ignoreCase = true)) {
            when {
                trimmed.contains("/original/") -> variants.add(trimmed.replace("/original/", "/large/"))
                trimmed.contains("/large/") -> variants.add(trimmed.replace("/large/", "/original/"))
                trimmed.contains("/original.") -> variants.add(trimmed.replace("/original.", "/large."))
                trimmed.contains("/large.") -> variants.add(trimmed.replace("/large.", "/original."))
            }
        }
        return variants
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
        val expandedTargets = expandEvictionUrls(targetUrl).filter { candidate ->
            shouldEvictUrl(candidate, newUrl, preserveUrls)
        }

        cleanupScope.launch {
            try {
                // 1. Delete orphaned local gallery banner file if it lives inside filesDir/custom_banners
                val customBannersDir = appContext.filesDir.resolve("custom_banners")
                val localFile = resolveOwnedCustomBannerFile(customBannersDir, targetUrl)
                if (localFile != null && localFile.exists()) {
                    localFile.delete()
                }

                // 2. Evict replaced URL + preview variants from Coil disk cache
                val loader = appContext.imageLoader
                expandedTargets.forEach { candidate ->
                    loader.diskCache?.remove(candidate)
                }

                // 3. Evict matching keys from Coil memory cache without nuking unrelated cached covers
                val memCache = loader.memoryCache
                if (memCache != null) {
                    val keysToRemove = memCache.keys.filter { key ->
                        expandedTargets.any { candidate -> key.key == candidate || key.key.contains(candidate) }
                    }
                    keysToRemove.forEach { memCache.remove(it) }
                }

                // 4. Clear stale details preload snapshots & palette cache referencing replaced artwork
                ChimanewDetailsPreloadCache.clear()
                NuvioPaletteColorCache.clear()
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

    private fun directorySizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }

    fun computeArtworkCacheSizeBytes(context: Context): Long {
        val appContext = context.applicationContext
        val coilDiskDir = appContext.cacheDir.resolve("image_cache")
        val waterfallJson = appContext.filesDir.resolve("chimanew_artwork_waterfall_cache.json")
        val anilistJson = appContext.filesDir.resolve("chimanew_anilist_title_cache.json")
        val backdropBlurDir = appContext.cacheDir.resolve("artwork_backdrop_cache")
        return directorySizeBytes(coilDiskDir) +
            (if (waterfallJson.exists()) waterfallJson.length() else 0L) +
            (if (anilistJson.exists()) anilistJson.length() else 0L) +
            directorySizeBytes(backdropBlurDir)
    }

    fun formatCacheSize(context: Context, bytes: Long): String {
        return Formatter.formatShortFileSize(context, bytes.coerceAtLeast(0L))
    }

    /**
     * Thoroughly clears Coil's image disk & memory caches, all 8 artwork provider caches,
     * persisted artwork JSON lookup caches, details preload cache, palette cache, and orphaned
     * local custom_banners files without deleting the user's active custom cover/banner choices.
     *
     * @return approximate bytes freed.
     */
    suspend fun clearAllArtworkCaches(context: Context): Long = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val beforeBytes = computeArtworkCacheSizeBytes(appContext)

        try {
            val loader = appContext.imageLoader
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Failed to clear Coil image cache" }
        }

        try {
            appContext.cacheDir.resolve("artwork_backdrop_cache").deleteRecursively()
        } catch (_: Exception) {}

        try {
            Injekt.get<ArtworkWaterfallRepository>().clearCache()
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Failed to clear ArtworkWaterfallRepository cache" }
        }

        ChimanewDetailsPreloadCache.clear()
        NuvioPaletteColorCache.clear()

        // Prune orphaned local gallery banner files not referenced by any current banner preference
        try {
            val customBannersDir = appContext.filesDir.resolve("custom_banners")
            if (customBannersDir.isDirectory) {
                val allPrefs: Map<String, *> = runCatching { Injekt.get<PreferenceStore>().getAll() }.getOrDefault(emptyMap<String, Any?>())
                val referencedFiles = allPrefs.entries
                    .filter { (k, _) -> CUSTOM_BANNER_PREF_PREFIXES.any { k.startsWith(it) } }
                    .mapNotNull { (_, v) -> (v as? String)?.let { resolveOwnedCustomBannerFile(customBannersDir, it) } }
                    .toSet()
                customBannersDir.listFiles().orEmpty().forEach { file ->
                    if (file.isFile && file.canonicalFile !in referencedFiles) {
                        file.delete()
                    }
                }
            }
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Failed to prune orphaned custom banners" }
        }

        ChimanewHomeScreenModel.triggerRefresh()
        val afterBytes = computeArtworkCacheSizeBytes(appContext)
        (beforeBytes - afterBytes).coerceAtLeast(0L)
    }

    /**
     * Resets all per-entry custom banner overrides, custom hero banners, and banner framing
     * across Manga, Anime, and Novels so every series cleanly uses its matched banner.
     *
     * @return number of preference keys cleared.
     */
    suspend fun resetAllCustomBanners(context: Context): Int = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        var clearedCount = 0
        try {
            val store = Injekt.get<PreferenceStore>()
            val allKeys = store.getAll().keys.filter { key ->
                CUSTOM_BANNER_PREF_PREFIXES.any { key.startsWith(it) }
            }
            allKeys.forEach { key ->
                runCatching {
                    when {
                        key.contains("_banner_fx_") || key.contains("_banner_fy_") || key.contains("_banner_zoom_") ->
                            store.getFloat(key, 0f).delete()
                        else -> store.getString(key, "").delete()
                    }
                    clearedCount++
                }
            }
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Failed to reset custom banner preferences" }
        }

        try {
            appContext.filesDir.resolve("custom_banners").deleteRecursively()
        } catch (_: Exception) {}

        try {
            appContext.imageLoader.memoryCache?.clear()
        } catch (_: Exception) {}

        ChimanewDetailsPreloadCache.clear()
        NuvioPaletteColorCache.clear()
        ChimanewHomeScreenModel.triggerRefresh()
        clearedCount
    }
}
