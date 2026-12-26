package eu.kanade.tachiyomi.ui.home.chimanew.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.core.common.preference.TriState

class ChimanewDetailsSwipePreviewTest {

    private fun ch(
        id: Long,
        name: String,
        number: Double,
        scanlator: String? = "ScanA",
        read: Boolean = false,
        bookmark: Boolean = false,
        sourceOrder: Long = id,
    ) = Chapter.create().copy(
        id = id,
        name = name,
        chapterNumber = number,
        scanlator = scanlator,
        read = read,
        bookmark = bookmark,
        sourceOrder = sourceOrder,
    )

    @Test
    fun `distinctPreviewChapterCount deduplicates multi-scanlator chapters accurately`() {
        val chapters = listOf(
            ch(id = 1, name = "Chapter 1", number = 1.0, scanlator = "Group A"),
            ch(id = 2, name = "Chapter 1", number = 1.0, scanlator = "Group B"),
            ch(id = 3, name = "Chapter 2", number = 2.0, scanlator = "Group A"),
            ch(id = 4, name = "Extra One", number = -1.0, scanlator = "Group A"),
            ch(id = 5, name = "  extra one  ", number = -1.0, scanlator = "Group B"),
        )

        assertEquals(3, distinctPreviewChapterCount(chapters))
    }

    @Test
    fun `filterAndSortPreviewChapters applies manga unread filter and sort order`() {
        val unreadOnlyFlags = Manga.CHAPTER_SHOW_UNREAD or Manga.CHAPTER_SORTING_NUMBER
        val manga = Manga.create().copy(
            id = 10L,
            ogTitle = "Test",
            chapterFlags = unreadOnlyFlags,
        )
        assertEquals(TriState.ENABLED_IS, manga.unreadFilter)

        val chapters = listOf(
            ch(id = 1, name = "Chapter 1", number = 1.0, read = true),
            ch(id = 2, name = "Chapter 2", number = 2.0, read = false),
            ch(id = 3, name = "Chapter 3", number = 3.0, read = false),
        )

        val filtered = filterAndSortPreviewChapters(
            chapters = chapters,
            manga = manga,
            isChapterDownloaded = { false },
            // Avoid manga.downloadedFilter: it reads BasePreferences via Injekt,
            // which has no binding in JVM unit tests.
            downloadedFilter = TriState.DISABLED,
        )

        assertEquals(listOf(3.0, 2.0), filtered.map { it.chapterNumber })
    }
}
