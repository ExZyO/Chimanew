// EaZy Nuvio+ / Chimanew: Community Rating Badges extracted from MangaInfoHeader
package eu.kanade.presentation.manga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.ui.home.chimanew.data.CommunityRating

// EaZy Nuvio+ / Chimanew: Nuvio-Style Community Rating Badges with Authentic Logos
@Composable
fun CommunityRatingBadge(
    ratings: List<CommunityRating>,
    format: Int,
    modifier: Modifier = Modifier,
) {
    val validRatings = remember(ratings) {
        ratings.filter { it.score10 > 0f && it.score100 > 0 }
    }
    if (validRatings.isEmpty()) return

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (format == 4) {
            validRatings.forEach { rating ->
                NuvioRatingBadgeItem(rating = rating, format = format)
            }
        } else {
            val rating = validRatings.first()
            NuvioRatingBadgeItem(rating = rating, format = format)
        }
    }
}

@Composable
private fun NuvioRatingBadgeItem(
    rating: CommunityRating,
    format: Int,
) {
    val src = rating.source.uppercase()
    val isPercentage = (format == 1 || format == 3)
    val scoreText = if (isPercentage) {
        "${rating.score100}%"
    } else {
        String.format(java.util.Locale.US, "%.1f", rating.score10)
    }

    val (badgeBg, badgeBorder, badgeText, badgeTextColor, scoreColor) = when {
        src.contains("ANILIST") -> {
            BrandStyle(
                bg = Color(0xFF0B1622),
                border = Color(0xFF02A9FF).copy(alpha = 0.50f),
                text = "AL",
                textColor = Color(0xFF02A9FF),
                scoreColor = Color(0xFF38BDF8),
            )
        }
        src.contains("MAL") || src.contains("MYANIMELIST") -> {
            BrandStyle(
                bg = Color(0xFF2E51A2),
                border = Color(0xFF4E72C4).copy(alpha = 0.50f),
                text = "MAL",
                textColor = Color.White,
                scoreColor = Color(0xFF93C5FD),
            )
        }
        src.contains("KITSU") -> {
            BrandStyle(
                bg = Color(0xFFFD755C),
                border = Color(0xFFFF8B73).copy(alpha = 0.50f),
                text = "kitsu",
                textColor = Color.White,
                scoreColor = Color(0xFFFCA5A5),
            )
        }
        src.contains("MANGADEX") -> {
            BrandStyle(
                bg = Color(0xFFFF6740),
                border = Color(0xFFFF8B73).copy(alpha = 0.50f),
                text = "MD",
                textColor = Color.White,
                scoreColor = Color(0xFFFDBA74),
            )
        }
        else -> {
            BrandStyle(
                bg = Color(0xFF374151),
                border = Color(0xFF6B7280).copy(alpha = 0.50f),
                text = rating.source.take(3).uppercase(),
                textColor = Color.White,
                scoreColor = Color(0xFFF3F4F6),
            )
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = badgeBg,
            border = BorderStroke(1.dp, badgeBorder),
            modifier = Modifier.height(18.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                Text(
                    text = badgeText,
                    color = badgeTextColor,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                    ),
                )
            }
        }
        Text(
            text = scoreText,
            color = scoreColor,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

private data class BrandStyle(
    val bg: Color,
    val border: Color,
    val text: String,
    val textColor: Color,
    val scoreColor: Color,
)
