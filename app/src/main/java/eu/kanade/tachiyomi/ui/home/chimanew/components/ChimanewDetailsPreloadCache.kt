// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.components

import android.content.Context
import android.util.LruCache
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.asDrawable
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Scale
import eu.kanade.domain.chapter.interactor.GetAvailableScanlators
import eu.kanade.domain.episode.interactor.GetAvailableAnimeScanlators
import eu.kanade.domain.episode.interactor.GetExcludedAnimeScanlators
import eu.kanade.domain.manga.interactor.GetExcludedScanlators
import eu.kanade.domain.manga.model.hasCustomCover
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.data.coil.getBestColor
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_ANIME
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_MANGA
import eu.kanade.tachiyomi.ui.home.chimanew.data.ArtworkWaterfallRepository
import eu.kanade.tachiyomi.ui.home.chimanew.data.CommunityRating
import eu.kanade.tachiyomi.ui.manga.MergedMangaData
import eu.kanade.tachiyomi.util.system.getBitmapOrNull
import exh.metadata.metadata.base.FlatMetadata
import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import tachiyomi.domain.chapter.interactor.GetMergedChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.entries.anime.interactor.GetAnimeWithEpisodes
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.SeasonAnime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.episode.model.Episode
import tachiyomi.domain.manga.interactor.GetFlatMetadataById
import tachiyomi.domain.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.manga.interactor.GetMergedMangaById
import tachiyomi.domain.manga.interactor.GetMergedReferencesById
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.track.anime.repository.AnimeTrackRepository
import tachiyomi.domain.track.interactor.GetTracks
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap

data class PreloadedMangaDetails(
    val manga: Manga,
    val source: Source,
    val chapters: List<Chapter>,
    val availableScanlators: Set<String>,
    val excludedScanlators: Set<String>,
    val trackingCount: Int,
    val hasLoggedInTrackers: Boolean,
    val mergedData: MergedMangaData?,
    val flatMetadata: FlatMetadata?,
    val hasCustomCover: Boolean,
    val communityRatings: List<CommunityRating>,
    val cachedPosterUrl: String?,
    val cachedBannerUrl: String?,
    val loadedAtMs: Long = System.currentTimeMillis(),
)

