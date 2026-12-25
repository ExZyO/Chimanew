package eu.kanade.tachiyomi.ui.home.chimanew.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CategoryArtworkRuleTest {

    @Test
    fun `resolves highest-priority category rule before fallback category order`() {
        val ruleHigh = CategoryArtworkRule(
            categoryId = 2L,
            coverSources = listOf("MANGADEX", "ANILIST"),
            bannerSources = listOf("ANILIST"),
        )
        val ruleLow = CategoryArtworkRule(
            categoryId = 1L,
            coverSources = listOf("NAVER"),
            bannerSources = listOf("NAVER"),
        )
        val config = CategoryArtworkRulesConfig(
            priorityCategoryIds = listOf(2L, 1L),
            rules = mapOf("1" to ruleLow, "2" to ruleHigh),
        )

        assertEquals(ruleHigh, config.getRuleForManga(listOf(1L, 2L)))
        assertEquals(ruleLow, config.getRuleForManga(listOf(1L)))
        assertNull(config.getRuleForManga(listOf(99L)))
    }

    @Test
    fun `preserves backward compatibility for legacy single-source and strict fallback rules`() {
        val legacyStrict = CategoryArtworkRule(
            categoryId = 5L,
            coverSource = "mangadex",
            bannerSource = "none",
            coverFallback = "",
            bannerFallback = "",
            fallbackMode = "strict",
        )

        assertEquals(listOf("MANGADEX"), legacyStrict.effectiveCoverSources())
        assertEquals(listOf("NONE"), legacyStrict.effectiveBannerSources())
        assertEquals(CategoryArtworkRule.FALLBACK_DEFAULT, legacyStrict.effectiveCoverFallback())
        assertEquals(CategoryArtworkRule.FALLBACK_NONE, legacyStrict.effectiveBannerFallback())
    }

    @Test
    fun `rejects mismatched title-slug custom banners while accepting matching or opaque UUID banners`() {
        assertTrue(
            ArtworkWaterfallRepository.isCustomBannerValidForEntry(
                "https://cdn.example.com/banners/solo-leveling-ragnarok.jpg",
                "Solo Leveling: Ragnarok",
            ),
        )
        assertFalse(
            ArtworkWaterfallRepository.isCustomBannerValidForEntry(
                "https://cdn.example.com/banners/omniscient-readers-viewpoint.jpg",
                "Solo Leveling",
            ),
        )
        assertTrue(
            ArtworkWaterfallRepository.isCustomBannerValidForEntry(
                "https://cdn.example.com/banners/550e8400-e29b-41d4-a716-446655440000.jpg",
                "One Piece",
            ),
        )
    }
}
