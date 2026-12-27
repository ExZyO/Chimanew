package eu.kanade.presentation.manga.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import eu.kanade.tachiyomi.ui.home.chimanew.data.CommunityRating
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HourglassDisabled
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.runtime.key
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import eu.kanade.domain.manga.model.hasCustomCover
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.ui.home.chimanew.components.applyBannerFramingZoom
import eu.kanade.tachiyomi.ui.home.chimanew.components.computeHeroBannerBoundsPx
import eu.kanade.tachiyomi.ui.home.chimanew.components.featherArtwork
import eu.kanade.tachiyomi.ui.home.chimanew.components.featherCollapsedDescription
import eu.kanade.tachiyomi.ui.home.chimanew.components.LocalDetailsBackdropState
import eu.kanade.tachiyomi.ui.home.chimanew.components.focusedAlignment
import eu.kanade.tachiyomi.ui.home.chimanew.components.hasManualBannerFraming
import eu.kanade.tachiyomi.ui.home.chimanew.components.manualBannerAlignment
import eu.kanade.tachiyomi.ui.home.chimanew.components.rememberBackdropFocusState
import eu.kanade.tachiyomi.ui.home.chimanew.components.rememberBoundedArtworkRequest
import eu.kanade.tachiyomi.ui.home.chimanew.data.ArtworkWaterfallRepository
import eu.kanade.tachiyomi.ui.home.chimanew.data.UnifiedArtwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.domain.track.interactor.GetTracks
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Scale
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotatorConfig
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.util.system.copyToClipboard
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.findChildOfType
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_COMPLETED
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.TextButton
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.clickableNoIndication
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.secondaryItemAlpha
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import tachiyomi.domain.manga.model.MangaCover as DomainMangaCover