data class PreloadedAnimeDetails(
    val anime: Anime,
    val source: AnimeSource,
    val episodes: List<Episode>,
    val seasons: List<SeasonAnime>,
    val availableScanlators: Set<String>,
    val excludedScanlators: Set<String>,
    val trackingCount: Int,
    val hasLoggedInTrackers: Boolean,
    val communityRatings: List<CommunityRating>,
    val cachedPosterUrl: String?,
    val cachedBannerUrl: String?,
    val loadedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Bounded in-memory preload cache for adjacent Details siblings (prev / next).
 *
 * Preloads full SQLite metadata + chapters/episodes + exact cover/banner models + Coil RAM images
 * in the background while viewing the current Details page, so:
 * 1. Incoming bilateral swipe cards show the REAL preloaded details & exact cover (zero skeleton bars, zero cover swap).
 * 2. MangaScreenModel / AnimeScreenModel initialize synchronously to State.Success on Frame 0 (zero loading flash).
 */
object ChimanewDetailsPreloadCache {
    private const val MAX_ENTRIES = 6
    private const val FRESHNESS_TTL_MS = 45_000L

    private val mangaCache = LruCache<Long, PreloadedMangaDetails>(MAX_ENTRIES)
    private val animeCache = LruCache<Long, PreloadedAnimeDetails>(MAX_ENTRIES)
    private val inFlightManga = ConcurrentHashMap.newKeySet<Long>()
    private val inFlightAnime = ConcurrentHashMap.newKeySet<Long>()

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun getManga(mangaId: Long): PreloadedMangaDetails? = mangaCache.get(mangaId)

    fun getAnime(animeId: Long): PreloadedAnimeDetails? = animeCache.get(animeId)

    fun invalidateManga(mangaId: Long) {
        mangaCache.remove(mangaId)
    }

    fun invalidateAnime(animeId: Long) {
        animeCache.remove(animeId)
    }

    fun clear() {
        mangaCache.evictAll()
        animeCache.evictAll()
    }

    suspend fun preloadManga(context: Context, mangaId: Long) {
        val existing = mangaCache.get(mangaId)
        val now = System.currentTimeMillis()
        if (existing != null && (now - existing.loadedAtMs) < FRESHNESS_TTL_MS) {
            warmMangaImages(context, existing)
            return
        }
        if (!inFlightManga.add(mangaId)) return
        try {
            val loaded = withContext(Dispatchers.IO) {
                val getMangaAndChapters = Injekt.get<GetMangaWithChapters>()
                val sourceManager = Injekt.get<SourceManager>()
                val manga = getMangaAndChapters.awaitManga(mangaId)
                val source = sourceManager.getOrStub(manga.source)

                val mergedReferences = Injekt.get<GetMergedReferencesById>().await(mangaId)
                val mergedData = mergedReferences.takeIf { it.isNotEmpty() }?.let { refs ->
                    MergedMangaData(
                        refs,
                        Injekt.get<GetMergedMangaById>().await(mangaId).associateBy { it.id },
                        refs.map { it.mangaSourceId }.distinct().map { sourceManager.getOrStub(it) },
                    )
                }
                val chapters = if (manga.source == MERGED_SOURCE_ID) {
                    Injekt.get<GetMergedChaptersByMangaId>().await(mangaId, applyFilter = true)
                } else {
                    getMangaAndChapters.awaitChapters(mangaId, applyFilter = true)
                }
                val availableScanlators = if (manga.source == MERGED_SOURCE_ID) {
                    Injekt.get<GetAvailableScanlators>().awaitMerge(mangaId)
                } else {
                    Injekt.get<GetAvailableScanlators>().await(mangaId)
                }
                val excludedScanlators = Injekt.get<GetExcludedScanlators>().await(mangaId)
                val flatMetadata = Injekt.get<GetFlatMetadataById>().await(mangaId)

                val trackerManager = Injekt.get<TrackerManager>()
                val loggedInTrackers = trackerManager.loggedInTrackers()
                val tracks = Injekt.get<GetTracks>().await(mangaId)
                val trackingCount = tracks.count { t -> loggedInTrackers.any { it.id == t.trackerId } }

                val hasCustomCover = manga.hasCustomCover()
                val waterfallRepo = Injekt.get<ArtworkWaterfallRepository>()
                val lookupTitle = manga.ogTitle.takeIf { it.isNotBlank() } ?: manga.title
                val cachedArt = waterfallRepo.getCached(
                    title = lookupTitle,
                    defaultCoverUrl = manga.thumbnailUrl,
                    mangaId = manga.id,
                    mediaType = MEDIA_TYPE_MANGA,
                )

                PreloadedMangaDetails(
                    manga = manga,
                    source = source,
                    chapters = chapters,
                    availableScanlators = availableScanlators,
                    excludedScanlators = excludedScanlators,
                    trackingCount = trackingCount,
                    hasLoggedInTrackers = loggedInTrackers.isNotEmpty(),
                    mergedData = mergedData,
                    flatMetadata = flatMetadata,
                    hasCustomCover = hasCustomCover,
                    communityRatings = cachedArt?.ratings.orEmpty(),
                    cachedPosterUrl = cachedArt?.posterUrl,
                    cachedBannerUrl = cachedArt?.bannerUrl,
                )
            }
            mangaCache.put(mangaId, loaded)
            _revision.value += 1
            warmMangaImages(context, loaded)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Non-fatal preload failure: normal screen load handles it
        } finally {
            inFlightManga.remove(mangaId)
        }
    }

    suspend fun preloadAnime(context: Context, animeId: Long) {
        val existing = animeCache.get(animeId)
        val now = System.currentTimeMillis()
        if (existing != null && (now - existing.loadedAtMs) < FRESHNESS_TTL_MS) {
            warmAnimeImages(context, existing)
            return
        }
        if (!inFlightAnime.add(animeId)) return
        try {
            val loaded = withContext(Dispatchers.IO) {
                val getAnimeAndEpisodes = Injekt.get<GetAnimeWithEpisodes>()
                val animeSourceManager = Injekt.get<AnimeSourceManager>()
                val animeRepository = Injekt.get<AnimeRepository>()
                val anime = getAnimeAndEpisodes.awaitManga(animeId)
                val source = animeSourceManager.getOrStub(anime.source)
                val episodes = getAnimeAndEpisodes.awaitChapters(animeId, applyScanlatorFilter = true)
                val seasons = animeRepository.getAnimeSeasonsById(animeId)
                val availableScanlators = Injekt.get<GetAvailableAnimeScanlators>().await(animeId)
                val excludedScanlators = Injekt.get<GetExcludedAnimeScanlators>().await(animeId)

                val trackerManager = Injekt.get<TrackerManager>()
                val loggedInTrackers = trackerManager.loggedInTrackers()
                val tracks = Injekt.get<AnimeTrackRepository>().getTracksByAnimeId(animeId)
                val trackingCount = tracks.count { t -> loggedInTrackers.any { it.id == t.trackerId } }

                val waterfallRepo = Injekt.get<ArtworkWaterfallRepository>()
                val lookupTitle = anime.ogTitle.takeIf { it.isNotBlank() } ?: anime.title
                val cachedArt = waterfallRepo.getCached(
                    title = lookupTitle,
                    defaultCoverUrl = anime.thumbnailUrl,
                    mangaId = anime.id,
                    mediaType = MEDIA_TYPE_ANIME,
                )

                PreloadedAnimeDetails(
                    anime = anime,
                    source = source,
                    episodes = episodes,
                    seasons = seasons,
                    availableScanlators = availableScanlators,
                    excludedScanlators = excludedScanlators,
                    trackingCount = trackingCount,
                    hasLoggedInTrackers = loggedInTrackers.isNotEmpty(),
                    communityRatings = cachedArt?.ratings.orEmpty(),
                    cachedPosterUrl = cachedArt?.posterUrl,
                    cachedBannerUrl = cachedArt?.bannerUrl,
                )
            }
            animeCache.put(animeId, loaded)
            _revision.value += 1
            warmAnimeImages(context, loaded)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Non-fatal preload failure
        } finally {
            inFlightAnime.remove(animeId)
        }
    }

    /**
     * Resolves the EXACT cover model matching MangaInfoBox 1:1 (respecting local custom cover files first).
     */
    fun resolveExactMangaCoverModel(
        preloaded: PreloadedMangaDetails,
        useAnilistArtwork: Boolean,
    ): Any = when {
        preloaded.hasCustomCover -> preloaded.manga
        useAnilistArtwork && !preloaded.cachedPosterUrl.isNullOrBlank() -> preloaded.cachedPosterUrl
        else -> preloaded.manga
    }

    private suspend fun warmMangaImages(context: Context, preloaded: PreloadedMangaDetails) {
        val prefs = Injekt.get<ChimanewPreferences>()
        val useAnilist = prefs.useAnilistArtworkInDetails().get()
        val backgroundMode = prefs.detailsBackgroundMode().get()
        val detailsPageLayout = prefs.detailsPageLayout().get()
        val detailsBackdropArtwork = prefs.detailsBackdropArtwork().get()
        val detailsAllowCoverFallback = prefs.detailsAllowCoverFallback().get()

        val coverModel = resolveExactMangaCoverModel(preloaded, useAnilist)
        val customBanner = prefs.mangaCustomBannerUrl(preloaded.manga.id).get()
        val excludedBanners = prefs.mangaExcludedBannerSources(preloaded.manga.id).get()
        val lookupTitle = preloaded.manga.ogTitle.takeIf { it.isNotBlank() } ?: preloaded.manga.title
        val isBannerDisabled = detailsPageLayout == 3 ||
            detailsBackdropArtwork == 3 ||
            excludedBanners.contains("ALL") ||
            customBanner.equals("NONE", ignoreCase = true)
        val validCustomBanner = customBanner.takeIf {
            it.isNotBlank() &&
                !it.equals("NONE", ignoreCase = true) &&
                !it.equals("COVER", ignoreCase = true) &&
                ArtworkWaterfallRepository.isCustomBannerValidForEntry(it, lookupTitle)
        }
        val effectiveBannerModel: Any? = when {
            isBannerDisabled -> null
            customBanner.equals("COVER", ignoreCase = true) -> preloaded.manga
            validCustomBanner != null -> validCustomBanner
            useAnilist && !preloaded.cachedBannerUrl.isNullOrBlank() -> preloaded.cachedBannerUrl
            detailsAllowCoverFallback -> coverModel
            else -> null
        }

        val loader = SingletonImageLoader.get(context)
        val (bannerW, bannerH) = computeHeroBannerBoundsPx(context, 380)
        if (effectiveBannerModel != null) {
            loader.enqueue(
                ImageRequest.Builder(context)
                    .data(effectiveBannerModel)
                    .size(bannerW, bannerH)
                    .scale(Scale.FILL)
                    .precision(Precision.INEXACT)
                    .allowHardware(true)
                    .crossfade(false)
                    .build(),
            )
        }
        loader.enqueue(
            ImageRequest.Builder(context)
                .data(coverModel)
                .allowHardware(true)
                .crossfade(false)
                .build(),
        )
        if (backgroundMode == 0) {
            val backdropModel: Any = effectiveBannerModel ?: coverModel
            val backdropKey = (backdropModel as? String)
                ?: "manga_cover_${preloaded.manga.id}_${preloaded.manga.coverLastModified}"
            prefetchArtworkBackdrop(context, backdropModel, backdropKey)
        }
        val mangaCover = preloaded.manga.asMangaCover()
        if (Injekt.get<UiPreferences>().themeCoverBased().get() && mangaCover.vibrantCoverColor == null) {
            withContext(Dispatchers.Default) {
                runCatching {
                    val result = loader.execute(
                        ImageRequest.Builder(context)
                            .data(preloaded.manga)
                            .size(160, 240)
                            .precision(Precision.INEXACT)
                            .allowHardware(false)
                            .crossfade(false)
                            .build(),
                    )
                    val bitmap = (result as? SuccessResult)?.image?.asDrawable(context.resources)?.getBitmapOrNull()
                    if (bitmap != null) {
                        val palette = Palette.from(bitmap).generate()
                        if (mangaCover.isMangaFavorite) {
                            palette.dominantSwatch?.let { swatch ->
                                mangaCover.dominantCoverColors = swatch.rgb to swatch.titleTextColor
                            }
                        }
                        palette.getBestColor()?.let { vibrantColor ->
                            mangaCover.vibrantCoverColor = vibrantColor
                            _revision.value += 1
                        }
                    }
                }
            }
        }
    }

    private suspend fun warmAnimeImages(context: Context, preloaded: PreloadedAnimeDetails) {
        val prefs = Injekt.get<ChimanewPreferences>()
        val backgroundMode = prefs.detailsBackgroundMode().get()
        val customBanner = prefs.animeCustomBannerUrl(preloaded.anime.id).get()
        val bannerModel: Any? = customBanner.takeIf {
            it.isNotBlank() && !it.equals("NONE", ignoreCase = true) && !it.equals("COVER", ignoreCase = true)
        } ?: preloaded.cachedBannerUrl

        val loader = SingletonImageLoader.get(context)
        val (bannerW, bannerH) = computeHeroBannerBoundsPx(context, 360)
        if (bannerModel != null) {
            loader.enqueue(
                ImageRequest.Builder(context)
                    .data(bannerModel)
                    .size(bannerW, bannerH)
                    .scale(Scale.FILL)
                    .precision(Precision.INEXACT)
                    .allowHardware(true)
                    .crossfade(false)
                    .build(),
            )
        }
        loader.enqueue(
            ImageRequest.Builder(context)
                .data(preloaded.anime)
                .allowHardware(true)
                .crossfade(false)
                .build(),
        )
        if (backgroundMode == 0) {
            val backdropModel: Any = bannerModel ?: preloaded.anime
            val backdropKey = (backdropModel as? String)
                ?: "anime_cover_${preloaded.anime.id}_${preloaded.anime.coverLastModified}"
            prefetchArtworkBackdrop(context, backdropModel, backdropKey)
        }
        val animeCover = preloaded.anime.asAnimeCover()
        if (Injekt.get<UiPreferences>().themeCoverBased().get() && animeCover.vibrantCoverColor == null) {
            withContext(Dispatchers.Default) {
                runCatching {
                    val result = loader.execute(
                        ImageRequest.Builder(context)
                            .data(preloaded.anime)
                            .size(160, 240)
                            .precision(Precision.INEXACT)
                            .allowHardware(false)
                            .crossfade(false)
                            .build(),
                    )
                    val bitmap = (result as? SuccessResult)?.image?.asDrawable(context.resources)?.getBitmapOrNull()
                    if (bitmap != null) {
                        val palette = Palette.from(bitmap).generate()
                        palette.getBestColor()?.let { vibrantColor ->
                            animeCover.vibrantCoverColor = vibrantColor
                            _revision.value += 1
                        }
                    }
                }
            }
        }
    }
}
