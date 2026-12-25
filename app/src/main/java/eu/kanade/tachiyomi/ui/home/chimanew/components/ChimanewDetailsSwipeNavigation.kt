// EaZy Nuvio+ / Chimanew
package eu.kanade.tachiyomi.ui.home.chimanew.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Lightweight ordered sibling-entry list captured when opening Details from Home or Library.
 * Enables smooth left/right swipe switching across entries without piling up the Back stack.
 */
object ChimanewDetailsNavigationContext {
    @Volatile
    private var mangaIds: List<Long> = emptyList()

    @Volatile
    private var animeIds: List<Long> = emptyList()

    fun setMangaList(ids: List<Long>) {
        mangaIds = ids.distinct()
    }

    fun setAnimeList(ids: List<Long>) {
        animeIds = ids.distinct()
    }

    fun adjacentManga(currentId: Long): Pair<Long?, Long?> {
        val list = mangaIds
        val idx = list.indexOf(currentId)
        if (idx < 0 || list.size <= 1) return null to null
        val prev = list.getOrNull(idx - 1)
        val next = list.getOrNull(idx + 1)
        return prev to next
    }

    fun adjacentAnime(currentId: Long): Pair<Long?, Long?> {
        val list = animeIds
        val idx = list.indexOf(currentId)
        if (idx < 0 || list.size <= 1) return null to null
        val prev = list.getOrNull(idx - 1)
        val next = list.getOrNull(idx + 1)
        return prev to next
    }
}

/**
 * Wraps ONLY the Details page header/hero/info block above the chapter list so horizontal swipes
 * switch cleanly between sibling entries and can NEVER accidentally trigger chapter swipe actions.
 */
@Composable
fun DetailsHeaderSwipeBox(
    hasPrevious: Boolean,
    hasNext: Boolean,
    onNavigatePrevious: () -> Unit,
    onNavigateNext: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!hasPrevious && !hasNext) {
        Box(modifier = modifier.fillMaxWidth()) {
            content()
        }
        return
    }

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }
    val commitThresholdPx = remember(density) { with(density) { 88.dp.toPx() } }
    val maxPullPx = remember(density) { with(density) { 148.dp.toPx() } }
    var crossedThreshold by remember { mutableStateOf(false) }

    val latestHasPrev by rememberUpdatedState(hasPrevious)
    val latestHasNext by rememberUpdatedState(hasNext)
    val latestOnPrev by rememberUpdatedState(onNavigatePrevious)
    val latestOnNext by rememberUpdatedState(onNavigateNext)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        crossedThreshold = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        val current = dragOffsetX.value
                        val proposed = current + dragAmount
                        val canMove = (proposed > 0f && latestHasPrev) || (proposed < 0f && latestHasNext)
                        val damped = if (canMove) dragAmount * 0.65f else dragAmount * 0.16f
                        val nextOffset = (current + damped).coerceIn(-maxPullPx, maxPullPx)
                        if (abs(nextOffset) >= commitThresholdPx && !crossedThreshold && canMove) {
                            crossedThreshold = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } else if (abs(nextOffset) < commitThresholdPx * 0.85f) {
                            crossedThreshold = false
                        }
                        change.consume()
                        scope.launch {
                            dragOffsetX.snapTo(nextOffset)
                        }
                    },
                    onDragEnd = {
                        val finalOffset = dragOffsetX.value
                        when {
                            finalOffset >= commitThresholdPx && latestHasPrev -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch { dragOffsetX.snapTo(0f) }
                                latestOnPrev()
                            }
                            finalOffset <= -commitThresholdPx && latestHasNext -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch { dragOffsetX.snapTo(0f) }
                                latestOnNext()
                            }
                            else -> {
                                scope.launch {
                                    dragOffsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    )
                                }
                            }
                        }
                        crossedThreshold = false
                    },
                    onDragCancel = {
                        crossedThreshold = false
                        scope.launch {
                            dragOffsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )
                        }
                    },
                )
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = dragOffsetX.value * 0.42f
                },
        ) {
            content()
        }

        val currentDrag = dragOffsetX.value
        val progress = (abs(currentDrag) / commitThresholdPx).coerceIn(0f, 1f)
        if (currentDrag > 16f && hasPrevious) {
            SwipeEdgeHintPill(
                label = "Previous",
                isLeft = true,
                progress = progress,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp),
            )
        } else if (currentDrag < -16f && hasNext) {
            SwipeEdgeHintPill(
                label = "Next",
                isLeft = false,
                progress = progress,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
            )
        }
    }
}

@Composable
private fun SwipeEdgeHintPill(
    label: String,
    isLeft: Boolean,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .graphicsLayer {
                alpha = progress
                scaleX = 0.90f + 0.10f * progress
                scaleY = 0.90f + 0.10f * progress
            }
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xD9121218))
            .border(1.dp, Color.White.copy(alpha = if (progress >= 1f) 0.45f else 0.16f), RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (isLeft) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (!isLeft) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
