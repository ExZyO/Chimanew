// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Scale
import eu.kanade.presentation.manga.components.CommunityRatingBadge
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_ANIME
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_MANGA
import eu.kanade.tachiyomi.ui.home.chimanew.data.ArtworkWaterfallRepository
import eu.kanade.tachiyomi.ui.home.chimanew.data.CommunityRating
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.abs

@Immutable
data class SiblingEntryPreview(
    val id: Long,
    val title: String,
    val ogTitle: String? = null,
    val author: String? = null,
    val thumbnailUrl: String? = null,
    val bannerUrl: String? = null,
    val coverLastModified: Long = 0L,
    val mediaType: Int = MEDIA_TYPE_MANGA,
)

/**
 * Lightweight ordered sibling-entry list captured when opening Details from Home or Library.
 * Enables OmniTrack-style bilateral full-screen sliding between entries with live preloaded sibling previews.
 */
object ChimanewDetailsNavigationContext {
    @Volatile
    private var mangaEntries: List<SiblingEntryPreview> = emptyList()

    @Volatile
    private var animeEntries: List<SiblingEntryPreview> = emptyList()

    fun setMangaEntries(entries: List<SiblingEntryPreview>) {
        mangaEntries = entries.distinctBy { it.id }
    }

    fun setAnimeEntries(entries: List<SiblingEntryPreview>) {
        animeEntries = entries.distinctBy { it.id }
    }

    fun setMangaList(ids: List<Long>) {
        mangaEntries = ids.distinct().map { SiblingEntryPreview(id = it, title = "", mediaType = MEDIA_TYPE_MANGA) }
    }

    fun setAnimeList(ids: List<Long>) {
        animeEntries = ids.distinct().map { SiblingEntryPreview(id = it, title = "", mediaType = MEDIA_TYPE_ANIME) }
    }

    fun adjacentMangaEntries(currentId: Long): Pair<SiblingEntryPreview?, SiblingEntryPreview?> {
        val list = mangaEntries
        val idx = list.indexOfFirst { it.id == currentId }
        if (idx < 0 || list.size <= 1) return null to null
        return list.getOrNull(idx - 1) to list.getOrNull(idx + 1)
    }

    fun adjacentAnimeEntries(currentId: Long): Pair<SiblingEntryPreview?, SiblingEntryPreview?> {
        val list = animeEntries
        val idx = list.indexOfFirst { it.id == currentId }
        if (idx < 0 || list.size <= 1) return null to null
        return list.getOrNull(idx - 1) to list.getOrNull(idx + 1)
    }

    fun getMangaEntry(id: Long): SiblingEntryPreview? = mangaEntries.firstOrNull { it.id == id }

    fun getAnimeEntry(id: Long): SiblingEntryPreview? = animeEntries.firstOrNull { it.id == id }

    fun preloadWindowManga(currentId: Long): List<SiblingEntryPreview> {
        val list = mangaEntries
        val idx = list.indexOfFirst { it.id == currentId }
        if (idx < 0 || list.size <= 1) return emptyList()
        return listOfNotNull(
            list.getOrNull(idx - 1),
            list.getOrNull(idx + 1),
            list.getOrNull(idx - 2),
            list.getOrNull(idx + 2),
        )
    }

    fun preloadWindowAnime(currentId: Long): List<SiblingEntryPreview> {
        val list = animeEntries
        val idx = list.indexOfFirst { it.id == currentId }
        if (idx < 0 || list.size <= 1) return emptyList()
        return listOfNotNull(
            list.getOrNull(idx - 1),
            list.getOrNull(idx + 1),
            list.getOrNull(idx - 2),
            list.getOrNull(idx + 2),
        )
    }

    fun adjacentManga(currentId: Long): Pair<Long?, Long?> {
        val (prev, next) = adjacentMangaEntries(currentId)
        return prev?.id to next?.id
    }

    fun adjacentAnime(currentId: Long): Pair<Long?, Long?> {
        val (prev, next) = adjacentAnimeEntries(currentId)
        return prev?.id to next?.id
    }
}

