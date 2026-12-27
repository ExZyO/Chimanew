// EaZy Nuvio+ / Chimanew
package eu.kanade.presentation.manga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewHomeScreenModel
import eu.kanade.tachiyomi.ui.home.chimanew.ChimanewPreferences
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_MANGA
import eu.kanade.tachiyomi.ui.home.chimanew.data.ArtworkBannerOption
import eu.kanade.tachiyomi.ui.home.chimanew.data.ArtworkCoverOption
import eu.kanade.tachiyomi.ui.home.chimanew.data.ArtworkWaterfallRepository
import eu.kanade.tachiyomi.ui.home.chimanew.data.UnifiedArtwork
import eu.kanade.tachiyomi.util.editCover
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.buffer
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetCustomMangaInfo
import tachiyomi.domain.manga.interactor.SetCustomMangaInfo
import tachiyomi.domain.manga.model.CustomMangaInfo
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState
import tachiyomi.source.local.image.LocalCoverManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Locale

@Composable
fun ArtworkPickerBottomSheet(
    manga: Manga,
    onDismissRequest: () -> Unit,
    onCustomCoverFilePick: () -> Unit,
    onCustomBannerFilePick: () -> Unit = {},
    onCoverUpdated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember { Injekt.get<ChimanewPreferences>() }
    val waterfallRepo = remember { Injekt.get<ArtworkWaterfallRepository>() }

    val customBannerPref = remember(manga.id) { preferences.mangaCustomBannerUrl(manga.id) }
    val customHeroBannerPref = remember(manga.id) { preferences.mangaCustomHeroBannerUrl(manga.id) }
    val bannerFocalXPref = remember(manga.id) { preferences.mangaBannerFocalX(manga.id) }
    val bannerFocalYPref = remember(manga.id) { preferences.mangaBannerFocalY(manga.id) }
    val bannerZoomPref = remember(manga.id) { preferences.mangaBannerZoom(manga.id) }

    val currentCustomBanner by customBannerPref.collectPrefAsState()
    val currentCustomHeroBanner by customHeroBannerPref.collectPrefAsState()
    val savedFocalX by bannerFocalXPref.collectPrefAsState()
    val savedFocalY by bannerFocalYPref.collectPrefAsState()
    val savedZoom by bannerZoomPref.collectPrefAsState()

    val excludedCoversPref = remember(manga.id) { preferences.mangaExcludedCoverSources(manga.id) }
    val excludedBannersPref = remember(manga.id) { preferences.mangaExcludedBannerSources(manga.id) }
    val excludedCovers by excludedCoversPref.collectPrefAsState()
    val excludedBanners by excludedBannersPref.collectPrefAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isApplying by remember { mutableStateOf(false) }
    val initialCached = remember(manga.id) {
        val t = manga.ogTitle ?: manga.title
        waterfallRepo.getCached(t, defaultCoverUrl = manga.thumbnailUrl, mangaId = manga.id)
    }
    var artwork by remember(manga.id) { mutableStateOf(initialCached) }
    val failedCandidateUrls = remember(manga.id) { mutableStateMapOf<String, Boolean>() }

    val fetchArtwork: (Boolean) -> Unit = { force ->
        scope.launch {
            isLoading = true
            withContext(Dispatchers.IO) {
                val trackerManager = Injekt.get<TrackerManager>()
                val getTracks = Injekt.get<GetTracks>()
                val tracks = getTracks.await(manga.id)
                val anilistTrack = tracks.firstOrNull { it.trackerId == trackerManager.aniList.id }
                val kitsuTrack = tracks.firstOrNull { it.trackerId == trackerManager.kitsu.id }
                val malTrack = tracks.firstOrNull { it.trackerId == trackerManager.myAnimeList.id }
                val title = manga.ogTitle ?: manga.title
                val altTitle = if (!manga.ogTitle.isNullOrBlank() && manga.ogTitle != manga.title) manga.title else manga.ogTitle
                val res = waterfallRepo.resolveArtwork(
                    rawTitle = title,
                    anilistRemoteId = anilistTrack?.remoteId?.takeIf { it > 0 },
                    kitsuRemoteId = kitsuTrack?.remoteId?.takeIf { it > 0 },
                    malRemoteId = malTrack?.remoteId?.takeIf { it > 0 },
                    mangaId = manga.id,
                    defaultCoverUrl = manga.thumbnailUrl,
                    forceRefresh = force,
                    altTitle = altTitle,
                    onProgress = { partial ->
                        scope.launch(Dispatchers.Main) {
                            artwork = partial
                        }
                    },
                )
                withContext(Dispatchers.Main) {
                    artwork = res
                }
            }
            isLoading = false
            if (force) {
                failedCandidateUrls.clear()
                context.toast("Artwork refreshed")
            }
        }
    }

    LaunchedEffect(manga.id) {
        fetchArtwork(false)
    }

    val displayedCovers = remember(artwork, excludedCovers) {
        val all = artwork?.allAvailableCovers ?: emptyList()
        if (excludedCovers.contains("ALL")) {
            all.filter { it.source.equals("Default", ignoreCase = true) }
        } else {
            all.filterNot { it.source.uppercase() in excludedCovers }
        }
    }

    val displayedBannerOptions = remember(artwork, excludedBanners) {
        if (excludedBanners.contains("ALL")) {
            emptyList()
        } else {
            val opts = artwork?.bannerOptions?.filterNot { it.source.uppercase() in excludedBanners }
            if (!opts.isNullOrEmpty()) {
                opts
            } else {
                (artwork?.allAvailableBanners ?: emptyList()).map { url ->
                    ArtworkBannerOption(url = url, source = inferBannerSource(url))
                }
            }
        }
    }

    val applyCoverUrl: (String) -> Unit = { coverUrl ->
        scope.launch {
            isApplying = true
            try {
                withContext(Dispatchers.IO) {
                    val fullResUrl = when {
                        coverUrl.contains("uploads.mangadex.org") -> {
                            coverUrl.removeSuffix(".512.jpg").removeSuffix(".256.jpg")
                        }
                        coverUrl.contains("media.kitsu.io") && coverUrl.contains("/large/") -> {
                            coverUrl.replace("/large/", "/original/")
                        }
                        else -> coverUrl
                    }
                    val diskCache = context.imageLoader.diskCache
                    val snapshot = diskCache?.openSnapshot(fullResUrl) ?: diskCache?.openSnapshot(coverUrl)
                    if (diskCache != null && snapshot != null) {
                        try {
                            diskCache.fileSystem.source(snapshot.data).buffer().inputStream().use { stream ->
                                manga.editCover(
                                    coverManager = Injekt.get<LocalCoverManager>(),
                                    stream = stream,
                                    updateManga = Injekt.get<UpdateManga>(),
                                    coverCache = Injekt.get<CoverCache>(),
                                )
                            }
                        } finally {
                            snapshot.close()
                        }
                    } else {
                        val client = Injekt.get<NetworkHelper>().client
                        val response = try {
                            client.newCall(GET(fullResUrl)).awaitSuccess()
                        } catch (_: Exception) {
                            client.newCall(GET(coverUrl)).awaitSuccess()
                        }
                        response.body.byteStream().use { stream ->
                            manga.editCover(
                                coverManager = Injekt.get<LocalCoverManager>(),
                                stream = stream,
                                updateManga = Injekt.get<UpdateManga>(),
                                coverCache = Injekt.get<CoverCache>(),
                            )
                        }
                    }
                    val getCustomMangaInfo = Injekt.get<GetCustomMangaInfo>()
                    val setCustomMangaInfo = Injekt.get<SetCustomMangaInfo>()
                    val currentInfo = getCustomMangaInfo.get(manga.id)
                    val previousCustomCoverUrl = currentInfo?.thumbnailUrl
                    setCustomMangaInfo.set(
                        currentInfo?.copy(thumbnailUrl = fullResUrl)
                            ?: CustomMangaInfo(id = manga.id, title = null, thumbnailUrl = fullResUrl),
                    )
                    eu.kanade.tachiyomi.ui.home.chimanew.data.ChimanewArtworkCleanup.evictReplacedArtwork(
                        context = context,
                        oldUrl = previousCustomCoverUrl,
                        newUrl = fullResUrl,
                        preserveUrls = setOfNotNull(manga.ogThumbnailUrl),
                    )
                }
                context.imageLoader.memoryCache?.clear()
                ChimanewHomeScreenModel.triggerRefresh()
                context.toast(context.stringResource(MR.strings.pref_chimanew_artwork_picker_cover_applied))
                onCoverUpdated()
            } catch (e: Exception) {
                logcat(throwable = e) { "Failed to set custom cover from URL: $coverUrl" }
                context.toast("Failed to apply cover")
            } finally {
                isApplying = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(MR.strings.pref_chimanew_artwork_picker_title),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                            ),
                        )
                        Text(
                            text = manga.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { fetchArtwork(true) },
                        enabled = !isLoading,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh artwork",
                        )
                    }
                    IconButton(onClick = onDismissRequest) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(MR.strings.action_close),
                        )
                    }
                }

                // Tab bar with live counts
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary,
                    indicator = { tabPositions ->
                        if (selectedTab < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            val base = stringResource(MR.strings.pref_chimanew_artwork_picker_covers_tab)
                            Text(
                                text = if (displayedCovers.isNotEmpty()) "$base (${displayedCovers.size})" else base,
                                fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            val base = stringResource(MR.strings.pref_chimanew_artwork_picker_banners_tab)
                            Text(
                                text = if (displayedBannerOptions.isNotEmpty()) "$base (${displayedBannerOptions.size})" else base,
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        },
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = {
                            Text(
                                text = "Exclusions",
                                fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        },
                    )
                }

                if (isLoading && artwork != null) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (isLoading && artwork == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 3.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(MR.strings.pref_chimanew_artwork_picker_fetching),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    when (selectedTab) {
                        0 -> {
                            CoversTabContent(
                                covers = displayedCovers,
                                isApplying = isApplying,
                                failedUrls = failedCandidateUrls,
                                excludedAll = excludedCovers.contains("ALL"),
                                onApplyCover = applyCoverUrl,
                                onResetCover = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            val coverCache = Injekt.get<CoverCache>()
                                            val updateManga = Injekt.get<UpdateManga>()
                                            val getCustomMangaInfo = Injekt.get<GetCustomMangaInfo>()
                                            val setCustomMangaInfo = Injekt.get<SetCustomMangaInfo>()
                                            val currentInfo = getCustomMangaInfo.get(manga.id)
                                            val previousCustomCoverUrl = currentInfo?.thumbnailUrl
                                            coverCache.deleteCustomCover(manga.id)
                                            if (currentInfo != null && currentInfo.thumbnailUrl != null) {
                                                setCustomMangaInfo.set(currentInfo.copy(thumbnailUrl = null))
                                            }
                                            eu.kanade.tachiyomi.ui.home.chimanew.data.ChimanewArtworkCleanup.evictReplacedArtwork(
                                                context = context,
                                                oldUrl = previousCustomCoverUrl,
                                                preserveUrls = setOfNotNull(manga.ogThumbnailUrl),
                                            )
                                            updateManga.awaitUpdateCoverLastModified(manga.id)
                                        }
                                        context.imageLoader.memoryCache?.clear()
                                        ChimanewHomeScreenModel.triggerRefresh()
                                        context.toast(context.stringResource(MR.strings.pref_chimanew_artwork_picker_reset_cover))
                                        onCoverUpdated()
                                    }
                                },
                                onCustomCoverFilePick = onCustomCoverFilePick,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        1 -> {
                            val activePreviewBannerModel: Any? = when {
                                currentCustomBanner == "COVER" -> manga
                                currentCustomBanner.isNotBlank() && currentCustomBanner != "NONE" -> currentCustomBanner
                                !artwork?.bannerUrl.isNullOrBlank() -> artwork!!.bannerUrl!!
                                displayedBannerOptions.isNotEmpty() -> displayedBannerOptions.first().url
                                else -> manga
                            }
                            BannersTabContent(
                                banners = displayedBannerOptions,
                                activePreviewBannerModel = activePreviewBannerModel,
                                currentCustomBanner = currentCustomBanner,
                                currentCustomHeroBanner = currentCustomHeroBanner,
                                savedFocalX = savedFocalX,
                                savedFocalY = savedFocalY,
                                savedZoom = savedZoom,
                                failedUrls = failedCandidateUrls,
                                excludedAll = excludedBanners.contains("ALL"),
                                onSelectBanner = { bannerUrl ->
                                    val previousBanner = currentCustomBanner
                                    customBannerPref.set(bannerUrl)
                                    eu.kanade.tachiyomi.ui.home.chimanew.data.ChimanewArtworkCleanup.evictReplacedArtwork(
                                        context = context,
                                        oldUrl = previousBanner,
                                        newUrl = bannerUrl,
                                        preserveUrls = setOfNotNull(currentCustomHeroBanner, manga.ogThumbnailUrl),
                                    )
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            Injekt.get<UpdateManga>().awaitUpdateCoverLastModified(manga.id)
                                        }
                                    }
                                    context.imageLoader.memoryCache?.clear()
                                    ChimanewHomeScreenModel.notifyBannerUpdated(manga.id, bannerUrl, MEDIA_TYPE_MANGA)
                                    context.toast(context.stringResource(MR.strings.pref_chimanew_artwork_picker_banner_applied))
                                    onCoverUpdated()
                                },
                                onSelectHeroBanner = { bannerUrl ->
                                    val previousHeroBanner = currentCustomHeroBanner
                                    customHeroBannerPref.set(bannerUrl)
                                    eu.kanade.tachiyomi.ui.home.chimanew.data.ChimanewArtworkCleanup.evictReplacedArtwork(
                                        context = context,
                                        oldUrl = previousHeroBanner,
                                        newUrl = bannerUrl,
                                        preserveUrls = setOfNotNull(currentCustomBanner, manga.ogThumbnailUrl),
                                    )
                                    context.imageLoader.memoryCache?.clear()
                                    ChimanewHomeScreenModel.notifyBannerUpdated(manga.id, bannerUrl, MEDIA_TYPE_MANGA)
                                    context.toast("Hero banner applied")
                                    onCoverUpdated()
                                },
                                onApplyFraming = { fx, fy, zoom ->
                                    bannerFocalXPref.set(fx.coerceIn(-1f, 1f))
                                    bannerFocalYPref.set(fy.coerceIn(-1f, 1f))
                                    bannerZoomPref.set(zoom.coerceIn(1f, 2.5f))
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            Injekt.get<UpdateManga>().awaitUpdateCoverLastModified(manga.id)
                                        }
                                    }
                                    ChimanewHomeScreenModel.triggerRefresh()
                                    context.toast("Banner framing saved")
                                    onCoverUpdated()
                                },
                                onResetBanner = {
                                    val previousBanner = currentCustomBanner
                                    val previousHeroBanner = currentCustomHeroBanner
                                    customBannerPref.delete()
                                    customHeroBannerPref.delete()
                                    bannerFocalXPref.delete()
                                    bannerFocalYPref.delete()
                                    bannerZoomPref.delete()
                                    eu.kanade.tachiyomi.ui.home.chimanew.data.ChimanewArtworkCleanup.evictReplacedArtwork(
                                        context = context,
                                        oldUrl = previousBanner,
                                        preserveUrls = setOfNotNull(manga.ogThumbnailUrl),
                                    )
                                    eu.kanade.tachiyomi.ui.home.chimanew.data.ChimanewArtworkCleanup.evictReplacedArtwork(
                                        context = context,
                                        oldUrl = previousHeroBanner,
                                        preserveUrls = setOfNotNull(manga.ogThumbnailUrl),
                                    )
                                    eu.kanade.tachiyomi.ui.home.chimanew.data.ChimanewArtworkCleanup.deleteOwnedCustomBannerIfUnreferenced(
                                        context = context,
                                        fileName = "manga_${manga.id}.jpg",
                                    )
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            Injekt.get<UpdateManga>().awaitUpdateCoverLastModified(manga.id)
                                        }
                                    }
                                    context.imageLoader.memoryCache?.clear()
                                    ChimanewHomeScreenModel.notifyBannerUpdated(manga.id, null, MEDIA_TYPE_MANGA)
                                    context.toast(context.stringResource(MR.strings.pref_chimanew_artwork_picker_reset_banner))
                                    onCoverUpdated()
                                },
                                onCustomBannerFilePick = onCustomBannerFilePick,
                                onToggleDisableBanner = {
                                    if (currentCustomBanner == "NONE" || excludedBanners.contains("ALL")) {
                                        if (currentCustomBanner == "NONE") customBannerPref.delete()
                                        val current = excludedBanners.toMutableSet().apply { remove("ALL") }
                                        excludedBannersPref.set(current)
                                        context.toast("Banner enabled")
                                    } else {
                                        val previousBanner = currentCustomBanner
                                        customBannerPref.set("NONE")
                                        eu.kanade.tachiyomi.ui.home.chimanew.data.ChimanewArtworkCleanup.evictReplacedArtwork(
                                            context = context,
                                            oldUrl = previousBanner,
                                            preserveUrls = setOfNotNull(currentCustomHeroBanner, manga.ogThumbnailUrl),
                                        )
                                        context.toast("Banner disabled for this entry")
                                    }
                                    context.imageLoader.memoryCache?.clear()
                                    ChimanewHomeScreenModel.notifyBannerUpdated(manga.id, null, MEDIA_TYPE_MANGA)
                                    onCoverUpdated()
                                },
                                isBannerDisabled = currentCustomBanner == "NONE" || excludedBanners.contains("ALL"),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        2 -> {
                            ArtworkExclusionsTabContent(
                                mangaId = manga.id,
                                preferences = preferences,
                                onExclusionsChanged = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            Injekt.get<UpdateManga>().awaitUpdateCoverLastModified(manga.id)
                                        }
                                    }
                                    fetchArtwork(false)
                                    context.imageLoader.memoryCache?.clear()
                                    ChimanewHomeScreenModel.triggerRefresh()
                                    onCoverUpdated()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun inferBannerSource(url: String): String = when {
    url.contains("kitsu", ignoreCase = true) -> "Kitsu"
    url.contains("pstatic", ignoreCase = true) || url.contains("naver", ignoreCase = true) -> "Naver"
    url.contains("kkmh", ignoreCase = true) || url.contains("kuaikan", ignoreCase = true) -> "Kuaikan"
    url.contains("bgm.tv", ignoreCase = true) || url.contains("bangumi", ignoreCase = true) -> "Bangumi"
    url.contains("anilist", ignoreCase = true) -> "AniList"
    else -> "Artwork"
}