@Composable
fun MangaInfoBox(
    isTabletUi: Boolean,
    appBarPadding: Dp,
    manga: Manga,
    sourceName: String,
    isStubSource: Boolean,
    // KMK -->
    isSourceIncognito: Boolean,
    // KMK <--
    onCoverClick: () -> Unit,
    doSearch: (query: String, global: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    // KMK -->
    librarySearch: (query: String) -> Unit,
    onSourceClick: () -> Unit,
    onCoverLoaded: (DomainMangaCover) -> Unit,
    coverRatio: MutableFloatState,
    // KMK <--
    readingTime: String? = null,
) {
    // KMK -->
    val usePanoramaCover by Injekt.get<UiPreferences>().usePanoramaCoverMangaInfo().collectAsState()
    val topAlignCover by Injekt.get<UiPreferences>().topAlignCover().collectAsState()
    // KMK <--

    // EaZy Nuvio+ / Chimanew: Settings-controlled AniList artwork & backdrop styling
    val chimanewPreferences = remember { Injekt.get<ChimanewPreferences>() }
    val useAnilistArtwork by chimanewPreferences.useAnilistArtworkInDetails().collectAsState()
    val detailsPageLayout by chimanewPreferences.detailsPageLayout().collectAsState()
    val detailsBackgroundMode by chimanewPreferences.detailsBackgroundMode().collectAsState()
    val detailsBackdropStyle by chimanewPreferences.detailsBackdropStyle().collectAsState()
    val detailsBackdropArtwork by chimanewPreferences.detailsBackdropArtwork().collectAsState()
    val ambientCanvasStyle by chimanewPreferences.ambientCanvasStyle().collectAsState()
    val heroSmartFraming by chimanewPreferences.heroSmartFraming().collectAsState()
    val heroBannerBlurLevel by chimanewPreferences.heroBannerBlurLevel().collectAsState()
    val customBannerUrl by chimanewPreferences.mangaCustomBannerUrl(manga.id).collectAsState()
    val bannerFocalX by chimanewPreferences.mangaBannerFocalX(manga.id).collectAsState()
    val bannerFocalY by chimanewPreferences.mangaBannerFocalY(manga.id).collectAsState()
    val bannerZoom by chimanewPreferences.mangaBannerZoom(manga.id).collectAsState()
    val artworkWaterfallOrder by chimanewPreferences.artworkWaterfallOrder().collectAsState()
    val artworkBannerOrder by chimanewPreferences.artworkBannerOrder().collectAsState()
    val artworkCoverOrder by chimanewPreferences.artworkCoverOrder().collectAsState()
    val showCommunityRatings by chimanewPreferences.showCommunityRatings().collectAsState()
    val showRatingsInDetails by chimanewPreferences.showRatingsInDetails().collectAsState()
    val communityRatingFormat by chimanewPreferences.communityRatingFormat().collectAsState()
    val heroAllowCroppedFallback by chimanewPreferences.heroAllowCroppedFallback().collectAsState()

    val excludedCovers by chimanewPreferences.mangaExcludedCoverSources(manga.id).collectAsState()
    val excludedBanners by chimanewPreferences.mangaExcludedBannerSources(manga.id).collectAsState()
    val categoryArtworkRulesUpdated by chimanewPreferences.categoryArtworkRulesUpdated().collectAsState()
    val hasCustomCover = remember(manga.id, manga.coverLastModified) { manga.hasCustomCover() }

    val waterfallRepo = remember { Injekt.get<ArtworkWaterfallRepository>() }
    val mangaTitle = remember(manga) { manga.ogTitle ?: manga.title }
    val cachedArtwork = remember(mangaTitle, manga.id, excludedCovers, excludedBanners, artworkBannerOrder, artworkCoverOrder, artworkWaterfallOrder, categoryArtworkRulesUpdated) {
        waterfallRepo.getCached(mangaTitle, defaultCoverUrl = manga.thumbnailUrl, mangaId = manga.id)
    }

    val unifiedArtwork by produceState<UnifiedArtwork?>(
        initialValue = if (useAnilistArtwork) cachedArtwork else null,
        manga.id,
        manga.coverLastModified,
        hasCustomCover,
        excludedCovers,
        excludedBanners,
        useAnilistArtwork,
        artworkWaterfallOrder,
        artworkBannerOrder,
        artworkCoverOrder,
        detailsBackdropArtwork,
        categoryArtworkRulesUpdated,
    ) {
        value = if (useAnilistArtwork) cachedArtwork else null
        if (!useAnilistArtwork) {
            return@produceState
        }
        withContext(Dispatchers.IO) {
            val trackerManager = Injekt.get<TrackerManager>()
            val getTracks = Injekt.get<GetTracks>()
            val tracks = getTracks.await(manga.id)
            val anilistTrack = tracks.firstOrNull { it.trackerId == trackerManager.aniList.id }
            val malTrack = tracks.firstOrNull { it.trackerId == trackerManager.myAnimeList.id }
            val kitsuTrack = tracks.firstOrNull { it.trackerId == trackerManager.kitsu.id }
            val art = waterfallRepo.resolveArtwork(
                rawTitle = mangaTitle,
                anilistRemoteId = anilistTrack?.remoteId?.takeIf { it > 0 },
                kitsuRemoteId = kitsuTrack?.remoteId?.takeIf { it > 0 },
                malRemoteId = malTrack?.remoteId?.takeIf { it > 0 },
                mangaId = manga.id,
                defaultCoverUrl = manga.thumbnailUrl,
            )
            value = art
        }
    }

    val isCustomBannerValid = remember(customBannerUrl, manga.title, manga.ogTitle, unifiedArtwork) {
        customBannerUrl.isBlank() ||
            customBannerUrl.equals("NONE", ignoreCase = true) ||
            customBannerUrl.equals("COVER", ignoreCase = true) ||
            waterfallRepo.isCustomBannerMatchedToEntry(customBannerUrl, manga.ogTitle ?: manga.title)
    }
    val effectiveCustomBanner = if (isCustomBannerValid) customBannerUrl else null

    androidx.compose.runtime.LaunchedEffect(isCustomBannerValid, customBannerUrl, manga.id) {
        if (!isCustomBannerValid && customBannerUrl.isNotBlank()) {
            eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.ChimanewDiagnostics.log(
                eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.DiagnosticCategory.DETAILS,
                "Backdrop",
            ) {
                "Automatically cleaned mismatched custom banner '$customBannerUrl' for '${manga.title}' (id=${manga.id})"
            }
            chimanewPreferences.mangaCustomBannerUrl(manga.id).delete()
            chimanewPreferences.mangaBannerFocalX(manga.id).delete()
            chimanewPreferences.mangaBannerFocalY(manga.id).delete()
            chimanewPreferences.mangaBannerZoom(manga.id).delete()
        }
    }

    val detailsAllowCoverFallback by chimanewPreferences.detailsAllowCoverFallback().collectAsState()
    val isBannerDisabled = detailsPageLayout == 3 ||
        detailsBackdropArtwork == 3 ||
        excludedBanners.contains("ALL") ||
        customBannerUrl.equals("NONE", ignoreCase = true)

    val chosenArtworkModel: Any? = when {
        isBannerDisabled -> null
        effectiveCustomBanner.equals("COVER", ignoreCase = true) -> manga
        !effectiveCustomBanner.isNullOrBlank() -> effectiveCustomBanner
        !useAnilistArtwork -> if (detailsAllowCoverFallback) manga else null
        detailsBackdropArtwork == 0 -> {
            if (!unifiedArtwork?.bannerUrl.isNullOrBlank()) {
                unifiedArtwork!!.bannerUrl!!
            } else if (detailsAllowCoverFallback) {
                manga
            } else {
                null
            }
        }
        detailsBackdropArtwork == 1 -> {
            if (hasCustomCover) {
                manga
            } else if (!unifiedArtwork?.posterUrl.isNullOrBlank()) {
                unifiedArtwork!!.posterUrl!!
            } else if (detailsAllowCoverFallback) {
                manga
            } else {
                null
            }
        }
        detailsBackdropArtwork == 2 -> manga
        !unifiedArtwork?.bannerUrl.isNullOrBlank() -> unifiedArtwork!!.bannerUrl!!
        detailsAllowCoverFallback -> manga
        else -> null
    }

    androidx.compose.runtime.LaunchedEffect(chosenArtworkModel, manga.id) {
        eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.ChimanewDiagnostics.log(
            eu.kanade.tachiyomi.ui.home.chimanew.diagnostics.DiagnosticCategory.DETAILS,
            "Backdrop",
        ) {
            val type = when {
                chosenArtworkModel == null -> "Disabled / None"
                chosenArtworkModel == manga -> "Default Library Cover (manga.thumbnailUrl)"
                chosenArtworkModel == effectiveCustomBanner -> "Custom User Banner ($effectiveCustomBanner)"
                chosenArtworkModel == unifiedArtwork?.bannerUrl -> "Authentic HD Banner (${unifiedArtwork?.bannerUrl})"
                chosenArtworkModel == unifiedArtwork?.posterUrl -> "HD Poster (${unifiedArtwork?.posterUrl})"
                else -> "Model: $chosenArtworkModel"
            }
            "Details opened for '${manga.title}' (id=${manga.id}) -> Backdrop resolved to $type"
        }
    }

    val ambientArtworkModel: Any = if (hasCustomCover) {
        manga
    } else if (useAnilistArtwork && !unifiedArtwork?.posterUrl.isNullOrBlank()) {
        unifiedArtwork!!.posterUrl!!
    } else {
        manga
    }

    // Determine if rendering an official wide landscape banner or falling back to ambient canvas
    val isWideBanner = (chosenArtworkModel != null) && (chosenArtworkModel != manga) && (chosenArtworkModel is String) && (
        chosenArtworkModel == effectiveCustomBanner ||
        (unifiedArtwork != null && chosenArtworkModel == unifiedArtwork?.bannerUrl)
    )

    val activeStyle = detailsBackdropStyle
    val backdropAlpha = when (activeStyle) {
        0 -> 0.88f // Cinematic Fade - Rich & Vibrant
        1 -> 0.65f // Soft Blur
        2 -> 0.95f // Full Opacity + Scrims
        else -> 0.20f
    }

    val backdropBlur = when {
        activeStyle == 1 -> 18.dp // Soft Atmospheric Blur
        heroBannerBlurLevel == 1 -> 6.dp
        heroBannerBlurLevel == 2 -> 14.dp
        heroBannerBlurLevel == 3 -> 24.dp
        else -> 0.dp
    }
    val isTransparentCanvas = detailsBackgroundMode == 0 || detailsBackgroundMode == 1
    val useManualFraming = hasManualBannerFraming(bannerFocalX, bannerFocalY, bannerZoom)
    val bannerContext = LocalContext.current
    val (detailsBannerW, detailsBannerH) = remember(bannerContext) {
        computeHeroBannerBoundsPx(bannerContext, 380)
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val surfaceTintColor = MaterialTheme.colorScheme.surfaceTint
    val backgroundColor = MaterialTheme.colorScheme.background

    var artworkLoadFailed by remember(chosenArtworkModel) { mutableStateOf(false) }
    val effectiveArtworkModel = if (artworkLoadFailed && chosenArtworkModel != manga) {
        if (detailsAllowCoverFallback && !isBannerDisabled) manga else null
    } else {
        chosenArtworkModel
    }
    var bannerAspectRatio by remember(effectiveArtworkModel) { mutableFloatStateOf(0f) }

    val bannerFocusState = rememberBackdropFocusState(
        cacheKey = effectiveArtworkModel as? String,
        enabled = heroSmartFraming && !useManualFraming && isWideBanner,
    )
    val resolvedBannerAlignment = if (useManualFraming) {
        manualBannerAlignment(bannerFocalX, bannerFocalY)
    } else {
        bannerFocusState.focusedAlignment(Alignment.Center)
    }
    val boundedDetailsBannerRequest = rememberBoundedArtworkRequest(
        model = effectiveArtworkModel,
        widthPx = detailsBannerW,
        heightPx = detailsBannerH,
        scale = Scale.FILL,
        allowHardware = true,
        crossfade = false,
    )

    val effectiveRatings = remember(showCommunityRatings, showRatingsInDetails, unifiedArtwork?.ratings) {
        if (showCommunityRatings && showRatingsInDetails) {
            (unifiedArtwork?.ratings ?: emptyList()).filter { it.score10 > 0f && it.score100 > 0 }
        } else {
            emptyList()
        }
    }

    val effectiveCoverModel: Any = if (hasCustomCover) {
        manga
    } else if (useAnilistArtwork && !unifiedArtwork?.posterUrl.isNullOrBlank()) {
        unifiedArtwork!!.posterUrl!!
    } else {
        manga
    }

    // OmniTrack-exact portrait Details presentation when banner is active:
    // Full 350.dp unobstructed hero banner at top + cover (120.dp, 0.68f ratio, 14.dp radius)
    // overlapping only the bottom 50.dp feathered edge, with title/metadata cleanly to the right below the banner.
    if (!isTabletUi && effectiveArtworkModel != null && !isBannerDisabled && detailsPageLayout != 3) {
        Column(modifier = modifier.fillMaxWidth()) {
            key(effectiveArtworkModel, detailsBackdropStyle, detailsPageLayout, detailsBackdropArtwork, activeStyle, detailsBackgroundMode, bannerFocalX, bannerFocalY, bannerZoom) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp)
                        .clipToBounds(),
                ) {
                    AsyncImage(
                        model = boundedDetailsBannerRequest ?: effectiveArtworkModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = resolvedBannerAlignment,
                        onError = {
                            bannerFocusState.onImageFailed()
                            if (chosenArtworkModel != manga) artworkLoadFailed = true
                        },
                        onSuccess = { result ->
                            val image = result.result.image
                            bannerFocusState.onImageLoaded(image)
                            if (image.width > 0 && image.height > 0) {
                                bannerAspectRatio = image.width.toFloat() / image.height.toFloat()
                            }
                            if (effectiveArtworkModel == manga) {
                                coverRatio.floatValue = image.height.toFloat() / image.width
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .applyBannerFramingZoom(bannerFocalX, bannerFocalY, bannerZoom)
                            .let { if (backdropBlur > 0.dp) it.blur(backdropBlur) else it }
                            .let { if (isTransparentCanvas) it.featherArtwork(startYRatio = 0.50f) else it }
                            .alpha(backdropAlpha.coerceAtLeast(0.88f)),
                    )

                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.62f),
                                    Color.Black.copy(alpha = 0.16f),
                                    Color.Transparent,
                                ),
                                endY = (appBarPadding.toPx() + 20.dp.toPx()).coerceAtLeast(140f),
                            ),
                        )
                        if (!isTransparentCanvas) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color.Transparent,
                                        0.20f to backgroundColor.copy(alpha = 0.06f),
                                        0.45f to backgroundColor.copy(alpha = 0.28f),
                                        0.72f to backgroundColor.copy(alpha = 0.68f),
                                        0.90f to backgroundColor.copy(alpha = 0.92f),
                                        1.00f to backgroundColor,
                                    ),
                                    startY = size.height * 0.38f,
                                    endY = size.height,
                                ),
                            )
                        }
                    }
                }
            }

            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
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
                    val coverShape = RoundedCornerShape(14.dp)
                    if (usePanoramaCover && coverRatio.floatValue <= RatioSwitchToPanorama) {
                        MangaCover.Panorama(
                            modifier = Modifier
                                .width(136.dp)
                                .shadow(18.dp, coverShape),
                            shape = coverShape,
                            data = ImageRequest.Builder(LocalContext.current)
                                .data(effectiveCoverModel)
                                .crossfade(false)
                                .build(),
                            contentDescription = stringResource(MR.strings.manga_cover),
                            onClick = onCoverClick,
                            onCoverLoaded = { mangaCover, result ->
                                val image = result.result.image
                                coverRatio.floatValue = image.height.toFloat() / image.width
                                onCoverLoaded(mangaCover)
                            },
                        )
                    } else {
                        MangaCover.Book(
                            modifier = Modifier
                                .width(120.dp)
                                .shadow(18.dp, coverShape),
                            shape = coverShape,
                            data = ImageRequest.Builder(LocalContext.current)
                                .data(effectiveCoverModel)
                                .crossfade(false)
                                .build(),
                            contentDescription = stringResource(MR.strings.manga_cover),
                            onClick = onCoverClick,
                            onCoverLoaded = { mangaCover, result ->
                                val image = result.result.image
                                coverRatio.floatValue = image.height.toFloat() / image.width
                                onCoverLoaded(mangaCover)
                            },
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        MangaContentInfo(
                            title = manga.title,
                            author = manga.author,
                            artist = manga.artist,
                            status = manga.status,
                            sourceName = sourceName,
                            isStubSource = isStubSource,
                            readingTime = readingTime,
                            isSourceIncognito = isSourceIncognito,
                            doSearch = doSearch,
                            librarySearch = librarySearch,
                            onSourceClick = onSourceClick,
                            communityRatings = effectiveRatings,
                            communityRatingFormat = communityRatingFormat,
                        )
                    }
                }
            }
        }
        return
    }

    Box(modifier = modifier) {
        // Backdrop
        val backdropGradientColors = listOf(
            Color.Transparent,
            backgroundColor,
        )

        key(effectiveArtworkModel, detailsBackdropStyle, detailsPageLayout, detailsBackdropArtwork, activeStyle, detailsBackgroundMode, bannerFocalX, bannerFocalY, bannerZoom) {
            when (detailsPageLayout) {
                3 -> {
                    // MODE 3: Centered Cover (No Wide Banner — lets full-screen Cinematic Blur / Ambient Glow shine)
                }

                0 -> {
                    // MODE 0: Nuvio Hero Edge-to-Edge with Seamless Feathered Dissolve
                    if (effectiveArtworkModel != null) {
                        AsyncImage(
                            model = boundedDetailsBannerRequest ?: effectiveArtworkModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = resolvedBannerAlignment,
                            onError = {
                                bannerFocusState.onImageFailed()
                                if (chosenArtworkModel != manga) artworkLoadFailed = true
                            },
                            onSuccess = { result ->
                                val image = result.result.image
                                bannerFocusState.onImageLoaded(image)
                                if (image.width > 0 && image.height > 0) {
                                    bannerAspectRatio = image.width.toFloat() / image.height.toFloat()
                                }
                                if (effectiveArtworkModel == manga) {
                                    coverRatio.floatValue = image.height.toFloat() / image.width
                                }
                            },
                            modifier = Modifier
                                .matchParentSize()
                                .clipToBounds()
                                .applyBannerFramingZoom(bannerFocalX, bannerFocalY, bannerZoom)
                                .let { if (backdropBlur > 0.dp) it.blur(backdropBlur) else it }
                                .let { if (isTransparentCanvas) it.featherArtwork(startYRatio = 0.54f) else it }
                                .alpha(backdropAlpha),
                        )

                        // Scrims drawn ON TOP OF the banner
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.65f),
                                        Color.Black.copy(alpha = 0.18f),
                                        Color.Transparent,
                                    ),
                                    endY = (appBarPadding.toPx() + 20.dp.toPx()).coerceAtLeast(140f),
                                ),
                            )
                            if (!isTransparentCanvas) {
                                // Solid theme background: 7-stop silk gradient dissolve into solid surface
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.00f to Color.Transparent,
                                            0.16f to backgroundColor.copy(alpha = 0.04f),
                                            0.32f to backgroundColor.copy(alpha = 0.14f),
                                            0.50f to backgroundColor.copy(alpha = 0.34f),
                                            0.68f to backgroundColor.copy(alpha = 0.62f),
                                            0.84f to backgroundColor.copy(alpha = 0.84f),
                                            1.00f to backgroundColor,
                                        ),
                                        startY = size.height * 0.25f,
                                        endY = size.height,
                                    ),
                                )
                            }
                        }
                    }
                }

                1 -> {
                    // MODE 1: Feathered Cinema Vignette (Full Widescreen Banner with Seamless Dissolve)
                    if (!isTransparentCanvas) {
                        if (effectiveArtworkModel != null || heroAllowCroppedFallback) {
                            // Layer 1: Ambient Glow Underlay behind everything (including status bar)
                            val underlayModel = effectiveArtworkModel ?: ambientArtworkModel
                            AsyncImage(
                                model = boundedDetailsBannerRequest ?: underlayModel,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.Center,
                                modifier = Modifier
                                    .matchParentSize()
                                    .blur(36.dp)
                                    .alpha(0.55f)
                                    .background(surfaceTintColor.copy(alpha = 0.12f)),
                            )

                            // Scrims for underlay halo dissolve into background
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            backgroundColor.copy(alpha = 0.45f),
                                            backgroundColor.copy(alpha = 0.85f),
                                            backgroundColor,
                                        ),
                                        startY = size.height * 0.40f,
                                        endY = size.height,
                                    ),
                                )
                            }
                        } else {
                            // Covers not allowed as banner: render clean procedural fallback based on ambientCanvasStyle
                            when (ambientCanvasStyle) {
                                1 -> {
                                    Canvas(modifier = Modifier.matchParentSize()) {
                                        drawRect(color = backgroundColor)
                                        drawRect(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    primaryColor.copy(alpha = 0.45f),
                                                    primaryColor.copy(alpha = 0.12f),
                                                    Color.Transparent,
                                                ),
                                                center = Offset(size.width * 0.85f, size.height * 0.20f),
                                                radius = size.width * 0.90f,
                                            ),
                                        )
                                        drawRect(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    tertiaryColor.copy(alpha = 0.35f),
                                                    Color.Transparent,
                                                ),
                                                center = Offset(size.width * 0.15f, size.height * 0.70f),
                                                radius = size.width * 0.80f,
                                            ),
                                        )
                                    }
                                }
                                2 -> {
                                    Canvas(modifier = Modifier.matchParentSize()) {
                                        drawRect(color = backgroundColor)
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = 0.15f),
                                                    Color.White.copy(alpha = 0.04f),
                                                    Color.Transparent,
                                                ),
                                                startY = 0f,
                                                endY = size.height * 0.50f,
                                            ),
                                        )
                                    }
                                }
                                else -> {
                                    Canvas(modifier = Modifier.matchParentSize()) {
                                        drawRect(color = backgroundColor)
                                        drawRect(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    primaryColor.copy(alpha = 0.30f),
                                                    primaryColor.copy(alpha = 0.08f),
                                                    Color.Transparent,
                                                ),
                                                center = Offset(size.width * 0.50f, size.height * 0.25f),
                                                radius = size.width * 0.75f,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Layer 2: Full Widescreen Foreground Banner with Feathered Dissolve & Framing
                    if (effectiveArtworkModel != null) {
                        AsyncImage(
                            model = boundedDetailsBannerRequest ?: effectiveArtworkModel,
                            contentDescription = null,
                            contentScale = if (useManualFraming) ContentScale.Crop else ContentScale.FillWidth,
                            alignment = if (useManualFraming) resolvedBannerAlignment else Alignment.TopCenter,
                            onError = {
                                bannerFocusState.onImageFailed()
                                if (chosenArtworkModel != manga) artworkLoadFailed = true
                            },
                            onSuccess = { result ->
                                val image = result.result.image
                                bannerFocusState.onImageLoaded(image)
                                if (image.width > 0 && image.height > 0) {
                                    bannerAspectRatio = image.width.toFloat() / image.height.toFloat()
                                }
                                if (effectiveArtworkModel == manga) {
                                    coverRatio.floatValue = image.height.toFloat() / image.width
                                }
                            },
                            modifier = Modifier
                                .matchParentSize()
                                .clipToBounds()
                                .applyBannerFramingZoom(bannerFocalX, bannerFocalY, bannerZoom)
                                .let { if (backdropBlur > 0.dp) it.blur(backdropBlur) else it }
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    val bannerHeightPx = if (bannerAspectRatio > 0f) {
                                        size.width / bannerAspectRatio
                                    } else {
                                        size.height * 0.65f
                                    }
                                    val fadeStart = (bannerHeightPx * 0.82f).coerceAtLeast(appBarPadding.toPx())
                                    val fadeEnd = bannerHeightPx.coerceAtMost(size.height)
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black,
                                                Color.Black,
                                                Color.Black.copy(alpha = 0.70f),
                                                Color.Black.copy(alpha = 0.25f),
                                                Color.Transparent,
                                            ),
                                            startY = fadeStart,
                                            endY = fadeEnd,
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                }
                                .alpha(1.0f),
                        )
                    }

                    // Layer 3: Top Status Bar Scrim for UI legibility
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val topScrimEnd = (appBarPadding.toPx() + 24.dp.toPx()).coerceAtLeast(140f)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.65f),
                                    Color.Black.copy(alpha = 0.20f),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = topScrimEnd,
                            ),
                        )
                    }
                }

                2 -> {
                    // MODE 2: Deep Scrim Bleed (Fill Screen with Deep Top Shadow)
                    if (effectiveArtworkModel != null) {
                        AsyncImage(
                            model = boundedDetailsBannerRequest ?: effectiveArtworkModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = resolvedBannerAlignment,
                            onError = {
                                bannerFocusState.onImageFailed()
                                if (chosenArtworkModel != manga) artworkLoadFailed = true
                            },
                            onSuccess = { result ->
                                val image = result.result.image
                                bannerFocusState.onImageLoaded(image)
                                if (image.width > 0 && image.height > 0) {
                                    bannerAspectRatio = image.width.toFloat() / image.height.toFloat()
                                }
                                if (effectiveArtworkModel == manga) {
                                    coverRatio.floatValue = image.height.toFloat() / image.width
                                }
                            },
                            modifier = Modifier
                                .matchParentSize()
                                .clipToBounds()
                                .applyBannerFramingZoom(bannerFocalX, bannerFocalY, bannerZoom)
                                .let { if (backdropBlur > 0.dp) it.blur(backdropBlur) else it }
                                .let { if (isTransparentCanvas) it.featherArtwork(startYRatio = 0.54f) else it }
                                .alpha(backdropAlpha),
                        )
                    }

                    Canvas(modifier = Modifier.matchParentSize()) {
                        // Deep top shadow for phone UI legibility
                        val topScrimEnd = (appBarPadding.toPx() + 40.dp.toPx()).coerceAtLeast(200f)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.80f),
                                    Color.Black.copy(alpha = 0.42f),
                                    Color.Black.copy(alpha = 0.12f),
                                    Color.Transparent,
                                ),
                                endY = topScrimEnd,
                            ),
                        )

                        if (!isTransparentCanvas) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        backgroundColor.copy(alpha = 0.40f),
                                        backgroundColor.copy(alpha = 0.85f),
                                        backgroundColor,
                                    ),
                                    startY = size.height * 0.35f,
                                    endY = size.height * 0.80f,
                                ),
                            )

                            if (size.height * 0.80f < size.height) {
                                drawRect(
                                    color = backgroundColor,
                                    topLeft = Offset(0f, size.height * 0.80f),
                                    size = Size(size.width, size.height * 0.20f),
                                )
                            }
                        }
                    }
                }

                else -> {
                    // MODE 3: Natural Fit (Full width edge-to-edge)
                    if (effectiveArtworkModel != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(effectiveArtworkModel)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.FillWidth,
                            alignment = Alignment.TopCenter,
                            onError = {
                                if (chosenArtworkModel != manga) artworkLoadFailed = true
                            },
                            onSuccess = { result ->
                                val image = result.result.image
                                if (image.width > 0 && image.height > 0) {
                                    bannerAspectRatio = image.width.toFloat() / image.height.toFloat()
                                }
                                if (effectiveArtworkModel == manga) {
                                    coverRatio.floatValue = image.height.toFloat() / image.width
                                }
                            },
                            modifier = Modifier
                                .matchParentSize()
                                .let { if (backdropBlur > 0.dp) it.blur(backdropBlur) else it }
                                .then(if (isTransparentCanvas) Modifier.featherArtwork(startYRatio = 0.50f) else Modifier)
                                .alpha(backdropAlpha),
                        )
                    }

                    Canvas(modifier = Modifier.matchParentSize()) {
                        val topScrimEnd = (appBarPadding.toPx() + 32.dp.toPx()).coerceAtLeast(180f)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.75f),
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Transparent,
                                ),
                                endY = topScrimEnd,
                            ),
                        )

                        if (!isTransparentCanvas) {
                            val effectiveBannerHeight: Float = if (bannerAspectRatio > 0f) {
                                size.width / bannerAspectRatio
                            } else {
                                size.height * 0.70f
                            }

                            val fadeStart: Float = (effectiveBannerHeight * 0.35f).coerceAtLeast(40f)
                            val fadeEnd: Float = effectiveBannerHeight.coerceAtMost(size.height)

                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        backgroundColor.copy(alpha = 0.30f),
                                        backgroundColor.copy(alpha = 0.75f),
                                        backgroundColor,
                                    ),
                                    startY = fadeStart,
                                    endY = fadeEnd,
                                ),
                            )

                            if (fadeEnd < size.height) {
                                drawRect(
                                    color = backgroundColor,
                                    topLeft = Offset(0f, fadeEnd),
                                    size = Size(size.width, size.height - fadeEnd),
                                )
                            }
                        }
                    }
                }
            }

            if (!isWideBanner && activeStyle != 1 && !isBannerDisabled) {
                when (ambientCanvasStyle) {
                    1 -> {
                        // Style 1: Dynamic Palette Mesh (Vibrant Colorful Lights)
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = 0.55f),
                                        primaryColor.copy(alpha = 0.15f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(size.width * 0.85f, size.height * 0.20f),
                                    radius = size.width * 0.90f,
                                ),
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        tertiaryColor.copy(alpha = 0.40f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(size.width * 0.15f, size.height * 0.70f),
                                    radius = size.width * 0.80f,
                                ),
                            )
                        }
                    }
                    2 -> {
                        // Style 2: Frosted Glass (Subtle Matte Sheen)
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.20f),
                                        Color.White.copy(alpha = 0.05f),
                                        Color.Transparent,
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.50f,
                                ),
                            )
                        }
                    }
                    else -> {
                        // Style 0 (Default): Cinematic Blur (Gentle ambient glow)
                        // Handled by the ambient glow underlay with cover artwork
                    }
                }
            }
        }

        // Manga & source info
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            if (!isTabletUi) {
                val isSoloCover = isBannerDisabled || effectiveArtworkModel == null
                when {
                    isSoloCover || detailsPageLayout == 0 || detailsPageLayout == 3 -> {
                        // Mode 0: Nuvio Hero / Mode 3: Centered Cover / Any layout when no banner is present -> big solo cover
                        MangaAndSourceTitlesNuvioHero(
                            appBarPadding = appBarPadding,
                            manga = manga,
                            coverModel = effectiveCoverModel,
                            sourceName = sourceName,
                            isStubSource = isStubSource,
                            readingTime = readingTime,
                            isSourceIncognito = isSourceIncognito,
                            doSearch = doSearch,
                            librarySearch = librarySearch,
                            onSourceClick = onSourceClick,
                            onCoverClick = onCoverClick,
                            onCoverLoaded = onCoverLoaded,
                            coverRatio = coverRatio,
                            communityRatings = effectiveRatings,
                            communityRatingFormat = communityRatingFormat,
                            isSoloCover = isSoloCover,
                        )
                    }
                    detailsPageLayout == 1 -> {
                        // Mode 1: Canvas Stack (Banner top, cover neatly below)
                        MangaAndSourceTitlesCanvasStack(
                            appBarPadding = appBarPadding,
                            manga = manga,
                            coverModel = effectiveCoverModel,
                            sourceName = sourceName,
                            isStubSource = isStubSource,
                            readingTime = readingTime,
                            isSourceIncognito = isSourceIncognito,
                            onCoverClick = onCoverClick,
                            doSearch = doSearch,
                            librarySearch = librarySearch,
                            onSourceClick = onSourceClick,
                            onCoverLoaded = onCoverLoaded,
                            coverRatio = coverRatio,
                            usePanoramaCover = usePanoramaCover,
                            topAlignCover = topAlignCover,
                            communityRatings = effectiveRatings,
                            communityRatingFormat = communityRatingFormat,
                        )
                    }
                    else -> {
                        // Mode 2: Feathered Vignette (Full edge-to-edge overlay)
                        MangaAndSourceTitlesSmall(
                            appBarPadding = appBarPadding,
                            manga = manga,
                            coverModel = effectiveCoverModel,
                            sourceName = sourceName,
                            isStubSource = isStubSource,
                            readingTime = readingTime,
                            isSourceIncognito = isSourceIncognito,
                            onCoverClick = onCoverClick,
                            doSearch = doSearch,
                            librarySearch = librarySearch,
                            onSourceClick = onSourceClick,
                            onCoverLoaded = onCoverLoaded,
                            coverRatio = coverRatio,
                            usePanoramaCover = usePanoramaCover,
                            topAlignCover = topAlignCover,
                            communityRatings = effectiveRatings,
                            communityRatingFormat = communityRatingFormat,
                        )
                    }
                }
            } else {
                MangaAndSourceTitlesLarge(
                    appBarPadding = appBarPadding,
                    manga = manga,
                    coverModel = effectiveCoverModel,
                    sourceName = sourceName,
                    isStubSource = isStubSource,
                    readingTime = readingTime,
                    // KMK -->
                    isSourceIncognito = isSourceIncognito,
                    // KMK <--
                    onCoverClick = onCoverClick,
                    doSearch = doSearch,
                    // KMK -->
                    librarySearch = librarySearch,
                    onSourceClick = onSourceClick,
                    onCoverLoaded = onCoverLoaded,
                    coverRatio = coverRatio,
                    usePanoramaCover = usePanoramaCover,
                    // KMK <--
                    communityRatings = effectiveRatings,
                    communityRatingFormat = communityRatingFormat,
                )
            }
        }
    }
}
