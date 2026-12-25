// EaZy Nuvio+ / Chimanew
package eu.kanade.presentation.more.settings.screen.chimanew

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * OmniTrack-style visual wireframe option card for Settings.
 * Renders a live architectural preview thumbnail alongside concise plain-language copy.
 */
@Composable
fun ChimanewVisualOptionTile(
    title: String,
    subtitle: String? = null,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    previewHeight: Dp = 68.dp,
    preview: @Composable () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "visualOptionBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) accent.copy(alpha = 0.12f) else surfaceColor.copy(alpha = 0.55f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "visualOptionBg",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                width = if (isSelected) 1.5.dp else 0.8.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0A0A0E))
                .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp)),
        ) {
            preview()
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = onAccent,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.5.sp,
                    lineHeight = 13.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun VisualOptionSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Visual preview for Details Page Background: 0 = Cinematic Blur, 1 = Ambient Glow, 2 = Solid Theme */
@Composable
fun DetailsBackgroundWireframe(
    mode: Int,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        when (mode) {
            0 -> {
                // Multi-bloom cinematic blurred artwork canvas
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tertiary.copy(alpha = 0.58f), Color.Transparent),
                        center = Offset(w * 0.24f, h * 0.30f),
                        radius = w * 0.62f,
                    ),
                    center = Offset(w * 0.24f, h * 0.30f),
                    radius = w * 0.62f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.48f), Color.Transparent),
                        center = Offset(w * 0.78f, h * 0.68f),
                        radius = w * 0.58f,
                    ),
                    center = Offset(w * 0.78f, h * 0.68f),
                    radius = w * 0.58f,
                )
            }
            1 -> {
                // Top-down ambient cover color glow
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to accent.copy(alpha = 0.52f),
                            0.45f to accent.copy(alpha = 0.22f),
                            1.0f to Color(0xFF0A0A0E),
                        ),
                    ),
                )
            }
            else -> {
                // Clean solid theme surface
                drawRect(color = Color(0xFF141418))
            }
        }
        // Subtle content lines showing how text sits over the background
        drawRoundRect(
            color = Color.White.copy(alpha = 0.80f),
            topLeft = Offset(w * 0.22f, h * 0.56f),
            size = Size(w * 0.56f, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.32f),
            topLeft = Offset(w * 0.32f, h * 0.72f),
            size = Size(w * 0.36f, 3.dp.toPx()),
            cornerRadius = CornerRadius(1.5.dp.toPx()),
        )
    }
}

/** Visual preview for Details Page Header Layout: 0 = Hero, 1 = Stacked, 2 = Classic Split, 3 = Centered Cover */
@Composable
fun DetailsLayoutWireframe(
    layout: Int,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pad = 6.dp.toPx()

        when (layout) {
            0 -> {
                // Wide feathered hero banner + centered cover + centered title
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(tertiary.copy(alpha = 0.45f), Color.Transparent),
                        startY = 0f,
                        endY = h * 0.62f,
                    ),
                    size = Size(w, h * 0.62f),
                )
                val posterH = h * 0.44f
                val posterW = posterH * (2f / 3f)
                drawRoundRect(
                    color = Color(0xFF23232C),
                    topLeft = Offset((w - posterW) / 2f, h * 0.14f),
                    size = Size(posterW, posterH),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.65f),
                    topLeft = Offset((w - posterW) / 2f, h * 0.14f),
                    size = Size(posterW, posterH),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.88f),
                    topLeft = Offset(w * 0.22f, h * 0.68f),
                    size = Size(w * 0.56f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.78f),
                    topLeft = Offset(w * 0.30f, h * 0.82f),
                    size = Size(w * 0.40f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
            1 -> {
                // Banner strip on top + left cover + right title below
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(tertiary.copy(alpha = 0.42f), accent.copy(alpha = 0.32f)),
                    ),
                    size = Size(w, h * 0.38f),
                )
                val posterW = h * 0.28f
                val posterH = h * 0.44f
                drawRoundRect(
                    color = Color(0xFF23232C),
                    topLeft = Offset(pad, h * 0.44f),
                    size = Size(posterW, posterH),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
                val textX = pad + posterW + 6.dp.toPx()
                val textW = (w - textX - pad).coerceAtLeast(10f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(textX, h * 0.52f),
                    size = Size(textW * 0.85f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.35f),
                    topLeft = Offset(textX, h * 0.68f),
                    size = Size(textW * 0.55f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
            2 -> {
                // Classic side-by-side split with subtle top tint
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.26f), Color.Transparent),
                        startY = 0f,
                        endY = h * 0.50f,
                    ),
                    size = Size(w, h * 0.50f),
                )
                val posterW = h * 0.34f
                val posterH = h * 0.54f
                drawRoundRect(
                    color = Color(0xFF23232C),
                    topLeft = Offset(pad, h * 0.24f),
                    size = Size(posterW, posterH),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.50f),
                    topLeft = Offset(pad, h * 0.24f),
                    size = Size(posterW, posterH),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = Stroke(width = 0.9.dp.toPx()),
                )
                val textX = pad + posterW + 6.dp.toPx()
                val textW = (w - textX - pad).coerceAtLeast(10f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(textX, h * 0.38f),
                    size = Size(textW * 0.88f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.35f),
                    topLeft = Offset(textX, h * 0.54f),
                    size = Size(textW * 0.60f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.78f),
                    topLeft = Offset(textX, h * 0.68f),
                    size = Size(textW * 0.42f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
            else -> {
                // Mode 3: Large centered cover with ambient glow & no wide banner
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.36f),
                        radius = w * 0.46f,
                    ),
                    center = Offset(w * 0.5f, h * 0.36f),
                    radius = w * 0.46f,
                )
                val posterH = h * 0.54f
                val posterW = posterH * (2f / 3f)
                drawRoundRect(
                    color = Color(0xFF23232C),
                    topLeft = Offset((w - posterW) / 2f, h * 0.08f),
                    size = Size(posterW, posterH),
                    cornerRadius = CornerRadius(3.5.dp.toPx()),
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.75f),
                    topLeft = Offset((w - posterW) / 2f, h * 0.08f),
                    size = Size(posterW, posterH),
                    cornerRadius = CornerRadius(3.5.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.88f),
                    topLeft = Offset(w * 0.22f, h * 0.72f),
                    size = Size(w * 0.56f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.32f),
                    topLeft = Offset(w * 0.34f, h * 0.85f),
                    size = Size(w * 0.32f, 2.8.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
        }
    }
}

