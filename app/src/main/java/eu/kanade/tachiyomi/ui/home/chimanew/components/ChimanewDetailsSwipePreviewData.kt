// EaZy Nuvio+ / Chimanew: Pure preload resolution, filtering & sorting helpers for Details swipe previews
package eu.kanade.tachiyomi.ui.home.chimanew.components

import android.content.Context
import androidx.compose.ui.graphics.Color
import eu.kanade.domain.manga.model.downloadedFilter
import eu.kanade.presentation.manga.components.toEstimatedReadingTime
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.source.getNameForAnimeInfo
import eu.kanade.tachiyomi.source.getNameForMangaInfo
import eu.kanade.tachiyomi.source.isIncognitoModeEnabled
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_ANIME
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_MANGA
import eu.kanade.tachiyomi.ui.home.chimanew.data.ArtworkWaterfallRepository
import eu.kanade.tachiyomi.ui.home.chimanew.data.CommunityRating
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.service.getChapterSort
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.episode.model.Episode
import tachiyomi.domain.episode.service.getEpisodeSort
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.applyFilter
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.source.model.StubSource
import tachiyomi.source.local.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant

internal data class ResolvedSiblingArt(
    val bannerModel: Any?,
    val coverModel: Any?,
    val backdropModel: Any?,
    val backdropKey: String?,
    val mangaForHero: Manga,
    val title: String,
    val author: String?,
    val artist: String?,
    val status: Long,
    val fetchInterval: Int,
    val expectedNextUpdate: Instant?,
    val sourceName: String,
    val isStubSource: Boolean,
    val isSourceIncognito: Boolean,
    val favorite: Boolean,
    val trackingCount: Int,
    val description: String?,
    val notes: String,
    val genres: List<String>,
    val distinctCount: Int?,
    val readingTime: String?,
    val previewItems: List<Pair<String, String?>>,
    val hasUnread: Boolean,
    val isStarted: Boolean,
    val communityRatings: List<CommunityRating>,
    val seedColor: Color?,
)

internal fun distinctPreviewChapterCount(chapters: List<Chapter>): Int {
    return chapters.distinctBy { ch ->
        if (ch.isRecognizedNumber) {
            "num:${ch.chapterNumber}"
        } else {
            val normalized = ch.name.trim().lowercase()
            if (normalized.isNotEmpty()) "name:$normalized" else "id:${ch.id}"
        }
    }.size
}

internal fun distinctPreviewEpisodeCount(episodes: List<Episode>): Int {
    return episodes.distinctBy { ep ->
        if (ep.isRecognizedNumber) {
            "num:${ep.episodeNumber}"
        } else {
            val normalized = ep.name.trim().lowercase()
            if (normalized.isNotEmpty()) "name:$normalized" else "id:${ep.id}"
        }
    }.size
}

internal fun filterAndSortPreviewChapters(
    chapters: List<Chapter>,
    manga: Manga,
    // Default resolves the global downloaded-only preference via Injekt (bound in the app);
    // JVM unit tests pass an explicit value since no BasePreferences binding exists there.
    // Must stay before isChapterDownloaded so callers can use a trailing lambda for it.
    downloadedFilter: TriState = runCatching { manga.downloadedFilter }.getOrDefault(TriState.DISABLED),
    isChapterDownloaded: (Chapter) -> Boolean,
): List<Chapter> {
    val isLocalManga = manga.isLocal()
    val unreadFilter = manga.unreadFilter
    val bookmarkedFilter = manga.bookmarkedFilter
    return chapters
        .filter { ch -> applyFilter(unreadFilter) { !ch.read } }
        .filter { ch -> applyFilter(bookmarkedFilter) { ch.bookmark } }
        .filter { ch -> applyFilter(downloadedFilter) { isChapterDownloaded(ch) || isLocalManga } }
        .distinctBy { it.id }
        .sortedWith(getChapterSort(manga))
}

internal fun filterAndSortPreviewEpisodes(
    episodes: List<Episode>,
    anime: Anime,
): List<Episode> {
    val unseenFilter = anime.unseenFilter
    val bookmarkedFilter = anime.bookmarkedFilter
    return episodes
        .filter { ep -> applyFilter(unseenFilter) { !ep.seen } }
        .filter { ep -> applyFilter(bookmarkedFilter) { ep.bookmark } }
        .distinctBy { it.id }
        .sortedWith(getEpisodeSort(anime))
}