private data class ResolvedSiblingArt(
    val bannerModel: Any?,
    val coverModel: Any?,
    val backdropModel: Any?,
    val backdropKey: String?,
    val title: String,
    val author: String?,
    val status: Long,
    val sourceName: String?,
    val favorite: Boolean,
    val trackingCount: Int,
    val description: String?,
    val genres: List<String>,
    val countLabel: String?,
    val previewItems: List<Pair<String, String?>>,
    val communityRatings: List<CommunityRating>,
)

private fun resolveSiblingArt(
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
            (lookupTitle.isBlank() || ArtworkWaterfallRepository.isCustomBannerValidForEntry(it, lookupTitle))
    }

    // Match MangaInfoBox / AnimeInfoHeader cover resolution 1:1 (respecting local custom covers!)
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

    val countLabel = when {
        preloadedManga != null -> {
            val count = preloadedManga.chapters.size
            if (count == 1) "1 chapter" else "$count chapters"
        }
        preloadedAnime != null -> {
            val count = preloadedAnime.episodes.size
            if (count == 1) "1 episode" else "$count episodes"
        }
        else -> null
    }

    val previewItems: List<Pair<String, String?>> = when {
        preloadedManga != null -> {
            val sorted = if (preloadedManga.manga.sortDescending()) {
                preloadedManga.chapters.sortedByDescending { it.sourceOrder }
            } else {
                preloadedManga.chapters.sortedBy { it.sourceOrder }
            }
            sorted.take(5).map { ch ->
                ch.name to ch.scanlator?.takeIf { it.isNotBlank() }
            }
        }
        preloadedAnime != null -> {
            val sorted = if (preloadedAnime.anime.sortDescending()) {
                preloadedAnime.episodes.sortedByDescending { it.sourceOrder }
            } else {
                preloadedAnime.episodes.sortedBy { it.sourceOrder }
            }
            sorted.take(5).map { ep ->
                ep.name to ep.scanlator?.takeIf { it.isNotBlank() }
            }
        }
        else -> emptyList()
    }

    return ResolvedSiblingArt(
        bannerModel = effectiveBannerModel,
        coverModel = effectiveCoverModel,
        backdropModel = backdropModel,
        backdropKey = backdropKey,
        title = resolvedTitle,
        author = preloadedManga?.manga?.author ?: preloadedAnime?.anime?.author ?: entry.author,
        status = preloadedManga?.manga?.status ?: preloadedAnime?.anime?.status ?: 0L,
        sourceName = preloadedManga?.source?.name ?: preloadedAnime?.source?.name,
        favorite = preloadedManga?.manga?.favorite ?: preloadedAnime?.anime?.favorite ?: false,
        trackingCount = preloadedManga?.trackingCount ?: preloadedAnime?.trackingCount ?: 0,
        description = preloadedManga?.manga?.description ?: preloadedAnime?.anime?.description,
        genres = preloadedManga?.manga?.genre.orEmpty().ifEmpty { preloadedAnime?.anime?.genre.orEmpty() },
        countLabel = countLabel,
        previewItems = previewItems,
        communityRatings = preloadedManga?.communityRatings?.takeIf { it.isNotEmpty() }
            ?: preloadedAnime?.communityRatings?.takeIf { it.isNotEmpty() }
            ?: cached?.ratings.orEmpty(),
    )
}

/**
 * OmniTrack-style full-screen bilateral swipe container for Details pages.
 * - Preloads full adjacent sibling metadata, chapters/episodes, exact covers, banners, and blurred backdrops
 *   into [ChimanewDetailsPreloadCache] so dragging & releasing hands off seamlessly with zero flash or skeleton bars.
 * - Slides the entire current Details screen 1:1 with the finger (zero pills).
 * - When chapter/episode swipe actions are enabled ([fullScreenGestureEnabled] == false), horizontal drags
 *   are ONLY intercepted above [safeHeaderBottomPxProvider] so chapter/episode row swipes remain untouched.
 */