@Composable
private fun CoversTabContent(
    covers: List<ArtworkCoverOption>,
    isApplying: Boolean,
    failedUrls: MutableMap<String, Boolean>,
    excludedAll: Boolean,
    onApplyCover: (String) -> Unit,
    onResetCover: () -> Unit,
    onCustomCoverFilePick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showDirectUrl by remember { mutableStateOf(false) }
    var directUrlText by remember { mutableStateOf("") }

    val latestMdCover = remember(covers) {
        covers.filter { it.source.equals("MangaDex", ignoreCase = true) }
            .mapNotNull { option ->
                val volStr = option.subtitle?.substringAfter("Vol. ")?.substringBefore(" ")?.trim()
                val volNum = volStr?.toDoubleOrNull()
                if (volNum != null) volNum to option else null
            }
            .maxByOrNull { it.first }?.second
            ?: covers.firstOrNull { it.source.equals("MangaDex", ignoreCase = true) }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Quick Actions strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (latestMdCover != null) {
                Button(
                    onClick = { onApplyCover(latestMdCover.url) },
                    enabled = !isApplying,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.Photo, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = latestMdCover.subtitle?.takeIf { it.isNotBlank() } ?: "Latest MD Vol",
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
            FilledTonalButton(
                onClick = onCustomCoverFilePick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pick File", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { showDirectUrl = !showDirectUrl },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Paste URL", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onResetCover,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reset Cover", fontSize = 12.sp)
            }
        }

        if (showDirectUrl) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = directUrlText,
                    onValueChange = { directUrlText = it },
                    placeholder = { Text("https://.../cover.jpg", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val trimmed = directUrlText.trim()
                        if (trimmed.isNotBlank()) {
                            onApplyCover(trimmed)
                            showDirectUrl = false
                        }
                    },
                    enabled = directUrlText.isNotBlank() && !isApplying,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Apply", fontSize = 12.sp)
                }
            }
        }

        if (covers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Photo,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(48.dp),
                    )
                    Text(
                        text = if (excludedAll) {
                            "All remote cover sources are excluded for this entry."
                        } else {
                            stringResource(MR.strings.pref_chimanew_artwork_picker_no_art)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                items(covers, key = { it.url }) { item ->
                    val isFailed = failedUrls[item.url] == true
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isApplying) {
                                if (isFailed) {
                                    context.toast("This image could not be loaded")
                                } else {
                                    onApplyCover(item.url)
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        ),
                        border = CardDefaults.outlinedCardBorder(),
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)),
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(item.url)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    onError = { failedUrls[item.url] = true },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(if (isFailed) 0.35f else 1f),
                                )
                                if (isFailed) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Unavailable",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.copy(alpha = 0.75f),
                                        )
                                    }
                                }
                                // Source badge
                                Box(
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .align(Alignment.TopStart)
                                        .background(
                                            color = Color.Black.copy(alpha = 0.74f),
                                            shape = RoundedCornerShape(999.dp),
                                        )
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = item.source,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                }
                            }
                            if (!item.subtitle.isNullOrBlank()) {
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BannersTabContent(
    banners: List<ArtworkBannerOption>,
    activePreviewBannerModel: Any?,
    currentCustomBanner: String,
    currentCustomHeroBanner: String,
    savedFocalX: Float,
    savedFocalY: Float,
    savedZoom: Float,
    failedUrls: MutableMap<String, Boolean>,
    excludedAll: Boolean,
    onSelectBanner: (String) -> Unit,
    onSelectHeroBanner: (String) -> Unit,
    onApplyFraming: (Float, Float, Float) -> Unit,
    onResetBanner: () -> Unit,
    onCustomBannerFilePick: () -> Unit,
    onToggleDisableBanner: () -> Unit,
    isBannerDisabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bannerListState = rememberLazyListState()
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp.coerceAtLeast(320)
    val detailsHeroAspect = (screenWidthDp.toFloat() / 360f).coerceIn(0.95f, 2.2f)
    val homeHeroAspect = (screenWidthDp.toFloat() / 472f).coerceIn(0.75f, 1.8f)

    var showFramingEditor by remember { mutableStateOf(false) }
    var showDirectUrl by remember { mutableStateOf(false) }
    var directUrlText by remember { mutableStateOf("") }
    var aspectMode by remember { mutableStateOf("DETAILS") }
    var showFineTuneSliders by remember { mutableStateOf(false) }

    var draftFocalX by remember(savedFocalX) { mutableFloatStateOf(savedFocalX.coerceIn(-1f, 1f)) }
    var draftFocalY by remember(savedFocalY) { mutableFloatStateOf(savedFocalY.coerceIn(-1f, 1f)) }
    var draftZoom by remember(savedZoom) { mutableFloatStateOf(savedZoom.coerceIn(1f, 2.5f)) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    LazyColumn(
        state = bannerListState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        // Action controls strip
        item(key = "banner_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showFramingEditor) {
                    Button(
                        onClick = { showFramingEditor = false },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reframing", fontSize = 12.sp)
                    }
                } else {
                    FilledTonalButton(
                        onClick = { showFramingEditor = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reposition", fontSize = 12.sp)
                    }
                }
                OutlinedButton(
                    onClick = onCustomBannerFilePick,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pick File", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { showDirectUrl = !showDirectUrl },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Paste URL", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { onSelectBanner("COVER") },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.Photo, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (currentCustomBanner == "COVER") "Cover Active" else "Use Cover", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onToggleDisableBanner,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isBannerDisabled) "Enable" else "Disable", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        draftFocalX = 0f
                        draftFocalY = 0f
                        draftZoom = 1f
                        onResetBanner()
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset Auto", fontSize = 12.sp)
                }
            }
        }

        // Direct URL paste row
        if (showDirectUrl) {
            item(key = "banner_direct_url") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = directUrlText,
                        onValueChange = { directUrlText = it },
                        placeholder = { Text("https://.../banner.jpg", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val trimmed = directUrlText.trim()
                            if (trimmed.isNotBlank()) {
                                onSelectBanner(trimmed)
                                showDirectUrl = false
                            }
                        },
                        enabled = directUrlText.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Apply", fontSize = 12.sp)
                    }
                }
            }
        }

        // Interactive Pinch & Drag Banner Reposition / Zoom Editor (OmniTrack parity)
        if (showFramingEditor) {
            item(key = "banner_framing_editor") {
                val previewAspect = when (aspectMode) {
                    "HOME" -> homeHeroAspect
                    "CINEMA" -> 16f / 9f
                    else -> detailsHeroAspect
                }
                val aspectCaption = when (aspectMode) {
                    "HOME" -> "Matches Home Hero"
                    "CINEMA" -> "Matches Cinema 16:9"
                    else -> "Matches Details Hero"
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Aspect ratio preset selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "DETAILS" to "Details Hero",
                                "HOME" to "Home Hero",
                                "CINEMA" to "Cinema 16:9",
                            ).forEach { (key, label) ->
                                val selected = aspectMode == key
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (selected) primaryColor.copy(alpha = 0.18f)
                                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) primaryColor else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(8.dp),
                                        )
                                        .clickable { aspectMode = key }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        // Live Pinch & Drag Preview Box
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(previewAspect)
                                .heightIn(max = 320.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clipToBounds()
                                .background(Color.Black)
                                .border(1.5.dp, primaryColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        do {
                                            val event = awaitPointerEvent()
                                            val zoomChange = event.calculateZoom()
                                            val pan = event.calculatePan()
                                            if (zoomChange != 1f || pan != Offset.Zero) {
                                                val nextZoom = (draftZoom * zoomChange).coerceIn(1f, 2.5f)
                                                val w = size.width.toFloat().coerceAtLeast(1f)
                                                val h = size.height.toFloat().coerceAtLeast(1f)
                                                val effZoom = nextZoom.coerceAtLeast(1f)
                                                val sens = 1.8f / effZoom
                                                draftZoom = nextZoom
                                                draftFocalX = (draftFocalX - (pan.x / w) * sens).coerceIn(-1f, 1f)
                                                draftFocalY = (draftFocalY - (pan.y / h) * sens).coerceIn(-1f, 1f)
                                            }
                                            event.changes.forEach { it.consume() }
                                        } while (event.changes.any { it.pressed })
                                    }
                                },
                        ) {
                            if (activePreviewBannerModel != null) {
                                AsyncImage(
                                    model = activePreviewBannerModel,
                                    contentDescription = "Banner Framing Preview",
                                    contentScale = ContentScale.Crop,
                                    alignment = BiasAlignment(draftFocalX.coerceIn(-1f, 1f), draftFocalY.coerceIn(-1f, 1f)),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            val fx = draftFocalX.coerceIn(-1f, 1f)
                                            val fy = draftFocalY.coerceIn(-1f, 1f)
                                            val effZoom = draftZoom.coerceIn(1f, 2.5f)
                                            scaleX = effZoom
                                            scaleY = effZoom
                                            translationX = -fx * size.width * (effZoom - 1f) * 0.5f
                                            translationY = -fy * size.height * (effZoom - 1f) * 0.5f
                                        },
                                )
                            }
                            // Bottom safe-zone scrim hint matching real Hero fade
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f)),
                                        ),
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.78f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = "Pinch & drag · ${String.format(Locale.US, "%.1fx", draftZoom)} · $aspectCaption",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Collapsible fine-tune X / Y / Zoom sliders & quick snaps
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showFineTuneSliders = !showFineTuneSliders }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (showFineTuneSliders) "Hide fine-tune sliders" else "Fine-tune X / Y / Zoom & quick snaps",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryColor,
                            )
                            Text(
                                text = if (showFineTuneSliders) "▲" else "▼",
                                fontSize = 10.sp,
                                color = primaryColor,
                            )
                        }

                        if (showFineTuneSliders) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("X", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = primaryColor, modifier = Modifier.width(16.dp))
                                Slider(
                                    value = draftFocalX,
                                    onValueChange = { draftFocalX = it },
                                    valueRange = -1f..1f,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("Y", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = primaryColor, modifier = Modifier.width(16.dp))
                                Slider(
                                    value = draftFocalY,
                                    onValueChange = { draftFocalY = it },
                                    valueRange = -1f..1f,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Zoom", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Slider(
                                    value = draftZoom,
                                    onValueChange = { draftZoom = it },
                                    valueRange = 1f..2.5f,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1fx", draftZoom),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryColor,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    "Left" to Triple(-1f, draftFocalY, draftZoom),
                                    "Center" to Triple(0f, 0f, draftZoom),
                                    "Right" to Triple(1f, draftFocalY, draftZoom),
                                    "Top" to Triple(draftFocalX, -1f, draftZoom),
                                    "Bottom" to Triple(draftFocalX, 1f, draftZoom),
                                ).forEach { (label, target) ->
                                    OutlinedButton(
                                        onClick = {
                                            draftFocalX = target.first
                                            draftFocalY = target.second
                                            draftZoom = target.third
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(label, fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        // Reset & Apply Framing actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    draftFocalX = 0f
                                    draftFocalY = 0f
                                    draftZoom = 1f
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Reset", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    onApplyFraming(draftFocalX, draftFocalY, draftZoom)
                                    showFramingEditor = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1.6f),
                            ) {
                                Text("Apply Framing", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (showFramingEditor && banners.isNotEmpty()) {
            item(key = "reframe_hint") {
                Text(
                    text = "Tap any banner below to preview and reposition it above",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryColor,
                )
            }
        }

        if (banners.isEmpty()) {
            item(key = "banner_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (excludedAll) {
                            "All remote banner sources are excluded for this entry."
                        } else {
                            "No landscape banners found online. You can use Pick File, Paste URL, or Use Cover."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        } else {
            items(banners, key = { it.url }) { option ->
                val bannerUrl = option.url
                val isDetails = currentCustomBanner == bannerUrl
                val isHero = currentCustomHeroBanner == bannerUrl
                val isSelected = isDetails || isHero
                val isFailed = failedUrls[bannerUrl] == true

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (isFailed) {
                                context.toast("This banner could not be loaded")
                            } else {
                                onSelectBanner(bannerUrl)
                                if (showFramingEditor) {
                                    draftFocalX = 0f
                                    draftFocalY = 0f
                                    draftZoom = 1f
                                    scope.launch { bannerListState.animateScrollToItem(1) }
                                }
                            }
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ),
                    border = if (isSelected) {
                        BorderStroke(2.dp, primaryColor)
                    } else {
                        CardDefaults.outlinedCardBorder()
                    },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 7.5f),
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(bannerUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            onError = { failedUrls[bannerUrl] = true },
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (isFailed) 0.35f else 1f),
                        )
                        if (isFailed) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Unavailable",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.75f),
                                )
                            }
                        }

                        // Source badge top-start
                        Box(
                            modifier = Modifier
                                .padding(8.dp)
                                .align(Alignment.TopStart)
                                .background(
                                    color = Color.Black.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = option.source,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }

                        // Selected indicator top-end
                        if (isDetails || isHero) {
                            Box(
                                modifier = Modifier
                                    .padding(8.dp)
                                    .align(Alignment.TopEnd)
                                    .background(
                                        color = primaryColor,
                                        shape = RoundedCornerShape(999.dp),
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = onPrimaryColor,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = when {
                                            isDetails && isHero -> "Details & Hero"
                                            isDetails -> "Details"
                                            else -> "Hero Carousel"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = onPrimaryColor,
                                    )
                                }
                            }
                        }

                        // Bottom action bar: Apply to Details / Apply to Hero
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                                    ),
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = { onSelectBanner(bannerUrl) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                                ) {
                                    Text("Apply to Details", fontSize = 11.sp)
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                TextButton(
                                    onClick = { onSelectHeroBanner(bannerUrl) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                                ) {
                                    Text("Apply to Hero", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtworkExclusionsTabContent(
    mangaId: Long,
    preferences: ChimanewPreferences,
    onExclusionsChanged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coverExclusionsPref = remember(mangaId) { preferences.mangaExcludedCoverSources(mangaId) }
    val bannerExclusionsPref = remember(mangaId) { preferences.mangaExcludedBannerSources(mangaId) }

    val excludedCovers by coverExclusionsPref.collectPrefAsState()
    val excludedBanners by bannerExclusionsPref.collectPrefAsState()

    val coverProviders = listOf(
        "ALL" to "Mute All Remote Cover Sources (Default only)",
        "ANILIST" to "AniList",
        "KITSU" to "Kitsu",
        "MANGADEX" to "MangaDex",
        "NAVER" to "Naver Webtoon",
        "KUAIKAN" to "Kuaikan Manhua",
        "BANGUMI" to "Bangumi",
        "BOOKWALKER" to "BookWalker",
    )

    val bannerProviders = listOf(
        "ALL" to "Mute All Remote Banner Sources (No banner)",
        "ANILIST" to "AniList",
        "KITSU" to "Kitsu",
        "NAVER" to "Naver Webtoon",
        "KUAIKAN" to "Kuaikan Manhua",
        "BANGUMI" to "Bangumi",
    )

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = "Cover / Poster Sources",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
            )
            Text(
                text = "Toggle off any provider to hide its covers for this entry.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        items(coverProviders, key = { "cover_${it.first}" }) { (id, label) ->
            val allExcluded = excludedCovers.contains("ALL")
            val isMasterAll = id == "ALL"
            val isEnabledForEntry = if (isMasterAll) allExcluded else (!allExcluded && !excludedCovers.contains(id))
            val rowClickable = isMasterAll || !allExcluded

            val toggle: () -> Unit = {
                val current = excludedCovers.toMutableSet()
                if (isMasterAll) {
                    if (current.contains("ALL")) current.remove("ALL") else {
                        current.clear()
                        current.add("ALL")
                    }
                } else {
                    if (current.contains(id)) current.remove(id) else current.add(id)
                }
                coverExclusionsPref.set(current)
                onExclusionsChanged()
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = rowClickable, onClick = toggle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isMasterAll) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (rowClickable) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = isEnabledForEntry,
                        enabled = rowClickable,
                        onCheckedChange = { toggle() },
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Landscape Banner Sources",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
            )
            Text(
                text = "Toggle off any provider to hide its banners for this entry.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        items(bannerProviders, key = { "banner_${it.first}" }) { (id, label) ->
            val allExcluded = excludedBanners.contains("ALL")
            val isMasterAll = id == "ALL"
            val isEnabledForEntry = if (isMasterAll) allExcluded else (!allExcluded && !excludedBanners.contains(id))
            val rowClickable = isMasterAll || !allExcluded

            val toggle: () -> Unit = {
                val current = excludedBanners.toMutableSet()
                if (isMasterAll) {
                    if (current.contains("ALL")) current.remove("ALL") else {
                        current.clear()
                        current.add("ALL")
                    }
                } else {
                    if (current.contains(id)) current.remove(id) else current.add(id)
                }
                bannerExclusionsPref.set(current)
                onExclusionsChanged()
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = rowClickable, onClick = toggle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isMasterAll) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (rowClickable) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = isEnabledForEntry,
                        enabled = rowClickable,
                        onCheckedChange = { toggle() },
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
