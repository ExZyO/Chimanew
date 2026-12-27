package eu.kanade.tachiyomi.ui.home.chimanew.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ChimanewArtworkCleanupTest {

    @Test
    fun `evicts replaced online or local artwork while preserving defaults and shared hero URLs`() {
        val defaultCover = "https://example.com/default-cover.jpg"
        val oldCustom = "https://example.com/custom-1.jpg"
        val newCustom = "https://example.com/custom-2.jpg"

        assertTrue(
            ChimanewArtworkCleanup.shouldEvictUrl(
                oldUrl = oldCustom,
                newUrl = newCustom,
                preserveUrls = setOf(defaultCover),
            ),
        )
        assertFalse(
            ChimanewArtworkCleanup.shouldEvictUrl(
                oldUrl = defaultCover,
                newUrl = newCustom,
                preserveUrls = setOf(defaultCover),
            ),
        )
        assertFalse(
            ChimanewArtworkCleanup.shouldEvictUrl(
                oldUrl = oldCustom,
                newUrl = newCustom,
                preserveUrls = setOf(oldCustom),
            ),
        )
        assertFalse(
            ChimanewArtworkCleanup.shouldEvictUrl(
                oldUrl = oldCustom,
                newUrl = oldCustom,
            ),
        )
        assertFalse(ChimanewArtworkCleanup.shouldEvictUrl(oldUrl = "NONE", newUrl = newCustom))
        assertFalse(ChimanewArtworkCleanup.shouldEvictUrl(oldUrl = "COVER", newUrl = newCustom))
        assertFalse(ChimanewArtworkCleanup.shouldEvictUrl(oldUrl = "   ", newUrl = newCustom))
    }

    @Test
    fun `only resolves local banner files strictly inside custom_banners directory`(@TempDir tempDir: File) {
        val customBannersDir = File(tempDir, "custom_banners").apply { mkdirs() }
        val ownedFile = File(customBannersDir, "manga_42.jpg").apply { writeText("img") }
        val outsideFile = File(tempDir, "important.db").apply { writeText("db") }

        val resolvedOwned = ChimanewArtworkCleanup.resolveOwnedCustomBannerFile(
            customBannersDir = customBannersDir,
            url = ownedFile.toURI().toString(),
        )
        assertNotNull(resolvedOwned)
        assertEquals(ownedFile.canonicalFile, resolvedOwned)

        val resolvedTripleSlash = ChimanewArtworkCleanup.resolveOwnedCustomBannerFile(
            customBannersDir = customBannersDir,
            url = "file://${ownedFile.absolutePath}",
        )
        assertNotNull(resolvedTripleSlash)
        assertEquals(ownedFile.canonicalFile, resolvedTripleSlash)

        val resolvedOutside = ChimanewArtworkCleanup.resolveOwnedCustomBannerFile(
            customBannersDir = customBannersDir,
            url = outsideFile.toURI().toString(),
        )
        assertNull(resolvedOutside)

        val resolvedRemote = ChimanewArtworkCleanup.resolveOwnedCustomBannerFile(
            customBannersDir = customBannersDir,
            url = "https://example.com/banner.jpg",
        )
        assertNull(resolvedRemote)
    }

    @Test
    fun `expands MangaDex and Kitsu preview variants for complete disk cache eviction`() {
        val mdVariants = ChimanewArtworkCleanup.expandEvictionUrls(
            "https://uploads.mangadex.org/covers/abc/cover1.jpg.512.jpg",
        )
        assertTrue("https://uploads.mangadex.org/covers/abc/cover1.jpg" in mdVariants)
        assertTrue("https://uploads.mangadex.org/covers/abc/cover1.jpg.512.jpg" in mdVariants)
        assertTrue("https://uploads.mangadex.org/covers/abc/cover1.jpg.256.jpg" in mdVariants)

        val kitsuVariants = ChimanewArtworkCleanup.expandEvictionUrls(
            "https://media.kitsu.io/manga/poster_images/1/original.jpg",
        )
        assertTrue("https://media.kitsu.io/manga/poster_images/1/original.jpg" in kitsuVariants)
        assertTrue("https://media.kitsu.io/manga/poster_images/1/large.jpg" in kitsuVariants)

        val kitsuSlashVariants = ChimanewArtworkCleanup.expandEvictionUrls(
            "https://media.kitsu.app/manga/cover_images/38/large/banner.jpg",
        )
        assertTrue("https://media.kitsu.app/manga/cover_images/38/original/banner.jpg" in kitsuSlashVariants)
    }
}
