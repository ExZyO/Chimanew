package eu.kanade.tachiyomi.data.bridge

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.track.interactor.GetTracks
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Read-only ContentProvider exposing Chimanew's local library metadata, read progress,
 * categories, and tracker IDs to OmniTrack on the same device.
 */
class OmniTrackBridgeProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val cursor = MatrixCursor(COLUMNS)
        val path = uri.lastPathSegment?.lowercase().orEmpty()
        if (path.isNotEmpty() && path != "library") {
            return cursor
        }

        runCatching {
            runBlocking(Dispatchers.IO) {
                val getLibraryManga = Injekt.get<GetLibraryManga>()
                val getChaptersByMangaId = Injekt.get<GetChaptersByMangaId>()
                val getTracks = Injekt.get<GetTracks>()
                val getCategories = Injekt.get<GetCategories>()
                val sourceManager = Injekt.get<SourceManager>()

                val library = getLibraryManga.await()
                if (library.isEmpty()) return@runBlocking

                val categoryNamesById = getCategories.await().associate { it.id to it.name }
                val tracksByMangaId = getTracks.await(library.map { it.id })

                for (lib in library) {
                    val manga = lib.manga
                    val chapters = getChaptersByMangaId.await(manga.id, applyFilter = false)
                    val highestRead = chapters
                        .asSequence()
                        .filter { it.read && it.chapterNumber >= 0.0 }
                        .maxOfOrNull { it.chapterNumber }
                        ?: lib.readCount.toDouble()
                    val totalCh = chapters.size.coerceAtLeast(lib.totalChapters.toInt())
                    val sourceName = runCatching { sourceManager.getOrStub(manga.source).name }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: "Chimanew"
                    val catNames = lib.categories
                        .mapNotNull { categoryNamesById[it] }
                        .distinct()
                        .joinToString("|")
                    val genreNames = manga.genre.orEmpty()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .joinToString("|")

                    val tracks = tracksByMangaId[manga.id].orEmpty()
                    fun remoteIdFor(trackerId: Long): String =
                        tracks.firstOrNull { it.trackerId == trackerId && it.remoteId > 0L }
                            ?.remoteId
                            ?.toString()
                            .orEmpty()

                    cursor.addRow(
                        arrayOf<Any?>(
                            manga.id,
                            manga.source,
                            sourceName,
                            manga.title,
                            manga.thumbnailUrl.orEmpty(),
                            highestRead,
                            totalCh,
                            catNames,
                            remoteIdFor(1L),
                            remoteIdFor(TrackerManager.ANILIST),
                            remoteIdFor(7L),
                            remoteIdFor(5L),
                            remoteIdFor(TrackerManager.KITSU),
                            remoteIdFor(TrackerManager.SIMKL),
                            remoteIdFor(TrackerManager.COMICK),
                            genreNames,
                        ),
                    )
                }
            }
        }
        return cursor
    }

    override fun getType(uri: Uri): String = "vnd.android.cursor.dir/vnd.app.chimanew.omnitrack.library"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        private val COLUMNS = arrayOf(
            "manga_id",
            "source_id",
            "source_name",
            "title",
            "cover_url",
            "highest_chapter_read",
            "total_chapters",
            "categories",
            "mal_id",
            "anilist_id",
            "mangaupdates_id",
            "bangumi_id",
            "kitsu_id",
            "simkl_id",
            "comick_id",
            "genres",
        )
    }
}
