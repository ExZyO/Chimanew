// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.size.Scale
import eu.kanade.presentation.manga.components.CommunityRatingBadge
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_ANIME
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_NOVEL
import eu.kanade.tachiyomi.ui.home.chimanew.coverUrl
import eu.kanade.tachiyomi.ui.home.chimanew.vibrantColor
import eu.kanade.tachiyomi.ui.home.chimanew.HomeMangaItem
import eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.ChimanewDiagnostics
import eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.DiagnosticCategory
import eu.kanade.tachiyomi.ui.home.chimanew.data.CommunityRating
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object NuvioPaletteColorCache {
    private val cache = ConcurrentHashMap<String, Color>()
    operator fun get(key: String): Color? = cache[key]
    operator fun set(key: String, color: Color) { cache[key] = color }
    fun clear() { cache.clear() }
}

@Composable
fun NuvioHeroSection(
    items: List<HomeMangaItem>,
    modifier: Modifier = Modifier,
    heroStyle: Int = 0,
    heroArtworkSources: Set<String> = setOf("banner", "cover", "default"),
    listState: LazyListState? = null,
    pullStretchPx: () -> Float = { 0f },
    onItemClick: (HomeMangaItem) -> Unit,
    onResumeClick: (HomeMangaItem) -> Unit,
    onQuickStatusClick: (HomeMangaItem) -> Unit = {},
) {
    if (items.isEmpty()) return

    val preferences = remember { Injekt.get<ChimanewPreferences>() }
    val coverCache = remember { Injekt.get<CoverCache>() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current

    // Hoisted once above the pager so layers never re-collect preferences on every recomposition
    val heroRequireSelectedArtwork by preferences.heroRequireSelectedArtwork().collectPrefAsState()
    val heroStrictArtworkRequirements by preferences.heroStrictArtworkRequirements().collectPrefAsState()
    val heroArtworkPairing by preferences.heroArtworkPairing().collectPrefAsState()
    val heroHeightPreset by preferences.heroHeightPreset().collectPrefAsState()
    val heroBannerBlurLevel by preferences.heroBannerBlurLevel().collectPrefAsState()
    val heroAutoRotate by preferences.heroAutoRotate().collectPrefAsState()
    val heroAutoRotateSeconds by preferences.heroAutoRotateSeconds().collectPrefAsState()
    val heroSmartFraming by preferences.heroSmartFraming().collectPrefAsState()
    val heroShowUnreadBadge by preferences.heroShowUnreadBadges().collectPrefAsState()
    val showCommunityRatings by preferences.showCommunityRatings().collectPrefAsState()
    val communityRatingFormat by preferences.communityRatingFormat().collectPrefAsState()
    val showRatingsOnHero by preferences.showRatingsOnHero().collectPrefAsState()
    val heroDimBanner by preferences.heroDimBanner().collectPrefAsState()
    val heroAllowCroppedFallback by preferences.heroAllowCroppedFallback().collectPrefAsState()
    val ambientCanvasStyle by preferences.ambientCanvasStyle().collectPrefAsState()
    val heroMetadataLayout by preferences.heroMetadataLayout().collectPrefAsState()

    fun hasAuthenticBanner(item: HomeMangaItem): Boolean {
        if ("banner" !in heroArtworkSources) return false
        val banner = item.highResBannerUrl
        if (banner.isNullOrBlank()) return false
        val cover = item.highResCoverUrl ?: item.coverUrl
        if (!cover.isNullOrBlank() && banner.equals(cover, ignoreCase = true)) return false
        if (banner.contains("bookwalker", ignoreCase = true)) return false
        val defaultCover = item.coverUrl
        if (!defaultCover.isNullOrBlank() && banner.equals(defaultCover, ignoreCase = true)) return false
        return true
    }

    fun hasAuthenticCover(item: HomeMangaItem): Boolean {
        if (coverCache.hasCustomCover(item.mangaId)) return true
        val hasHighRes = !item.highResCoverUrl.isNullOrBlank() && "cover" in heroArtworkSources
        val hasDefault = !item.coverUrl.isNullOrBlank() && "default" in heroArtworkSources
        return hasHighRes || hasDefault
    }

    val displayItems = remember(
        items, heroStyle, heroRequireSelectedArtwork, heroStrictArtworkRequirements,
        heroArtworkSources, heroArtworkPairing,
    ) {
        val filtered = if (!heroRequireSelectedArtwork) {
            items
        } else {
            val enforceBanner = "banner" in heroStrictArtworkRequirements
            val enforceCover = "cover" in heroStrictArtworkRequirements

            items.filter { item ->
                val hasBanner = hasAuthenticBanner(item)
                val hasCover = hasAuthenticCover(item)
                val bannerPass = if (enforceBanner) hasBanner else true
                val coverPass = if (enforceCover && heroStyle != 1) hasCover else true

                val accepted = if (!enforceBanner && !enforceCover) {
                    hasBanner || hasCover
                } else {
                    bannerPass && coverPass
                }

                ChimanewDiagnostics.log(DiagnosticCategory.HERO, "StrictFilter") {
                    val status = if (accepted) "[ACCEPTED]" else "[REJECTED]"
                    val reason = when {
                        accepted -> "All requirements satisfied (hasBanner=$hasBanner, hasCover=$hasCover)"
                        !bannerPass && !coverPass -> "Missing BOTH authentic banner AND valid cover"
                        !bannerPass -> "Missing authentic wide banner (banner=${item.highResBannerUrl})"
                        !coverPass -> "Missing valid cover from active sources"
                        else -> "Filtered by strict layout constraints"
                    }
                    "$status '${item.title}' (id=${item.mangaId}) -> $reason"
                }

                accepted
            }
        }
        filtered.distinctBy { it.mangaId }
    }
    if (displayItems.isEmpty()) return

    // EaZy Nuvio+ / Chimanew: Virtual infinite loop in both directions
    val isLooping = displayItems.size > 1
    val virtualCount = if (isLooping) 100_000 else displayItems.size
    val startIndex = if (isLooping) {
        val middle = 50_000
        middle - (middle % displayItems.size)
    } else 0

    val heroListKey = remember(displayItems) { displayItems.map { it.mangaId } }
    val pagerState = rememberPagerState(
        initialPage = startIndex,
        pageCount = { virtualCount },
    )

    LaunchedEffect(heroListKey) {
        if (displayItems.isNotEmpty() && !pagerState.isScrollInProgress) {
            val currentMod = if (isLooping) pagerState.currentPage % displayItems.size else pagerState.currentPage
            val targetPage = if (isLooping) startIndex + currentMod else currentMod.coerceIn(0, displayItems.lastIndex)
            try {
                pagerState.scrollToPage(targetPage)
            } catch (_: Exception) {}
        }
    }

    val heroHeightDpInt = when (heroHeightPreset.uppercase()) {
        "COMPACT" -> 340
        "STANDARD" -> 412
        else -> 472
    }
    val bannerHeight = heroHeightDpInt.dp
    val (heroBannerW, heroBannerH) = remember(context, heroHeightDpInt) {
        computeHeroBannerBoundsPx(context, heroHeightDpInt)
    }

    val isHeroVisible by remember(listState) {
        derivedStateOf { listState == null || listState.firstVisibleItemIndex == 0 }
    }
    val heroScrollPx by remember(listState, heroHeightDpInt) {
        derivedStateOf {
            if (listState == null) {
                0f
            } else if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                with(density) { bannerHeight.toPx() }.coerceAtLeast(1400f)
            }
        }
    }

    var isDraggingHero by remember { mutableStateOf(false) }
    var lastHeroDragEndMs by remember { mutableLongStateOf(0L) }

    // Dynamic Ambient Palette Extraction via bounded LruCache + disk cache
    val currentSettledIndex = if (isLooping) pagerState.currentPage % displayItems.size else pagerState.currentPage.coerceIn(0, displayItems.lastIndex)
    val currentHeroItem = displayItems.getOrNull(currentSettledIndex)

    val activeBannerUrl = currentHeroItem?.let { item ->
        val hasBanner = hasAuthenticBanner(item)
        if (hasBanner && "banner" in heroArtworkSources) item.highResBannerUrl
        else item.highResCoverUrl ?: item.coverUrl
    }

    val fallbackAccent = currentHeroItem?.vibrantColor ?: MaterialTheme.colorScheme.primary
    val dynamicExtractedColor = rememberCoverDominantColor(
        model = activeBannerUrl,
        cacheKey = activeBannerUrl,
        fallbackColor = fallbackAccent,
    )

    val animatedAmbientColor by animateColorAsState(
        targetValue = dynamicExtractedColor,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "HeroAmbientColorAnimation",
    )

    // Visibility-gated auto-advance carousel (pauses off-screen and while dragging)
    LaunchedEffect(pagerState, displayItems.size, isLooping, heroAutoRotate, heroAutoRotateSeconds, isHeroVisible, isDraggingHero) {
        if (!isLooping || !heroAutoRotate || heroAutoRotateSeconds <= 0 || !isHeroVisible || isDraggingHero) return@LaunchedEffect
        while (isActive) {
            delay(heroAutoRotateSeconds * 1000L)
            if (!pagerState.isScrollInProgress && !isDraggingHero && isHeroVisible) {
                try {
                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                } catch (_: Exception) {}
            }
        }
    }

    // Prefetch next slide's banner & smart focus profile in background
    LaunchedEffect(currentSettledIndex, displayItems, heroBannerW, heroBannerH, heroSmartFraming) {
        if (displayItems.size <= 1) return@LaunchedEffect
        val nextItem = displayItems[(currentSettledIndex + 1) % displayItems.size]
        val nextBanner = if (hasAuthenticBanner(nextItem) && "banner" in heroArtworkSources) {
            nextItem.highResBannerUrl
        } else {
            nextItem.highResCoverUrl ?: nextItem.coverUrl
        }
        if (!nextBanner.isNullOrBlank()) {
            context.imageLoader.enqueue(
                buildBoundedArtworkRequest(
                    context = context,
                    model = nextBanner,
                    widthPx = heroBannerW,
                    heightPx = heroBannerH,
                    scale = Scale.FILL,
                    allowHardware = true,
                    crossfade = false,
                ),
            )
            if (heroSmartFraming) {
                launch(Dispatchers.IO) {
                    prefetchBackdropFocus(context, nextBanner, nextBanner)
                }
            }
        }
    }

    val userBannerBlurDp = when (heroBannerBlurLevel) {
        1 -> 6.dp
        2 -> 14.dp
        3 -> 24.dp
        else -> 0.dp
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .heroStretchHeight(bannerHeight, pullStretchPx)
            .clipToBounds()
            .background(
                Brush.verticalGradient(
                    0.0f to animatedAmbientColor.copy(alpha = 0.45f),
                    0.65f to MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                    1.0f to MaterialTheme.colorScheme.background,
                ),
            )
            .homeHeroPagerGesture(
                pagerState = pagerState,
                itemCount = displayItems.size,
                coroutineScope = scope,
                onDragStateChanged = { dragging ->
                    isDraggingHero = dragging
                    if (!dragging) {
                        lastHeroDragEndMs = System.currentTimeMillis()
                    }
                },
            ),
    ) {
        val heroWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heroHeightPx = with(density) { bannerHeight.toPx() }.coerceAtLeast(1f)
        val visibleLayers = heroVisibleLayers(pagerState, displayItems.size)
        val activeLayerItem = displayItems.getOrNull(visibleLayers.lastOrNull()?.itemIndex ?: currentSettledIndex)
        val surfaceColor = MaterialTheme.colorScheme.background

        // Lightweight layout-only pager keeping PagerState measured while custom crossfade renders layers
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            beyondViewportPageCount = 0,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.01f },
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }

        // Stacked Crossfade Layers with pull-to-stretch zoom & scroll motion
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    enabled = activeLayerItem != null,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    if (isDraggingHero || System.currentTimeMillis() - lastHeroDragEndMs <= 260L) {
                        return@clickable
                    }
                    activeLayerItem?.let(onItemClick)
                },
        ) {
            visibleLayers.forEach { layer ->
                val item = displayItems.getOrNull(layer.itemIndex) ?: return@forEach
                key("${layer.itemIndex}_${item.mangaId}") {
                    val accentColor = item.vibrantColor ?: MaterialTheme.colorScheme.primary

                    val posterImageModel: Any = when {
                        item.coverData is tachiyomi.domain.manga.model.MangaCover && coverCache.hasCustomCover(item.mangaId) -> item.coverData
                        "cover" in heroArtworkSources && !item.highResCoverUrl.isNullOrBlank() -> item.highResCoverUrl
                        "default" in heroArtworkSources -> item.coverData
                        else -> item.highResCoverUrl ?: item.coverData
                    }

                    val hasBanner = hasAuthenticBanner(item)
                    val enforceBanner = heroRequireSelectedArtwork && "banner" in heroStrictArtworkRequirements
                    val bannerImageModel: Any? = when {
                        hasBanner && "banner" in heroArtworkSources -> item.highResBannerUrl
                        enforceBanner -> null
                        heroArtworkPairing == 1 -> posterImageModel
                        else -> posterImageModel
                    }

                    val focalX by remember(item.mangaId, item.mediaType) {
                        when (item.mediaType) {
                            MEDIA_TYPE_ANIME -> preferences.animeBannerFocalX(item.mangaId)
                            MEDIA_TYPE_NOVEL -> preferences.novelBannerFocalX(item.mangaId)
                            else -> preferences.mangaBannerFocalX(item.mangaId)
                        }
                    }.collectPrefAsState()
                    val focalY by remember(item.mangaId, item.mediaType) {
                        when (item.mediaType) {
                            MEDIA_TYPE_ANIME -> preferences.animeBannerFocalY(item.mangaId)
                            MEDIA_TYPE_NOVEL -> preferences.novelBannerFocalY(item.mangaId)
                            else -> preferences.mangaBannerFocalY(item.mangaId)
                        }
                    }.collectPrefAsState()
                    val bannerZoom by remember(item.mangaId, item.mediaType) {
                        when (item.mediaType) {
                            MEDIA_TYPE_ANIME -> preferences.animeBannerZoom(item.mangaId)
                            MEDIA_TYPE_NOVEL -> preferences.novelBannerZoom(item.mangaId)
                            else -> preferences.mangaBannerZoom(item.mangaId)
                        }
                    }.collectPrefAsState()

                    val useManualFraming = hasManualBannerFraming(focalX, focalY, bannerZoom)
                    val bannerKeyStr = bannerImageModel as? String
                    val focusState = rememberBackdropFocusState(
                        cacheKey = bannerKeyStr,
                        enabled = heroSmartFraming && !useManualFraming && hasBanner,
                    )
                    val resolvedBannerAlignment = if (useManualFraming) {
                        manualBannerAlignment(focalX, focalY)
                    } else {
                        focusState.focusedAlignment(Alignment.TopCenter)
                    }
                    val boundedBannerRequest = rememberBoundedArtworkRequest(
                        model = bannerImageModel,
                        widthPx = heroBannerW,
                        heightPx = heroBannerH,
                        scale = Scale.FILL,
                        allowHardware = true,
                        crossfade = false,
                    )

                    val bgLayerModifier = Modifier
                        .fillMaxSize()
                        .heroStretchZoom(pullStretchPx)
                        .graphicsLayer {
                            alpha = layer.visibility * heroScrollBackdropAlpha(heroScrollPx, heroHeightPx)
                            val overscan = heroBackgroundOverscan(layer.offset) * heroScrollBackdropScale(heroScrollPx)
                            scaleX = overscan
                            scaleY = overscan
                            translationX = -layer.offset * heroWidthPx * HERO_BACKGROUND_PARALLAX
                        }

                    val fgLayerModifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .graphicsLayer {
                            alpha = layer.visibility * heroScrollForegroundAlpha(heroScrollPx, heroHeightPx)
                            translationX = -layer.offset * heroWidthPx * HERO_CONTENT_PARALLAX
                        }

                    Box(modifier = Modifier.fillMaxSize()) {
                        when (heroStyle) {
                            0 -> {
                                // Style 0: Netflix / Nuvio Ambient Backdrop (Pre-blurred 128px backdrop + Sharp 2:3 Poster)
                                Box(modifier = bgLayerModifier) {
                                    if (bannerImageModel != null) {
                                        val heroBannerAlpha = if (heroDimBanner) 0.42f else 0.88f
                                        val preBlurred = rememberArtworkBackdrop(
                                            model = bannerImageModel,
                                            cacheKey = bannerKeyStr ?: "hero_${item.mangaId}",
                                            enabled = true,
                                        )
                                        if (preBlurred != null) {
                                            Image(
                                                bitmap = preBlurred,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                alignment = resolvedBannerAlignment,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .alpha(heroBannerAlpha),
                                            )
                                        } else {
                                            AsyncImage(
                                                model = boundedBannerRequest ?: bannerImageModel,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                alignment = resolvedBannerAlignment,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .blur(20.dp)
                                                    .alpha(heroBannerAlpha),
                                            )
                                        }
                                    } else {
                                        HeroFallbackBackgroundCanvas(
                                            posterModel = posterImageModel,
                                            ambientStyle = ambientCanvasStyle,
                                            accentColor = accentColor,
                                            dimBanner = heroDimBanner,
                                            allowCoverBlur = heroAllowCroppedFallback && !heroRequireSelectedArtwork,
                                        )
                                    }

                                    // Radial Accent Ambient Glow
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(
                                                        accentColor.copy(alpha = 0.35f),
                                                        Color.Transparent,
                                                    ),
                                                    radius = 800f,
                                                ),
                                            ),
                                    )
                                }

                                // Top Scrim
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(92.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Black.copy(alpha = 0.62f),
                                                    Color.Transparent,
                                                ),
                                            ),
                                        ),
                                )

                                // Bottom Vignette Fade
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Transparent,
                                                0.45f to Color.Transparent,
                                                0.82f to surfaceColor.copy(alpha = 0.86f),
                                                1.0f to surfaceColor,
                                            ),
                                        ),
                                )

                                // Foreground Content
                                Box(modifier = fgLayerModifier) {
                                    HeroAmbientForegroundContent(
                                        item = item,
                                        posterImageModel = posterImageModel,
                                        accentColor = accentColor,
                                        heroShowUnreadBadge = heroShowUnreadBadge,
                                        showRatingsOnHero = showRatingsOnHero && showCommunityRatings,
                                        communityRatingFormat = communityRatingFormat,
                                        heroMetadataLayout = heroMetadataLayout,
                                        onResumeClick = onResumeClick,
                                        onQuickStatusClick = onQuickStatusClick,
                                    )
                                }
                            }

                            2 -> {
                                // Style 2: Crisp Widescreen Banner Backdrop + Sharp 2:3 Poster
                                Box(modifier = bgLayerModifier) {
                                    if (bannerImageModel != null) {
                                        val heroBannerAlpha = if (heroDimBanner) 0.62f else 1.0f
                                        AsyncImage(
                                            model = boundedBannerRequest ?: bannerImageModel,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            alignment = resolvedBannerAlignment,
                                            onSuccess = { focusState.onImageLoaded(it.result.image) },
                                            onError = { focusState.onImageFailed() },
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .applyBannerFramingZoom(focalX, focalY, bannerZoom)
                                                .let { if (userBannerBlurDp > 0.dp) it.blur(userBannerBlurDp) else it }
                                                .alpha(heroBannerAlpha),
                                        )
                                    } else {
                                        HeroFallbackBackgroundCanvas(
                                            posterModel = posterImageModel,
                                            ambientStyle = ambientCanvasStyle,
                                            accentColor = accentColor,
                                            dimBanner = heroDimBanner,
                                            allowCoverBlur = heroAllowCroppedFallback && !heroRequireSelectedArtwork,
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(
                                                        accentColor.copy(alpha = 0.22f),
                                                        Color.Transparent,
                                                    ),
                                                    radius = 800f,
                                                ),
                                            ),
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(92.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Black.copy(alpha = 0.68f),
                                                    Color.Transparent,
                                                ),
                                            ),
                                        ),
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Transparent,
                                                0.38f to Color.Transparent,
                                                0.74f to surfaceColor.copy(alpha = 0.88f),
                                                1.0f to surfaceColor,
                                            ),
                                        ),
                                )

                                Box(modifier = fgLayerModifier) {
                                    HeroAmbientForegroundContent(
                                        item = item,
                                        posterImageModel = posterImageModel,
                                        accentColor = accentColor,
                                        heroShowUnreadBadge = heroShowUnreadBadge,
                                        showRatingsOnHero = showRatingsOnHero && showCommunityRatings,
                                        communityRatingFormat = communityRatingFormat,
                                        heroMetadataLayout = heroMetadataLayout,
                                        onResumeClick = onResumeClick,
                                        onQuickStatusClick = onQuickStatusClick,
                                    )
                                }
                            }

                            else -> {
                                // Style 1 / Cinematic Full-Bleed Banner Showcase
                                Box(modifier = bgLayerModifier) {
                                    if (bannerImageModel != null) {
                                        AsyncImage(
                                            model = boundedBannerRequest ?: bannerImageModel,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            alignment = resolvedBannerAlignment,
                                            onSuccess = { focusState.onImageLoaded(it.result.image) },
                                            onError = { focusState.onImageFailed() },
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .applyBannerFramingZoom(focalX, focalY, bannerZoom)
                                                .let { if (userBannerBlurDp > 0.dp) it.blur(userBannerBlurDp) else it }
                                                .alpha(if (heroDimBanner) 0.86f else 1.0f),
                                        )
                                    } else {
                                        HeroFallbackBackgroundCanvas(
                                            posterModel = posterImageModel,
                                            ambientStyle = ambientCanvasStyle,
                                            accentColor = accentColor,
                                            dimBanner = heroDimBanner,
                                            allowCoverBlur = heroAllowCroppedFallback && !heroRequireSelectedArtwork,
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(
                                                        accentColor.copy(alpha = 0.30f),
                                                        Color.Transparent,
                                                    ),
                                                    radius = 900f,
                                                ),
                                            ),
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Black.copy(alpha = 0.72f),
                                                    Color.Transparent,
                                                ),
                                            ),
                                        ),
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Transparent,
                                                0.38f to Color.Transparent,
                                                0.74f to surfaceColor.copy(alpha = 0.88f),
                                                1.0f to surfaceColor,
                                            ),
                                        ),
                                )

                                Column(
                                    modifier = fgLayerModifier
                                        .padding(horizontal = 16.dp, vertical = 20.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    val genreText = if (item.genres.isNotEmpty()) {
                                        item.genres.take(2).joinToString(" • ") { it.uppercase() }
                                    } else {
                                        "FEATURED"
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = accentColor.copy(alpha = 0.22f),
                                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.50f)),
                                        ) {
                                            Text(
                                                text = genreText,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.6.sp,
                                                    color = accentColor,
                                                ),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }

                                        if (showRatingsOnHero && showCommunityRatings && item.communityRatings.isNotEmpty()) {
                                            CommunityRatingBadge(
                                                ratings = item.communityRatings,
                                                format = communityRatingFormat,
                                            )
                                        }
                                    }

                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 22.sp,
                                            color = Color.White,
                                            shadow = Shadow(
                                                color = Color.Black.copy(alpha = 0.90f),
                                                blurRadius = 8f,
                                                offset = Offset(0f, 2f),
                                            ),
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )

                                    if (!item.description.isNullOrBlank()) {
                                        val cleanDesc = remember(item.description) {
                                            item.description.replace(Regex("<[^>]*>"), "").trim()
                                        }
                                        if (cleanDesc.isNotBlank()) {
                                            Text(
                                                text = cleanDesc,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = Color.White.copy(alpha = 0.82f),
                                                    fontSize = 12.sp,
                                                    lineHeight = 16.sp,
                                                    shadow = Shadow(
                                                        color = Color.Black.copy(alpha = 0.85f),
                                                        blurRadius = 6f,
                                                        offset = Offset(0f, 1f),
                                                    ),
                                                ),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        val prefix = if (item.mediaType == 1) "Ep." else "Ch."
                                        val startAction = if (item.mediaType == 1) "Start Watching" else "Start Reading"
                                        val buttonText = when {
                                            item.isDiscovery -> "Explore"
                                            item.lastChapterNumber != null -> "Resume $prefix ${formatChapterNumber(item.lastChapterNumber)}"
                                            else -> startAction
                                        }

                                        Button(
                                            onClick = { onResumeClick(item) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color.White,
                                                contentColor = Color.Black,
                                            ),
                                            shape = RoundedCornerShape(20.dp),
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                            modifier = Modifier.height(34.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = Color.Black,
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = buttonText,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.Black,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        FilledTonalIconButton(
                                            onClick = { onQuickStatusClick(item) },
                                            modifier = Modifier.size(34.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = Color.White.copy(alpha = 0.20f),
                                                contentColor = Color.White,
                                            ),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Sync,
                                                contentDescription = stringResource(MR.strings.manga_tracking_tab),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }

                                        val progressText = buildString {
                                            val unitPrefix = if (item.mediaType == 1) "Ep." else "Ch."
                                            val totalLabel = if (item.mediaType == 1) "Episodes" else "Chapters"
                                            if (item.lastChapterNumber != null) {
                                                append("$unitPrefix ${formatChapterNumber(item.lastChapterNumber)}")
                                                if (item.totalChapters > 0) {
                                                    append(" / ${item.totalChapters}")
                                                }
                                            } else if (item.totalChapters > 0) {
                                                append("${item.totalChapters} $totalLabel")
                                            }
                                        }
                                        if (progressText.isNotBlank()) {
                                            Text(
                                                text = progressText,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color.White.copy(alpha = 0.75f),
                                                    fontSize = 12.sp,
                                                    shadow = Shadow(
                                                        color = Color.Black.copy(alpha = 0.80f),
                                                        blurRadius = 4f,
                                                    ),
                                                ),
                                            )
                                        }

                                        val showUnread = heroShowUnreadBadge && item.unreadCount > 0 &&
                                            (item.lastChapterNumber != null || item.unreadCount != item.totalChapters)
                                        if (showUnread) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = accentColor.copy(alpha = 0.25f),
                                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                                            ) {
                                                Text(
                                                    text = "+${item.unreadCount}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                        color = accentColor,
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Morphing interactive pill indicator
        if (displayItems.size > 1) {
            val activeIndex = if (isLooping) {
                (pagerState.currentPage % displayItems.size).coerceIn(0, displayItems.lastIndex)
            } else {
                pagerState.currentPage.coerceIn(0, displayItems.lastIndex)
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(displayItems.size) { index ->
                    val isSelected = activeIndex == index
                    val width by animateDpAsState(
                        targetValue = if (isSelected) 22.dp else 5.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow,
                        ),
                        label = "hero_dot_width",
                    )
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(width)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                if (isSelected) Color.White else Color.White.copy(alpha = 0.35f),
                            )
                            .clickable {
                                val target = heroPageForItem(pagerState.currentPage, index, displayItems.size)
                                scope.launch {
                                    runCatching { pagerState.animateScrollToPage(target) }
                                }
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroAmbientForegroundContent(
    item: HomeMangaItem,
    posterImageModel: Any,
    accentColor: Color,
    heroShowUnreadBadge: Boolean,
    showRatingsOnHero: Boolean = true,
    communityRatingFormat: Int = 0,
    heroMetadataLayout: Int = 0,
    onResumeClick: (HomeMangaItem) -> Unit,
    onQuickStatusClick: (HomeMangaItem) -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Sharp 2:3 Uncropped Portrait Poster
        Surface(
            modifier = Modifier
                .width(116.dp)
                .height(172.dp),
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
            color = Color.Black.copy(alpha = 0.40f),
        ) {
            AsyncImage(
                model = posterImageModel,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Right details Column
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val progressText = buildString {
                val prefix = if (item.mediaType == 1) "Ep." else "Ch."
                val totalLabel = if (item.mediaType == 1) "Episodes" else "Chapters"
                if (item.lastChapterNumber != null) {
                    append("$prefix ${formatChapterNumber(item.lastChapterNumber)}")
                    if (item.totalChapters > 0) {
                        append(" / ${item.totalChapters}")
                    }
                } else if (item.totalChapters > 0) {
                    append("${item.totalChapters} $totalLabel")
                }
            }

            val compactProgressText = buildString {
                val prefix = if (item.mediaType == 1) "Ep." else "Ch."
                if (item.lastChapterNumber != null) {
                    append("$prefix ${formatChapterNumber(item.lastChapterNumber)}")
                    if (item.totalChapters > 0) {
                        append(" / ${item.totalChapters}")
                    }
                } else if (item.totalChapters > 0) {
                    append("${item.totalChapters} $prefix")
                }
            }

            val showUnread = heroShowUnreadBadge && item.unreadCount > 0 &&
                (item.lastChapterNumber != null || item.unreadCount != item.totalChapters)

            // 1. Genres (+ Chapter Progress if Option 0: Clean Separation)
            if (item.genres.isNotEmpty() || (heroMetadataLayout == 0 && progressText.isNotBlank())) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 2.dp),
                ) {
                    if (item.genres.isNotEmpty()) {
                        item.genres.take(2).forEach { genre ->
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White.copy(alpha = 0.90f),
                                    ),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    // Option 0 (Recommended): Place chapter count alongside genres
                    if (heroMetadataLayout == 0 && progressText.isNotBlank()) {
                        if (item.genres.isNotEmpty()) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color.White.copy(alpha = 0.45f),
                                    fontSize = 11.sp,
                                ),
                            )
                        }
                        Text(
                            text = progressText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.80f),
                                    blurRadius = 4f,
                                ),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (showUnread) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = accentColor.copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                            ) {
                                Text(
                                    text = "+${item.unreadCount}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = accentColor,
                                    ),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2. Manga Title
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.85f),
                        blurRadius = 6f,
                    ),
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            // 3. Middle Tier: Ratings and/or Progress depending on heroMetadataLayout
            when (heroMetadataLayout) {
                0 -> {
                    // Option 0: Dedicated Ratings Ribbon (unconstrained width, never wraps)
                    if (showRatingsOnHero && item.communityRatings.isNotEmpty()) {
                        CommunityRatingBadge(
                            ratings = item.communityRatings,
                            format = communityRatingFormat,
                        )
                    }
                }
                1 -> {
                    // Option 1: Stacked - Ratings first, then progress row below
                    if (showRatingsOnHero && item.communityRatings.isNotEmpty()) {
                        CommunityRatingBadge(
                            ratings = item.communityRatings,
                            format = communityRatingFormat,
                        )
                    }
                    if (progressText.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = progressText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color.White.copy(alpha = 0.80f),
                                    fontSize = 11.sp,
                                    shadow = Shadow(
                                        color = Color.Black.copy(alpha = 0.80f),
                                        blurRadius = 4f,
                                    ),
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (showUnread) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = accentColor.copy(alpha = 0.25f),
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                                ) {
                                    Text(
                                        text = "+${item.unreadCount}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = accentColor,
                                        ),
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                2 -> {
                    // Option 2: Compact - Capped to 2 badges + abbreviated 'Ch.'
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (showRatingsOnHero && item.communityRatings.isNotEmpty()) {
                            CommunityRatingBadge(
                                ratings = item.communityRatings.take(2),
                                format = communityRatingFormat,
                            )
                        }
                        if (compactProgressText.isNotBlank()) {
                            Text(
                                text = compactProgressText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 11.sp,
                                    shadow = Shadow(
                                        color = Color.Black.copy(alpha = 0.80f),
                                        blurRadius = 4f,
                                    ),
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (showUnread) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = accentColor.copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                            ) {
                                Text(
                                    text = "+${item.unreadCount}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = accentColor,
                                    ),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
                3 -> {
                    // Option 3: Ratings alone; Progress is integrated directly into the Action Button
                    if (showRatingsOnHero && item.communityRatings.isNotEmpty()) {
                        CommunityRatingBadge(
                            ratings = item.communityRatings,
                            format = communityRatingFormat,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            val prefix = if (item.mediaType == 1) "Ep." else "Ch."
            val startAction = if (item.mediaType == 1) "Start Watching" else "Start Reading"
            val baseButtonText = when {
                item.isDiscovery -> "Explore"
                item.lastChapterNumber != null -> "Resume $prefix ${formatChapterNumber(item.lastChapterNumber)}"
                else -> startAction
            }

            val buttonText = if (heroMetadataLayout == 3 && compactProgressText.isNotBlank()) {
                "$baseButtonText • $compactProgressText"
            } else {
                baseButtonText
            }

            // Action Row: Resume Button + Quick Status
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onResumeClick(item) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black,
                    ),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Color.Black,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = buttonText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FilledTonalIconButton(
                    onClick = { onQuickStatusClick(item) },
                    modifier = Modifier.size(34.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.20f),
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Sync,
                        contentDescription = stringResource(MR.strings.manga_tracking_tab),
                        modifier = Modifier.size(18.dp),
                    )
                }

                if (heroMetadataLayout == 3 && showUnread) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accentColor.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = "+${item.unreadCount}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = accentColor,
                            ),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HeroFallbackBackgroundCanvas(
    posterModel: Any,
    ambientStyle: Int,
    accentColor: Color,
    dimBanner: Boolean,
    allowCoverBlur: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        when (ambientStyle) {
            1 -> {
                // Style 1: Dynamic Palette Mesh (Vibrant Colorful Lights)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = Color(0xFF101014))

                    // Top-right dynamic aura
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = if (dimBanner) 0.50f else 0.75f),
                                accentColor.copy(alpha = if (dimBanner) 0.18f else 0.35f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.20f),
                            radius = size.width * 0.90f,
                        ),
                    )

                    // Bottom-left complementary aura
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = if (dimBanner) 0.35f else 0.55f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.15f, size.height * 0.80f),
                            radius = size.width * 0.80f,
                        ),
                    )

                    // Center luminous glow
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (dimBanner) 0.08f else 0.18f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.50f, size.height * 0.45f),
                            radius = size.width * 0.55f,
                        ),
                    )
                }
            }
            2 -> {
                // Style 2: Frosted Glass (Pre-blurred 128px backdrop instead of heavy live GPU blur)
                Box(modifier = Modifier.fillMaxSize()) {
                    if (allowCoverBlur) {
                        val preBlurred = rememberArtworkBackdrop(
                            model = posterModel,
                            cacheKey = posterModel.toString(),
                            enabled = true,
                        )
                        if (preBlurred != null) {
                            Image(
                                bitmap = preBlurred,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(if (dimBanner) 0.28f else 0.48f),
                            )
                        }
                    }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(color = Color(0xFF141416).copy(alpha = if (allowCoverBlur) 0.55f else 1.0f))
                        // Top specular sheen
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.20f),
                                    Color.White.copy(alpha = 0.05f),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = size.height * 0.45f,
                            ),
                        )
                        // Ambient color reflection
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = if (dimBanner) 0.30f else 0.50f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.75f, size.height * 0.30f),
                                radius = size.width * 0.75f,
                            ),
                        )
                    }
                }
            }
            else -> {
                // Style 0 (Default): Clean Subtle Aura (Pre-blurred 128px backdrop)
                Box(modifier = Modifier.fillMaxSize()) {
                    if (allowCoverBlur) {
                        val preBlurred = rememberArtworkBackdrop(
                            model = posterModel,
                            cacheKey = posterModel.toString(),
                            enabled = true,
                        )
                        if (preBlurred != null) {
                            Image(
                                bitmap = preBlurred,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(if (dimBanner) 0.45f else 0.80f),
                            )
                        }
                    }
                    // Color ambient wash
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = if (dimBanner) 0.40f else 0.60f),
                                        accentColor.copy(alpha = 0.15f),
                                        if (allowCoverBlur) Color.Transparent else Color(0xFF121215),
                                    ),
                                    center = Offset(250f, 200f),
                                    radius = 800f,
                                ),
                            ),
                    )
                }
            }
        }
    }
}