internal fun resolveSiblingArt(
    context: Context,
    entry: SiblingEntryPreview,
    preferences: ChimanewPreferences,
    waterfallRepo: ArtworkWaterfallRepository,
    useAnilistArtwork: Boolean,
    detailsPageLayout: Int,
    detailsBackdropArtwork: Int,
    detailsAllowCoverFallback: Boolean,
): ResolvedSiblingArt {
    val preloadedManga = if (entry.mediaType == MEDIA_TYPE_MANGA) {
        ChimanewDetailsPreloadCache.getManga(entry.id)
    } else null
    val preloadedAnime = if (entry.mediaType == MEDIA_TYPE_ANIME) {
        ChimanewDetailsPreloadCache.getAnime(entry.id)
    } else null

    val resolvedTitle = preloadedManga?.manga?.title
        ?: preloadedAnime?.anime?.title
        ?: entry.title
    val lookupTitle = preloadedManga?.manga?.ogTitle?.takeIf { it.isNotBlank() }
        ?: preloadedAnime?.anime?.ogTitle?.takeIf { it.isNotBlank() }
        ?: entry.ogTitle?.takeIf { it.isNotBlank() }
        ?: resolvedTitle

    val cached = if (lookupTitle.isNotBlank()) {
        waterfallRepo.getCached(
            title = lookupTitle,
            defaultCoverUrl = preloadedManga?.manga?.thumbnailUrl
                ?: preloadedAnime?.anime?.thumbnailUrl
                ?: entry.thumbnailUrl,
            mangaId = entry.id,
            mediaType = entry.mediaType,
        )
    } else null

    val customBanner = when (entry.mediaType) {
        MEDIA_TYPE_ANIME -> preferences.animeCustomBannerUrl(entry.id).get()
        else -> preferences.mangaCustomBannerUrl(entry.id).get()
    }
    val excludedBanners = when (entry.mediaType) {
        MEDIA_TYPE_ANIME -> preferences.animeExcludedBannerSources(entry.id).get()
        else -> preferences.mangaExcludedBannerSources(entry.id).get()
    }
    val isBannerDisabled = detailsPageLayout == 3 ||
        detailsBackdropArtwork == 3 ||
        excludedBanners.contains("ALL") ||
        customBanner.equals("NONE", ignoreCase = true)

    val validCustomBanner = customBanner.takeIf {
        it.isNotBlank() &&
            !it.equals("NONE", ignoreCase = true) &&
            !it.equals("COVER", ignoreCase = true) &&
            (lookupTitle.isBlank() || waterfallRepo.isCustomBannerMatchedToEntry(it, lookupTitle, entry.mediaType))
    }

    val effectiveCoverModel: Any? = when {
        preloadedManga != null -> ChimanewDetailsPreloadCache.resolveExactMangaCoverModel(preloadedManga, useAnilistArtwork)
        preloadedAnime != null -> preloadedAnime.anime
        useAnilistArtwork && !cached?.posterUrl.isNullOrBlank() -> cached!!.posterUrl!!
        else -> entry.thumbnailUrl
    }

    val effectiveBannerModel: Any? = when {
        isBannerDisabled -> null
        customBanner.equals("COVER", ignoreCase = true) -> preloadedManga?.manga ?: preloadedAnime?.anime ?: effectiveCoverModel
        validCustomBanner != null -> validCustomBanner
        !entry.bannerUrl.isNullOrBlank() -> entry.bannerUrl
        useAnilistArtwork && !cached?.bannerUrl.isNullOrBlank() -> cached!!.bannerUrl!!
        detailsAllowCoverFallback -> effectiveCoverModel
        else -> null
    }

    val backdropModel: Any? = effectiveBannerModel ?: effectiveCoverModel
    val backdropKey = (backdropModel as? String) ?: when (entry.mediaType) {
        MEDIA_TYPE_ANIME -> "anime_cover_${entry.id}_${preloadedAnime?.anime?.coverLastModified ?: entry.coverLastModified}"
        else -> "manga_cover_${entry.id}_${preloadedManga?.manga?.coverLastModified ?: entry.coverLastModified}"
    }

    val filteredMangaChapters = if (preloadedManga != null) {
        val downloadManager = runCatching { Injekt.get<DownloadManager>() }.getOrNull()
        val mergedMangaMap = preloadedManga.mergedData?.manga.orEmpty()
        filterAndSortPreviewChapters(preloadedManga.chapters, preloadedManga.manga) { ch ->
            if (downloadManager == null) {
                false
            } else {
                val m = mergedMangaMap.getOrElse(ch.mangaId) { preloadedManga.manga }
                downloadManager.isChapterDownloaded(ch.name, ch.scanlator, ch.url, m.ogTitle, m.source)
            }
        }
    } else emptyList()

    val filteredAnimeEpisodes = if (preloadedAnime != null) {
        filterAndSortPreviewEpisodes(preloadedAnime.episodes, preloadedAnime.anime)
    } else emptyList()

    val distinctCount: Int? = when {
        preloadedManga != null -> distinctPreviewChapterCount(filteredMangaChapters)
        preloadedAnime != null -> distinctPreviewEpisodeCount(filteredAnimeEpisodes)
        else -> null
    }

    val readingTime: String? = when {
        preloadedManga != null && distinctCount != null -> distinctCount.toEstimatedReadingTime(context)
        else -> null
    }

    val previewItems: List<Pair<String, String?>> = when {
        preloadedManga != null -> filteredMangaChapters.take(5).map { ch ->
            ch.name to ch.scanlator?.takeIf { it.isNotBlank() }
        }
        preloadedAnime != null -> filteredAnimeEpisodes.take(5).map { ep ->
            ep.name to ep.scanlator?.takeIf { it.isNotBlank() }
        }
        else -> emptyList()
    }

    val hasUnread = when {
        preloadedManga != null -> filteredMangaChapters.any { !it.read }
        preloadedAnime != null -> filteredAnimeEpisodes.any { !it.seen }
        else -> false
    }
    val isStarted = when {
        preloadedManga != null -> preloadedManga.chapters.any { it.read }
        preloadedAnime != null -> preloadedAnime.episodes.any { it.seen }
        else -> false
    }

    val sourceName = when {
        preloadedManga != null -> runCatching {
            preloadedManga.source.getNameForMangaInfo(preloadedManga.mergedData?.sources)
        }.getOrDefault(preloadedManga.source.name)
        preloadedAnime != null -> runCatching {
            preloadedAnime.source.getNameForAnimeInfo()
        }.getOrDefault(preloadedAnime.source.name)
        else -> ""
    }

    val isSourceIncognito = preloadedManga?.source?.let {
        runCatching { it.isIncognitoModeEnabled() }.getOrDefault(false)
    } ?: false

    val genres = preloadedManga?.manga?.genre.orEmpty().ifEmpty { preloadedAnime?.anime?.genre.orEmpty() }
    val author = preloadedManga?.manga?.author ?: preloadedAnime?.anime?.author ?: entry.author
    val artist = preloadedManga?.manga?.artist ?: preloadedAnime?.anime?.artist
    val status = preloadedManga?.manga?.status ?: preloadedAnime?.anime?.status ?: 0L

    val mangaForHero = preloadedManga?.manga ?: Manga.create().copy(
        id = entry.id,
        ogTitle = resolvedTitle.ifBlank { lookupTitle },
        ogAuthor = author,
        ogArtist = artist,
        ogStatus = status,
        ogGenre = genres,
        ogThumbnailUrl = preloadedAnime?.anime?.thumbnailUrl ?: entry.thumbnailUrl,
    )

    val rawRatings = preloadedManga?.communityRatings?.takeIf { it.isNotEmpty() }
        ?: preloadedAnime?.communityRatings?.takeIf { it.isNotEmpty() }
        ?: cached?.ratings.orEmpty()

    val seedColor = when {
        preloadedManga != null -> preloadedManga.manga.asMangaCover().vibrantCoverColor?.let { Color(it) }
        preloadedAnime != null -> preloadedAnime.anime.asAnimeCover().vibrantCoverColor?.let { Color(it) }
        else -> null
    }

    return ResolvedSiblingArt(
        bannerModel = effectiveBannerModel,
        coverModel = effectiveCoverModel,
        backdropModel = backdropModel,
        backdropKey = backdropKey,
        mangaForHero = mangaForHero,
        title = resolvedTitle,
        author = author,
        artist = artist,
        status = status,
        fetchInterval = preloadedManga?.manga?.fetchInterval ?: preloadedAnime?.anime?.fetchInterval ?: 0,
        expectedNextUpdate = preloadedManga?.manga?.expectedNextUpdate ?: preloadedAnime?.anime?.expectedNextUpdate,
        sourceName = sourceName,
        isStubSource = preloadedManga?.source is StubSource,
        isSourceIncognito = isSourceIncognito,
        favorite = preloadedManga?.manga?.favorite ?: preloadedAnime?.anime?.favorite ?: false,
        trackingCount = preloadedManga?.trackingCount ?: preloadedAnime?.trackingCount ?: 0,
        description = preloadedManga?.manga?.description ?: preloadedAnime?.anime?.description,
        notes = preloadedManga?.manga?.notes.orEmpty(),
        genres = genres,
        distinctCount = distinctCount,
        readingTime = readingTime,
        previewItems = previewItems,
        hasUnread = hasUnread,
        isStarted = isStarted,
        communityRatings = rawRatings.filter { it.score10 > 0f && it.score100 > 0 },
        seedColor = seedColor,
    )
}