@Composable
fun DetailsBilateralSwipeContainer(
    currentEntryId: Long,
    previousEntry: SiblingEntryPreview?,
    nextEntry: SiblingEntryPreview?,
    fullScreenGestureEnabled: Boolean,
    safeHeaderBottomPxProvider: () -> Float,
    onNavigatePrevious: () -> Unit,
    onNavigateNext: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (previousEntry == null && nextEntry == null) {
        Box(modifier = modifier.fillMaxSize()) {
            content()
        }
        return
    }

    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val chimanewPreferences = remember { Injekt.get<ChimanewPreferences>() }
    val waterfallRepo = remember { Injekt.get<ArtworkWaterfallRepository>() }
    val backgroundMode by chimanewPreferences.detailsBackgroundMode().collectAsState()
    val useAnilistArtwork by chimanewPreferences.useAnilistArtworkInDetails().collectAsState()
    val detailsPageLayout by chimanewPreferences.detailsPageLayout().collectAsState()
    val detailsBackdropArtwork by chimanewPreferences.detailsBackdropArtwork().collectAsState()
    val detailsAllowCoverFallback by chimanewPreferences.detailsAllowCoverFallback().collectAsState()
    val showRatingsInDetails by chimanewPreferences.showRatingsInDetails().collectAsState()
    val showCommunityRatings by chimanewPreferences.showCommunityRatings().collectAsState()
    val communityRatingFormat by chimanewPreferences.communityRatingFormat().collectAsState()

    val preloadRevision by ChimanewDetailsPreloadCache.revision.collectFlowAsState()

    // Full background preloading of immediate + 2-hop neighbors so even rapid back-to-back swipes
    // already have SQLite metadata, chapters, custom covers, repositioned banners, and backdrops in RAM.
    LaunchedEffect(currentEntryId, previousEntry?.id, nextEntry?.id, backgroundMode) {
        val isAnime = (previousEntry ?: nextEntry)?.mediaType == MEDIA_TYPE_ANIME
        val window = if (isAnime) {
            ChimanewDetailsNavigationContext.preloadWindowAnime(currentEntryId)
        } else {
            ChimanewDetailsNavigationContext.preloadWindowManga(currentEntryId)
        }.ifEmpty { listOfNotNull(previousEntry, nextEntry) }

        window.forEach { target ->
            launch {
                if (target.mediaType == MEDIA_TYPE_ANIME) {
                    ChimanewDetailsPreloadCache.preloadAnime(context, target.id)
                } else {
                    ChimanewDetailsPreloadCache.preloadManga(context, target.id)
                }
            }
        }
    }

    val prevArt = remember(
        previousEntry,
        preloadRevision,
        backgroundMode,
        useAnilistArtwork,
        detailsPageLayout,
        detailsBackdropArtwork,
        detailsAllowCoverFallback,
    ) {
        previousEntry?.let {
            resolveSiblingArt(it, chimanewPreferences, waterfallRepo, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback)
        }
    }
    val nextArt = remember(
        nextEntry,
        preloadRevision,
        backgroundMode,
        useAnilistArtwork,
        detailsPageLayout,
        detailsBackdropArtwork,
        detailsAllowCoverFallback,
    ) {
        nextEntry?.let {
            resolveSiblingArt(it, chimanewPreferences, waterfallRepo, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback)
        }
    }

    // Immediate fallback image warm-up even before SQLite preload completes
    LaunchedEffect(prevArt?.backdropModel, prevArt?.bannerModel, prevArt?.coverModel, nextArt?.backdropModel, nextArt?.bannerModel, nextArt?.coverModel, backgroundMode) {
        val loader = SingletonImageLoader.get(context)
        val (bannerW, bannerH) = computeHeroBannerBoundsPx(context, 380)

        fun warmSiblingImages(art: ResolvedSiblingArt?) {
            if (art == null) return
            art.bannerModel?.let { model ->
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(model)
                        .size(bannerW, bannerH)
                        .scale(Scale.FILL)
                        .precision(Precision.INEXACT)
                        .allowHardware(true)
                        .crossfade(false)
                        .build(),
                )
            }
            art.coverModel?.let { model ->
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(model)
                        .allowHardware(true)
                        .crossfade(false)
                        .build(),
                )
            }
        }

        warmSiblingImages(prevArt)
        warmSiblingImages(nextArt)

        if (backgroundMode == 0) {
            prevArt?.backdropModel?.let { model ->
                prefetchArtworkBackdrop(context, model, prevArt.backdropKey)
            }
            nextArt?.backdropModel?.let { model ->
                prefetchArtworkBackdrop(context, model, nextArt.backdropKey)
            }
        }
    }

    val animatableOffsetX = remember(currentEntryId) { Animatable(0f) }
    val activeSwipeJobHolder = remember(currentEntryId) { arrayOfNulls<Job>(1) }

    val latestHasPrev by rememberUpdatedState(previousEntry != null)
    val latestHasNext by rememberUpdatedState(nextEntry != null)
    val latestFullScreenEnabled by rememberUpdatedState(fullScreenGestureEnabled)
    val latestSafeHeaderBottomPx by rememberUpdatedState(safeHeaderBottomPxProvider)
    val latestOnPrev by rememberUpdatedState(onNavigatePrevious)
    val latestOnNext by rememberUpdatedState(onNavigateNext)

    val horizontalFlickPx = remember(density) { with(density) { 340.dp.toPx() } }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val screenWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)

        val showPrevPreview by remember(currentEntryId) {
            derivedStateOf { animatableOffsetX.value > 0.5f }
        }
        val showNextPreview by remember(currentEntryId) {
            derivedStateOf { animatableOffsetX.value < -0.5f }
        }

        val effectiveRatingFormat = if (showCommunityRatings && showRatingsInDetails) communityRatingFormat else -1

        // 1. PREVIOUS SIBLING PREVIEW (slides smoothly in from the left)
        if (previousEntry != null && prevArt != null && showPrevPreview) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val ox = animatableOffsetX.value
                        val progress = (abs(ox) / screenWidthPx).coerceIn(0f, 1f)
                        val incomingScale = 0.96f + 0.04f * progress
                        translationX = ox - screenWidthPx
                        scaleX = incomingScale
                        scaleY = incomingScale
                    },
            ) {
                SiblingDetailPreviewCard(
                    entry = previousEntry,
                    art = prevArt,
                    backgroundMode = backgroundMode,
                    communityRatingFormat = effectiveRatingFormat,
                )
            }
        }

        // 2. NEXT SIBLING PREVIEW (slides smoothly in from the right)
        if (nextEntry != null && nextArt != null && showNextPreview) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val ox = animatableOffsetX.value
                        val progress = (abs(ox) / screenWidthPx).coerceIn(0f, 1f)
                        val incomingScale = 0.96f + 0.04f * progress
                        translationX = ox + screenWidthPx
                        scaleX = incomingScale
                        scaleY = incomingScale
                    },
            ) {
                SiblingDetailPreviewCard(
                    entry = nextEntry,
                    art = nextArt,
                    backgroundMode = backgroundMode,
                    communityRatingFormat = effectiveRatingFormat,
                )
            }
        }

        // 3. STATIONARY OUTER GESTURE LAYER (BEFORE graphicsLayer -> zero coordinate feedback loop!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(currentEntryId, screenWidthPx) {
                    val velocityTracker = VelocityTracker()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!latestFullScreenEnabled) {
                            val headerLimitY = latestSafeHeaderBottomPx()
                            if (down.position.y >= headerLimitY) {
                                return@awaitEachGesture
                            }
                        }

                        var rawDragX = 0f
                        val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                            val canDrag = (over > 0f && latestHasPrev) || (over < 0f && latestHasNext)
                            if (canDrag) {
                                activeSwipeJobHolder[0]?.cancel()
                                activeSwipeJobHolder[0] = null
                                velocityTracker.resetTracking()
                                rawDragX = over
                                velocityTracker.addPosition(change.uptimeMillis, Offset(rawDragX, 0f))
                                change.consume()
                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    animatableOffsetX.snapTo(animatableOffsetX.value + over)
                                }
                            }
                        }

                        if (dragStart == null) return@awaitEachGesture

                        val completed = horizontalDrag(dragStart.id) { change ->
                            val delta = change.positionChange().x
                            if (delta != 0f) {
                                rawDragX += delta
                                velocityTracker.addPosition(change.uptimeMillis, Offset(rawDragX, 0f))
                                val proposed = animatableOffsetX.value + delta
                                val damped = when {
                                    proposed > 0f && !latestHasPrev -> delta * 0.24f
                                    proposed < 0f && !latestHasNext -> delta * 0.24f
                                    else -> delta
                                }
                                change.consume()
                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    animatableOffsetX.snapTo(animatableOffsetX.value + damped)
                                }
                            }
                        }

                        val currentX = animatableOffsetX.value
                        val vx = if (completed) velocityTracker.calculateVelocity().x else 0f
                        val projectedX = currentX + vx * 0.14f
                        val distThreshold = screenWidthPx * 0.16f
                        val projThreshold = screenWidthPx * 0.23f

                        when {
                            completed && latestHasPrev && (currentX > distThreshold || (currentX > 24f && vx > horizontalFlickPx) || projectedX > projThreshold) -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activeSwipeJobHolder[0] = scope.launch {
                                    animatableOffsetX.animateTo(
                                        targetValue = screenWidthPx,
                                        animationSpec = tween(
                                            durationMillis = 175,
                                            easing = FastOutSlowInEasing,
                                        ),
                                    )
                                    latestOnPrev()
                                }
                            }
                            completed && latestHasNext && (currentX < -distThreshold || (currentX < -24f && vx < -horizontalFlickPx) || projectedX < -projThreshold) -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activeSwipeJobHolder[0] = scope.launch {
                                    animatableOffsetX.animateTo(
                                        targetValue = -screenWidthPx,
                                        animationSpec = tween(
                                            durationMillis = 175,
                                            easing = FastOutSlowInEasing,
                                        ),
                                    )
                                    latestOnNext()
                                }
                            }
                            else -> {
                                activeSwipeJobHolder[0] = scope.launch {
                                    animatableOffsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                        initialVelocity = vx,
                                    )
                                }
                            }
                        }
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = animatableOffsetX.value
                    },
            ) {
                content()
            }
        }
    }
}

