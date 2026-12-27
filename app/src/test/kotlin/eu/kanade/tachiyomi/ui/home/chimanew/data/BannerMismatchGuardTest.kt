package eu.kanade.tachiyomi.ui.home.chimanew.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BannerMismatchGuardTest {

    @Test
    fun `extracts AniList media IDs from manga and anime banner URLs`() {
        assertEquals(
            30013L,
            ArtworkWaterfallRepository.extractAnilistMediaIdFromBannerUrl(
                "https://s4.anilist.co/file/anilistcdn/media/manga/banner/30013-abcdef1234.jpg",
            ),
        )
        assertEquals(
            21L,
            ArtworkWaterfallRepository.extractAnilistMediaIdFromBannerUrl(
                "https://s4.anilist.co/file/anilistcdn/media/anime/banner/21-wf37VakJmZqs.jpg",
            ),
        )
        assertNull(
            ArtworkWaterfallRepository.extractAnilistMediaIdFromBannerUrl(
                "https://image-comic.pstatic.net/webtoon/738487/backImage_01.jpg",
            ),
        )
    }

    @Test
    fun `detects One Piece banner mistakenly attached to Your Throne via AniList ID and cross-entry cache`() {
        val onePieceAnilistBanner = "https://s4.anilist.co/file/anilistcdn/media/manga/banner/30013-xyz987.jpg"
        val onePieceKitsuBanner = "https://media.kitsu.app/manga/cover_images/38/original.jpg"
        val yourThroneBanner = "https://image-comic.pstatic.net/webtoon/738487/backImage_01.jpg"
        val manualUserUrl = "https://i.imgur.com/myCustomArt999.jpg"

        val otherEntries = mapOf(
            "One Piece" to listOf(onePieceAnilistBanner, onePieceKitsuBanner),
            "Your Throne" to listOf(yourThroneBanner),
        )

        // AniList ID 30013 -> One Piece != Your Throne (caught even if One Piece isn't in waterfall cache)
        assertTrue(
            ArtworkWaterfallRepository.isCustomBannerOwnedByDifferentEntry(
                bannerUrl = onePieceAnilistBanner,
                entryTitle = "Your Throne",
                ownBanners = listOf(yourThroneBanner),
                otherEntriesByTitle = emptyMap(),
                anilistCachedTitlesById = { id -> if (id == 30013L) listOf("One Piece") else null },
            ),
        )

        // Cross-entry Kitsu/Naver banner belonging to One Piece != Your Throne
        assertTrue(
            ArtworkWaterfallRepository.isCustomBannerOwnedByDifferentEntry(
                bannerUrl = onePieceKitsuBanner,
                entryTitle = "Your Throne",
                ownBanners = listOf(yourThroneBanner),
                otherEntriesByTitle = otherEntries,
            ),
        )

        // Own legitimate banner is allowed
        assertFalse(
            ArtworkWaterfallRepository.isCustomBannerOwnedByDifferentEntry(
                bannerUrl = yourThroneBanner,
                entryTitle = "Your Throne",
                ownBanners = listOf(yourThroneBanner),
                otherEntriesByTitle = otherEntries,
            ),
        )

        // Manual third-party custom URL not owned by any other entry is preserved
        assertFalse(
            ArtworkWaterfallRepository.isCustomBannerOwnedByDifferentEntry(
                bannerUrl = manualUserUrl,
                entryTitle = "Your Throne",
                ownBanners = listOf(yourThroneBanner),
                otherEntriesByTitle = otherEntries,
            ),
        )

        // Special sentinels and local gallery files are preserved
        assertFalse(
            ArtworkWaterfallRepository.isCustomBannerOwnedByDifferentEntry(
                bannerUrl = "NONE",
                entryTitle = "Your Throne",
                ownBanners = emptyList(),
                otherEntriesByTitle = otherEntries,
            ),
        )
        assertFalse(
            ArtworkWaterfallRepository.isCustomBannerOwnedByDifferentEntry(
                bannerUrl = "file:///data/user/0/app.chimanew/files/custom_banners/manga_5.jpg",
                entryTitle = "Your Throne",
                ownBanners = emptyList(),
                otherEntriesByTitle = otherEntries,
            ),
        )
    }
}