/** Visual preview for Home Hero Banner height preset: COMPACT, STANDARD, TALL */
@Composable
fun HeroHeightWireframe(
    preset: String,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pad = 5.dp.toPx()
        val heroFrac = when (preset) {
            "COMPACT" -> 0.46f
            "STANDARD" -> 0.62f
            else -> 0.78f
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(tertiary.copy(alpha = 0.48f), accent.copy(alpha = 0.20f), Color(0xFF0A0A0E)),
                startY = 0f,
                endY = h * heroFrac,
            ),
            size = Size(w, h * heroFrac),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(pad, h * heroFrac - 12.dp.toPx()),
            size = Size(w * 0.50f, 3.8.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
        // Mini shelf row peeking underneath
        val shelfTop = h * heroFrac + 4.dp.toPx()
        val shelfH = (h - shelfTop - pad).coerceAtLeast(4.dp.toPx())
        val cardW = (w - pad * 2 - 6.dp.toPx()) / 3f
        repeat(3) { idx ->
            drawRoundRect(
                color = Color.White.copy(alpha = 0.16f),
                topLeft = Offset(pad + idx * (cardW + 3.dp.toPx()), shelfTop),
                size = Size(cardW, shelfH),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

/** Visual preview for Hero Banner Blur level: 0=Crisp, 1=Subtle, 2=Medium, 3=Heavy */
@Composable
fun HeroBlurWireframe(
    level: Int,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        when (level) {
            0 -> {
                // Crisp geometric silhouette
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(tertiary.copy(alpha = 0.55f), accent.copy(alpha = 0.35f)),
                    ),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.25f),
                    topLeft = Offset(w * 0.14f, h * 0.18f),
                    size = Size(w * 0.26f, h * 0.64f),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.18f),
                    topLeft = Offset(w * 0.48f, h * 0.26f),
                    size = Size(w * 0.36f, h * 0.48f),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
            }
            1 -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tertiary.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(w * 0.32f, h * 0.45f),
                        radius = w * 0.44f,
                    ),
                    center = Offset(w * 0.32f, h * 0.45f),
                    radius = w * 0.44f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.46f), Color.Transparent),
                        center = Offset(w * 0.70f, h * 0.52f),
                        radius = w * 0.42f,
                    ),
                    center = Offset(w * 0.70f, h * 0.52f),
                    radius = w * 0.42f,
                )
            }
            2 -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tertiary.copy(alpha = 0.45f), Color.Transparent),
                        center = Offset(w * 0.35f, h * 0.45f),
                        radius = w * 0.65f,
                    ),
                    center = Offset(w * 0.35f, h * 0.45f),
                    radius = w * 0.65f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.38f), Color.Transparent),
                        center = Offset(w * 0.68f, h * 0.55f),
                        radius = w * 0.62f,
                    ),
                    center = Offset(w * 0.68f, h * 0.55f),
                    radius = w * 0.62f,
                )
            }
            else -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            tertiary.copy(alpha = 0.34f),
                            accent.copy(alpha = 0.24f),
                            Color(0xFF0A0A0E),
                        ),
                    ),
                )
            }
        }
    }
}