/**
 * Seamless zero-flash fallback host shown only if a Details screen is opened before preload finishes.
 */
@Composable
fun SiblingDetailPreviewHost(
    entry: SiblingEntryPreview,
) {
    val chimanewPreferences = remember { Injekt.get<ChimanewPreferences>() }
    val waterfallRepo = remember { Injekt.get<ArtworkWaterfallRepository>() }
    val backgroundMode by chimanewPreferences.detailsBackgroundMode().collectAsState()
    val useAnilistArtwork by chimanewPreferences.useAnilistArtworkInDetails().collectAsState()
    val detailsPageLayout by chimanewPreferences.detailsPageLayout().collectAsState()
    val detailsBackdropArtwork by chimanewPreferences.detailsBackdropArtwork().collectAsState()
    val detailsAllowCoverFallback by chimanewPreferences.detailsAllowCoverFallback().collectAsState()
    val showRatingsInDetails by chimanewPreferences.showRatingsInDetails().collectAsState()
    val showCommunityRatings by chimanewPreferences.showCommunityRatings().collectAsState()
    val communityRatingFormat by chimanewPreferences.communityRatingFormat().collectAsState()
    val preloadRevision by ChimanewDetailsPreloadCache.revision.collectFlowAsState()

    val art = remember(
        entry,
        preloadRevision,
        backgroundMode,
        useAnilistArtwork,
        detailsPageLayout,
        detailsBackdropArtwork,
        detailsAllowCoverFallback,
    ) {
        resolveSiblingArt(entry, chimanewPreferences, waterfallRepo, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback)
    }

    SiblingDetailPreviewCard(
        entry = entry,
        art = art,
        backgroundMode = backgroundMode,
        communityRatingFormat = if (showCommunityRatings && showRatingsInDetails) communityRatingFormat else -1,
    )
}

