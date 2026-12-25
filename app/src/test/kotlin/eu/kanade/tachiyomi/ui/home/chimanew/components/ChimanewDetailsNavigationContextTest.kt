package eu.kanade.tachiyomi.ui.home.chimanew.components

import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_ANIME
import eu.kanade.tachiyomi.ui.home.chimanew.MEDIA_TYPE_MANGA
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ChimanewDetailsNavigationContextTest {

    @BeforeEach
    fun resetContext() {
        ChimanewDetailsNavigationContext.setMangaEntries(emptyList())
        ChimanewDetailsNavigationContext.setAnimeEntries(emptyList())
    }

    @Test
    fun `deduplicates sibling entries and resolves prev and next boundaries accurately`() {
        ChimanewDetailsNavigationContext.setMangaEntries(
            listOf(
                SiblingEntryPreview(id = 10L, title = "One Piece", mediaType = MEDIA_TYPE_MANGA),
                SiblingEntryPreview(id = 20L, title = "Vagabond", mediaType = MEDIA_TYPE_MANGA),
                SiblingEntryPreview(id = 20L, title = "Vagabond Duplicate", mediaType = MEDIA_TYPE_MANGA),
                SiblingEntryPreview(id = 30L, title = "Berserk", mediaType = MEDIA_TYPE_MANGA),
            ),
        )

        val (firstPrev, firstNext) = ChimanewDetailsNavigationContext.adjacentMangaEntries(10L)
        assertNull(firstPrev)
        assertEquals(20L, firstNext?.id)

        val (midPrev, midNext) = ChimanewDetailsNavigationContext.adjacentMangaEntries(20L)
        assertEquals(10L, midPrev?.id)
        assertEquals(30L, midNext?.id)

        val (lastPrev, lastNext) = ChimanewDetailsNavigationContext.adjacentMangaEntries(30L)
        assertEquals(20L, lastPrev?.id)
        assertNull(lastNext)

        assertEquals("Vagabond", ChimanewDetailsNavigationContext.getMangaEntry(20L)?.title)
        assertNull(ChimanewDetailsNavigationContext.getMangaEntry(999L))
    }

    @Test
    fun `keeps manga and anime navigation lists isolated`() {
        ChimanewDetailsNavigationContext.setMangaList(listOf(1L, 2L))
        ChimanewDetailsNavigationContext.setAnimeEntries(
            listOf(
                SiblingEntryPreview(id = 100L, title = "Frieren", mediaType = MEDIA_TYPE_ANIME),
                SiblingEntryPreview(id = 200L, title = "Monster", mediaType = MEDIA_TYPE_ANIME),
            ),
        )

        assertEquals(null to 2L, ChimanewDetailsNavigationContext.adjacentManga(1L))
        assertEquals(100L to null, ChimanewDetailsNavigationContext.adjacentAnime(200L))
        assertNull(ChimanewDetailsNavigationContext.getMangaEntry(100L))
        assertEquals("Frieren", ChimanewDetailsNavigationContext.getAnimeEntry(100L)?.title)
    }

    @Test
    fun `returns null neighbors for single-item or missing-id lists`() {
        ChimanewDetailsNavigationContext.setMangaList(listOf(42L))

        assertEquals(null to null, ChimanewDetailsNavigationContext.adjacentManga(42L))
        assertEquals(null to null, ChimanewDetailsNavigationContext.adjacentManga(99L))
    }
}
