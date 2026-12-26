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
            resolveSiblingArt(context, it, chimanewPreferences, waterfallRepo, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback)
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
            resolveSiblingArt(context, it, chimanewPreferences, waterfallRepo, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback)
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