/** Visual preview for Home Poster Card Size presets */
@Composable
fun PosterSizeWireframe(
    cardCount: Int,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pad = 6.dp.toPx()
        val gap = 4.dp.toPx()
        val totalGaps = gap * (cardCount - 1)
        val cardW = ((w - pad * 2 - totalGaps) / cardCount).coerceAtLeast(8f)
        val cardH = (h - pad * 2).coerceAtLeast(12f)
        repeat(cardCount) { idx ->
            val x = pad + idx * (cardW + gap)
            drawRoundRect(
                color = if (idx == 0) accent.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.14f),
                topLeft = Offset(x, pad),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
            if (idx == 0) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.72f),
                    topLeft = Offset(x, pad),
                    size = Size(cardW, cardH),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = Stroke(width = 0.9.dp.toPx()),
                )
            }
        }
    }
}

/** Visual preview for Hero Visual Styles (0..6) */
@Composable
fun HeroStyleWireframe(
    style: Int,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pad = 6.dp.toPx()
        when (style) {
            1 -> {
                // Framed Poster Showcase (mini card inset)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.45f),
                        radius = w * 0.55f,
                    ),
                    center = Offset(w * 0.5f, h * 0.45f),
                    radius = w * 0.55f,
                )
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(tertiary.copy(alpha = 0.45f), accent.copy(alpha = 0.28f))),
                    topLeft = Offset(pad * 1.4f, pad),
                    size = Size(w - pad * 2.8f, h * 0.62f),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.80f),
                    topLeft = Offset(pad * 1.4f, h * 0.78f),
                    size = Size(w * 0.45f, 3.5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            2 -> {
                // Minimal Backdrop
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.16f), Color(0xFF0A0A0E)),
                    ),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(pad, h * 0.68f),
                    size = Size(w * 0.52f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            4 -> {
                // Glassmorphic Translucent card at bottom
                drawRect(
                    brush = Brush.linearGradient(listOf(tertiary.copy(alpha = 0.42f), accent.copy(alpha = 0.25f))),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(pad, h * 0.52f),
                    size = Size(w - pad * 2, h * 0.38f),
                    cornerRadius = CornerRadius(5.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.32f),
                    topLeft = Offset(pad, h * 0.52f),
                    size = Size(w - pad * 2, h * 0.38f),
                    cornerRadius = CornerRadius(5.dp.toPx()),
                    style = Stroke(width = 0.8.dp.toPx()),
                )
            }
            5 -> {
                // Magazine Editorial (left big title + side badge)
                drawRect(
                    brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.34f), Color(0xFF0A0A0E))),
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(pad, h * 0.44f),
                    size = Size(w * 0.24f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.90f),
                    topLeft = Offset(pad, h * 0.56f),
                    size = Size(w * 0.66f, 5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.40f),
                    topLeft = Offset(pad, h * 0.72f),
                    size = Size(w * 0.42f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
            6 -> {
                // Split Dual-Tone
                drawRect(
                    color = tertiary.copy(alpha = 0.38f),
                    size = Size(w * 0.5f, h),
                )
                drawRect(
                    color = accent.copy(alpha = 0.30f),
                    topLeft = Offset(w * 0.5f, 0f),
                    size = Size(w * 0.5f, h),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.86f),
                    topLeft = Offset(w * 0.20f, h * 0.66f),
                    size = Size(w * 0.60f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            else -> {
                // Ambient Glow / Cinematic Ambient Glow (0, 3)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.46f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.35f),
                        radius = w * 0.65f,
                    ),
                    center = Offset(w * 0.5f, h * 0.35f),
                    radius = w * 0.65f,
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.88f),
                    topLeft = Offset(pad, h * 0.66f),
                    size = Size(w * 0.56f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.85f),
                    topLeft = Offset(pad, h * 0.80f),
                    size = Size(w * 0.26f, 3.5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
        }
    }
}
