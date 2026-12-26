// EaZy Nuvio+ / Chimanew: Pixel-identical sibling swipe preview UI
package eu.kanade.tachiyomi.ui.home.chimanew.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Scale
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.manga.components.ChapterHeader
import eu.kanade.presentation.manga.components.ExpandableMangaDescription
import eu.kanade.presentation.manga.components.MangaActionRow
import eu.kanade.presentation.manga.components.MangaAndSourceTitlesNuvioHero
import eu.kanade.presentation.manga.components.MangaContentInfo
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.manga.components.OutlinedButtonWithArrow
import eu.kanade.presentation.theme.TachiyomiTheme
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_ANIME
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_MANGA
import eu.kanade.tachiyomi.ui.home.chimanew.data.ArtworkWaterfallRepository
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Seamless zero-flash fallback host shown only if a Details screen is opened before preload finishes.
 */
@Composable
fun SiblingDetailPreviewHost(
    entry: SiblingEntryPreview,
) {
    val context = LocalContext.current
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
        resolveSiblingArt(
            context,
            entry,
            chimanewPreferences,
            waterfallRepo,
            useAnilistArtwork,
            detailsPageLayout,
            detailsBackdropArtwork,
            detailsAllowCoverFallback,
        )
    }

    SiblingDetailPreviewCard(
        entry = entry,
        art = art,
        backgroundMode = backgroundMode,
        communityRatingFormat = if (showCommunityRatings && showRatingsInDetails) communityRatingFormat else -1,
    )
}

@Composable
internal fun SiblingDetailPreviewCard(
    entry: SiblingEntryPreview,
    art: ResolvedSiblingArt,
    backgroundMode: Int,
    communityRatingFormat: Int,
) {
    val context = LocalContext.current
    val isTransparentCanvas = backgroundMode == 0 || backgroundMode == 1
    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val themeCoverBased by uiPreferences.themeCoverBased().collectAsState()
    val mergeInOverflow by uiPreferences.mergeInOverflow().collectAsState()
    val recommendsInOverflow by uiPreferences.recommendsInOverflow().collectAsState()
    val appBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp
    val effectiveRatings = if (communityRatingFormat >= 0) art.communityRatings else emptyList()
    val coverRatio = remember { mutableFloatStateOf(0.67f) }

    val blurredImage = if (backgroundMode == 0) {
        rememberArtworkBackdrop(
            model = art.backdropModel,
            cacheKey = art.backdropKey,
            enabled = true,
        )
    } else null

    val backdropState = remember(backgroundMode, blurredImage) {
        DetailsBackdropState(
            mode = backgroundMode,
            blurredImage = blurredImage,
            dominantColor = null,
        )
    }

    TachiyomiTheme(
        seedColor = art.seedColor.takeIf { themeCoverBased },
    ) {
        val backgroundColor = MaterialTheme.colorScheme.background
        CompositionLocalProvider(LocalDetailsBackdropState provides backdropState) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (backgroundMode) {
                0 -> ArtworkBackdrop(image = blurredImage)
                1 -> CoverGlowBox(
                    model = art.coverModel ?: art.backdropModel,
                    cacheKey = art.backdropKey,
                    modifier = Modifier.fillMaxSize(),
                ) {}
                else -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(backgroundColor),
                )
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

                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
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
                            MangaCover.Book(
                                modifier = Modifier
                                    .width(120.dp)
                                    .shadow(18.dp, coverShape),
                                shape = coverShape,
                                data = ImageRequest.Builder(context)
                                    .data(art.coverModel)
                                    .crossfade(false)
                                    .build(),
                                contentDescription = "",
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                MangaContentInfo(
                                    title = art.title,
                                    author = art.author,
                                    artist = art.artist,
                                    status = art.status,
                                    sourceName = art.sourceName,
                                    isStubSource = art.isStubSource,
                                    readingTime = art.readingTime,
                                    isSourceIncognito = art.isSourceIncognito,
                                    doSearch = { _, _ -> },
                                    librarySearch = {},
                                    onSourceClick = {},
                                    communityRatings = effectiveRatings,
                                    communityRatingFormat = if (communityRatingFormat >= 0) communityRatingFormat else 0,
                                )
                            }
                        }
                    }
                } else {
                    // Exact real solo-cover hero matching MangaInfoHeader 1:1
                    MangaAndSourceTitlesNuvioHero(
                        appBarPadding = appBarPadding,
                        manga = art.mangaForHero,
                        coverModel = art.coverModel ?: art.mangaForHero,
                        sourceName = art.sourceName,
                        isStubSource = art.isStubSource,
                        readingTime = art.readingTime,
                        isSourceIncognito = art.isSourceIncognito,
                        doSearch = { _, _ -> },
                        librarySearch = {},
                        onSourceClick = {},
                        onCoverClick = {},
                        onCoverLoaded = {},
                        coverRatio = coverRatio,
                        communityRatings = effectiveRatings,
                        communityRatingFormat = if (communityRatingFormat >= 0) communityRatingFormat else 0,
                        isSoloCover = true,
                    )
                }

                // Exact real 5-button action row (real Interval status + Merge)
                MangaActionRow(
                    favorite = art.favorite,
                    trackingCount = art.trackingCount,
                    nextUpdate = art.expectedNextUpdate,
                    isUserIntervalMode = art.fetchInterval < 0,
                    onAddToLibraryClicked = {},
                    onWebViewClicked = {},
                    onWebViewLongClicked = null,
                    onTrackingClicked = {},
                    onEditIntervalClicked = {},
                    onEditCategory = {},
                    onMergeClicked = if (entry.mediaType == MEDIA_TYPE_MANGA && !mergeInOverflow) ({}) else null,
                    status = art.status,
                    interval = art.fetchInterval,
                )

                // Exact real Markdown description + expand chevron + TagsChip LazyRow
                ExpandableMangaDescription(
                    defaultExpandState = false,
                    description = art.description,
                    tagsProvider = { art.genres },
                    notes = art.notes,
                    onTagSearch = {},
                    onCopyTagToClipboard = {},
                    onEditNotes = {},
                    searchMetadataChips = null,
                    doSearch = { _, _ -> },
                )

                // Exact real "See Recommendations" button when shown inline
                if (!recommendsInOverflow) {
                    OutlinedButtonWithArrow(
                        text = stringResource(SYMR.strings.az_recommends),
                        onClick = {},
                    )
                }

                // Exact real Chapter / Episode header count
                if (art.distinctCount != null) {
                    if (entry.mediaType == MEDIA_TYPE_ANIME) {
                        val label = if (art.distinctCount == 1) "1 episode" else "${art.distinctCount} episodes"
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    } else {
                        ChapterHeader(
                            enabled = false,
                            chapterCount = art.distinctCount,
                            missingChapterCount = 0,
                            onClick = {},
                        )
                    }
                }

                // Real preloaded filtered & sorted chapter/episode rows
                art.previewItems.forEach { (itemName, scanlator) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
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

            // Matching transparent TopBar icons so nothing pops in after swipe release
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(64.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                listOf(
                    Icons.Outlined.Download,
                    Icons.Outlined.FilterList,
                    Icons.Outlined.MoreVert,
                ).forEach { icon ->
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Matching bottom-right Start / Resume FAB
            if (art.hasUnread) {
                SmallExtendedFloatingActionButton(
                    text = {
                        Text(
                            text = stringResource(if (art.isStarted) MR.strings.action_resume else MR.strings.action_start),
                        )
                    },
                    icon = { Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null) },
                    onClick = {},
                    expanded = true,
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(16.dp),
                )
            }
        }
        }
    }
}
