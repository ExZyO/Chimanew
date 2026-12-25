// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Scale
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_ANIME
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_MANGA
import eu.kanade.tachiyomi.ui.home.chimanew.data.ArtworkWaterfallRepository
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
 * Enables OmniTrack-style bilateral full-screen sliding between entries with live sibling previews.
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
    val bannerUrl: String?,
    val coverUrl: String?,
    val backdropModel: Any?,
    val backdropKey: String?,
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
    val lookupTitle = entry.ogTitle?.takeIf { it.isNotBlank() } ?: entry.title
    val cached = if (lookupTitle.isNotBlank()) {
        waterfallRepo.getCached(
            title = lookupTitle,
            defaultCoverUrl = entry.thumbnailUrl,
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

    val effectiveCover = if (useAnilistArtwork && !cached?.posterUrl.isNullOrBlank()) {
        cached!!.posterUrl!!
    } else {
        entry.thumbnailUrl
    }

    val effectiveBanner = when {
        isBannerDisabled -> null
        customBanner.equals("COVER", ignoreCase = true) -> effectiveCover
        validCustomBanner != null -> validCustomBanner
        !entry.bannerUrl.isNullOrBlank() -> entry.bannerUrl
        useAnilistArtwork && !cached?.bannerUrl.isNullOrBlank() -> cached!!.bannerUrl!!
        detailsAllowCoverFallback -> effectiveCover
        else -> null
    }

    val backdropModel: Any? = effectiveBanner ?: effectiveCover
    val backdropKey = (backdropModel as? String) ?: "sibling_${entry.mediaType}_${entry.id}_${entry.coverLastModified}"
    return ResolvedSiblingArt(
        bannerUrl = effectiveBanner,
        coverUrl = effectiveCover,
        backdropModel = backdropModel,
        backdropKey = backdropKey,
    )
}

/**
 * OmniTrack-style full-screen bilateral swipe container for Details pages.
 * - Slides the entire current Details screen 1:1 with the finger (zero pills!).
 * - Simultaneously slides the live adjacent sibling preview in from left or right with subtle depth scaling.
 * - When chapter/episode swipe actions are enabled ([fullScreenGestureEnabled] == false), horizontal drags
 *   are ONLY intercepted above [safeHeaderBottomPxProvider] (banner, cover, title, action row, description)
 *   so chapter/episode row swipes remain 100% untouched and can never be triggered accidentally.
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

    val prevArt = remember(previousEntry, backgroundMode, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback) {
        previousEntry?.let {
            resolveSiblingArt(it, chimanewPreferences, waterfallRepo, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback)
        }
    }
    val nextArt = remember(nextEntry, backgroundMode, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback) {
        nextEntry?.let {
            resolveSiblingArt(it, chimanewPreferences, waterfallRepo, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback)
        }
    }

    // Pre-warm blurred sibling backdrops AND Coil RAM cache (wide banners + covers)
    // so dragging and committing onto an adjacent sibling renders on Frame 0 with zero flash or late pop-in.
    LaunchedEffect(prevArt?.backdropModel, prevArt?.bannerUrl, prevArt?.coverUrl, nextArt?.backdropModel, nextArt?.bannerUrl, nextArt?.coverUrl, backgroundMode) {
        val loader = SingletonImageLoader.get(context)
        val (bannerW, bannerH) = computeHeroBannerBoundsPx(context, 380)

        fun warmSiblingImages(art: ResolvedSiblingArt?) {
            if (art == null) return
            art.bannerUrl?.takeIf { it.isNotBlank() }?.let { url ->
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(bannerW, bannerH)
                        .scale(Scale.FILL)
                        .precision(Precision.INEXACT)
                        .allowHardware(true)
                        .crossfade(false)
                        .build(),
                )
            }
            art.coverUrl?.takeIf { it.isNotBlank() }?.let { url ->
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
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
                                // Touch started inside the chapter/episode list: yield 100% to chapter swipe actions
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
 * Seamless zero-flash placeholder shown while MangaScreenModel / AnimeScreenModel loads from SQLite
 * right after a bilateral sibling swipe or direct launch from Home/Library.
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

    val art = remember(entry, backgroundMode, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback) {
        resolveSiblingArt(entry, chimanewPreferences, waterfallRepo, useAnilistArtwork, detailsPageLayout, detailsBackdropArtwork, detailsAllowCoverFallback)
    }

    SiblingDetailPreviewCard(
        entry = entry,
        art = art,
        backgroundMode = backgroundMode,
    )
}

@Composable
private fun SiblingDetailPreviewCard(
    entry: SiblingEntryPreview,
    art: ResolvedSiblingArt,
    backgroundMode: Int,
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
                    model = art.coverUrl ?: art.backdropModel,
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
            if (!art.bannerUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp)
                        .clipToBounds(),
                ) {
                    val (bannerW, bannerH) = remember(context) { computeHeroBannerBoundsPx(context, 380) }
                    val boundedBannerReq = rememberBoundedArtworkRequest(
                        model = art.bannerUrl,
                        widthPx = bannerW,
                        heightPx = bannerH,
                        scale = Scale.FILL,
                        allowHardware = true,
                        crossfade = false,
                    )
                    AsyncImage(
                        model = boundedBannerReq ?: art.bannerUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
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
                            .data(art.coverUrl)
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
                            .padding(bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (entry.title.isNotBlank()) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!entry.author.isNullOrBlank()) {
                            Text(
                                text = entry.author,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val coverShape = RoundedCornerShape(14.dp)
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(art.coverUrl)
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
                    if (entry.title.isNotBlank()) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!entry.author.isNullOrBlank()) {
                        Text(
                            text = entry.author,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Subtle placeholder lines below header so preview feels like a complete Details screen
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                )
                Spacer(modifier = Modifier.height(12.dp))
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
                    )
                }
            }
        }
    }
}