@Composable
private fun SiblingDetailPreviewCard(
    entry: SiblingEntryPreview,
    art: ResolvedSiblingArt,
    backgroundMode: Int,
    communityRatingFormat: Int,
) {
    val context = LocalContext.current
    val backgroundColor = MaterialTheme.colorScheme.background
    val isTransparentCanvas = backgroundMode == 0 || backgroundMode == 1

    Box(modifier = Modifier.fillMaxSize()) {
        when (backgroundMode) {
            0 -> {
                val blurred = rememberArtworkBackdrop(
                    model = art.backdropModel,
                    cacheKey = art.backdropKey,
                    enabled = true,
                )
                ArtworkBackdrop(image = blurred)
            }
            1 -> {
                CoverGlowBox(
                    model = art.coverModel ?: art.backdropModel,
                    cacheKey = art.backdropKey,
                    modifier = Modifier.fillMaxSize(),
                ) {}
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(backgroundColor),
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            if (art.bannerModel != null) {
                val chimanewPreferences = remember { Injekt.get<ChimanewPreferences>() }
                val heroSmartFraming by chimanewPreferences.heroSmartFraming().collectAsState()
                val heroBannerBlurLevel by chimanewPreferences.heroBannerBlurLevel().collectAsState()
                val bannerFocalX by remember(entry.id, entry.mediaType) {
                    if (entry.mediaType == MEDIA_TYPE_ANIME) {
                        chimanewPreferences.animeBannerFocalX(entry.id)
                    } else {
                        chimanewPreferences.mangaBannerFocalX(entry.id)
                    }
                }.collectAsState()
                val bannerFocalY by remember(entry.id, entry.mediaType) {
                    if (entry.mediaType == MEDIA_TYPE_ANIME) {
                        chimanewPreferences.animeBannerFocalY(entry.id)
                    } else {
                        chimanewPreferences.mangaBannerFocalY(entry.id)
                    }
                }.collectAsState()
                val bannerZoom by remember(entry.id, entry.mediaType) {
                    if (entry.mediaType == MEDIA_TYPE_ANIME) {
                        chimanewPreferences.animeBannerZoom(entry.id)
                    } else {
                        chimanewPreferences.mangaBannerZoom(entry.id)
                    }
                }.collectAsState()
                val hasManualFraming = hasManualBannerFraming(bannerFocalX, bannerFocalY, bannerZoom)
                val smartFocus = rememberBackdropFocusState(
                    cacheKey = art.bannerModel as? String,
                    enabled = heroSmartFraming && !hasManualFraming,
                )
                val bannerAlignment = if (hasManualFraming) {
                    manualBannerAlignment(bannerFocalX, bannerFocalY)
                } else if (heroSmartFraming) {
                    smartFocus.focusedAlignment(Alignment.Center)
                } else {
                    Alignment.Center
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp)
                        .clipToBounds(),
                ) {
                    val (bannerW, bannerH) = remember(context) { computeHeroBannerBoundsPx(context, 380) }
                    val boundedBannerReq = rememberBoundedArtworkRequest(
                        model = art.bannerModel,
                        widthPx = bannerW,
                        heightPx = bannerH,
                        scale = Scale.FILL,
                        allowHardware = true,
                        crossfade = false,
                    )
                    AsyncImage(
                        model = boundedBannerReq ?: art.bannerModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = bannerAlignment,
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .then(
                                if (hasManualFraming) {
                                    Modifier.applyBannerFramingZoom(bannerFocalX, bannerFocalY, bannerZoom)
                                } else {
                                    Modifier
                                },
                            )
                            .then(
                                if (heroBannerBlurLevel > 0) {
                                    Modifier.blur((heroBannerBlurLevel * 4).dp)
                                } else {
                                    Modifier
                                },
                            )
                            .let { if (isTransparentCanvas) it.featherArtwork(startYRatio = 0.50f) else it }
                            .alpha(0.92f),
                    )
                    if (!isTransparentCanvas) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, backgroundColor.copy(alpha = 0.72f), backgroundColor),
                                    startY = size.height * 0.40f,
                                    endY = size.height,
                                ),
                            )
                        }
                    }
                }

                val coverShape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val overlapPx = 50.dp.roundToPx().coerceAtMost(placeable.height / 2)
                            layout(placeable.width, (placeable.height - overlapPx).coerceAtLeast(0)) {
                                placeable.place(0, -overlapPx)
                            }
                        }
                        .padding(start = 20.dp, end = 20.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(art.coverModel)
                            .crossfade(false)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(120.dp)
                            .aspectRatio(2f / 3f)
                            .shadow(18.dp, coverShape)
                            .clip(coverShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (art.title.isNotBlank()) {
                            Text(
                                text = art.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!art.author.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = art.author,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (communityRatingFormat >= 0 && art.communityRatings.isNotEmpty()) {
                            CommunityRatingBadge(
                                ratings = art.communityRatings,
                                format = communityRatingFormat,
                            )
                        }
                        if (!art.sourceName.isNullOrBlank()) {
                            SiblingStatusSourceLine(
                                status = art.status,
                                sourceName = art.sourceName,
                                isAnime = entry.mediaType == MEDIA_TYPE_ANIME,
                            )
                        }
                    }
                }
            } else {
                // Solo cover centered preview when sibling has no banner
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 72.dp, start = 24.dp, end = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val coverShape = RoundedCornerShape(14.dp)
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(art.coverModel)
                            .crossfade(false)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(172.dp)
                            .aspectRatio(2f / 3f)
                            .shadow(22.dp, coverShape)
                            .clip(coverShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    if (art.title.isNotBlank()) {
                        Text(
                            text = art.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!art.author.isNullOrBlank()) {
                        Text(
                            text = art.author,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (communityRatingFormat >= 0 && art.communityRatings.isNotEmpty()) {
                        CommunityRatingBadge(
                            ratings = art.communityRatings,
                            format = communityRatingFormat,
                        )
                    }
                    if (!art.sourceName.isNullOrBlank()) {
                        SiblingStatusSourceLine(
                            status = art.status,
                            sourceName = art.sourceName,
                            isAnime = entry.mediaType == MEDIA_TYPE_ANIME,
                        )
                    }
                }
            }

            // Real preloaded Action Row + Description + Genre Tags + Chapter Count (zero ugly skeleton bars!)
            val primaryColor = MaterialTheme.colorScheme.primary
            val mutedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SiblingPreviewActionIcon(
                    label = if (art.favorite) "In library" else "Add to library",
                    icon = if (art.favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    tint = if (art.favorite) primaryColor else mutedColor,
                )
                SiblingPreviewActionIcon(
                    label = "Interval",
                    icon = Icons.Filled.HourglassEmpty,
                    tint = mutedColor,
                )
                SiblingPreviewActionIcon(
                    label = if (art.trackingCount > 0) "${art.trackingCount} trackers" else "Tracking",
                    icon = if (art.trackingCount > 0) Icons.Outlined.Done else Icons.Outlined.Sync,
                    tint = if (art.trackingCount > 0) primaryColor else mutedColor,
                )
                SiblingPreviewActionIcon(
                    label = "WebView",
                    icon = Icons.Outlined.Public,
                    tint = primaryColor,
                )
            }

            if (!art.description.isNullOrBlank()) {
                Text(
                    text = art.description.trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .let { if (isTransparentCanvas) it.featherCollapsedDescription(fadeRatio = 0.45f) else it },
                )
            }

            if (art.genres.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    art.genres.take(4).forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "See Recommendations",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            if (!art.countLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = art.countLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            // Render actual preloaded chapter/episode rows so nothing pops in after swipe release
            art.previewItems.forEach { (itemName, scanlator) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = itemName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!scanlator.isNullOrBlank()) {
                            Text(
                                text = scanlator,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Outlined.DownloadForOffline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SiblingStatusSourceLine(
    status: Long,
    sourceName: String,
    isAnime: Boolean,
) {
    val (icon, label) = if (isAnime) {
        when (status) {
            SAnime.ONGOING.toLong() -> Icons.Outlined.Schedule to "Ongoing"
            SAnime.COMPLETED.toLong() -> Icons.Outlined.DoneAll to "Completed"
            SAnime.LICENSED.toLong() -> Icons.Outlined.AttachMoney to "Licensed"
            SAnime.PUBLISHING_FINISHED.toLong() -> Icons.Outlined.Done to "Finished"
            SAnime.CANCELLED.toLong() -> Icons.Outlined.Close to "Cancelled"
            SAnime.ON_HIATUS.toLong() -> Icons.Outlined.Pause to "On hiatus"
            else -> Icons.Outlined.Block to "Unknown"
        }
    } else {
        when (status) {
            SManga.ONGOING.toLong() -> Icons.Outlined.Schedule to "Ongoing"
            SManga.COMPLETED.toLong() -> Icons.Outlined.DoneAll to "Completed"
            SManga.LICENSED.toLong() -> Icons.Outlined.AttachMoney to "Licensed"
            SManga.PUBLISHING_FINISHED.toLong() -> Icons.Outlined.Done to "Finished"
            SManga.CANCELLED.toLong() -> Icons.Outlined.Close to "Cancelled"
            SManga.ON_HIATUS.toLong() -> Icons.Outlined.Pause to "On hiatus"
            else -> Icons.Outlined.Block to "Unknown"
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.alpha(0.78f),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = "$label • $sourceName",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SiblingPreviewActionIcon(
    label: String,
    icon: ImageVector,
    tint: Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
