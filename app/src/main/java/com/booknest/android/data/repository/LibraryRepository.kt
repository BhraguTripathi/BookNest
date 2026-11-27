package com.booknest.android.data.repository

import com.booknest.android.data.local.AnnotationDao
import com.booknest.android.data.local.BookDao
import com.booknest.android.data.local.BookmarkEntity
import com.booknest.android.data.local.HighlightEntity
import com.booknest.android.data.local.InterestScoreEntity
import com.booknest.android.data.local.LibraryDao
import com.booknest.android.data.local.LibraryEntryEntity
import com.booknest.android.data.local.ReadingSessionEntity
import com.booknest.android.data.local.SessionAndInterestDao
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.LibraryBookItem
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.model.ReadingBookmark
import com.booknest.android.data.model.ReadingHighlight
import com.booknest.android.data.model.ReadingHistoryItem
import com.booknest.android.data.model.ReadingStats
import com.booknest.android.data.model.ReadingStatus
import com.booknest.android.data.model.TasteItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.pow

@Singleton
class LibraryRepository @Inject constructor(
    private val bookDao: BookDao,
    private val libraryDao: LibraryDao,
    private val annotationDao: AnnotationDao,
    private val sessionDao: SessionAndInterestDao,
    private val catalogRepository: BookCatalogRepository,
    private val json: Json
) {
    fun observeLibraryItems(): Flow<List<LibraryBookItem>> =
        combine(
            libraryDao.observeVisibleEntries(),
            bookDao.observeAll()
        ) { entries, books ->
            val bookMap = books.associate { it.id to it.toDomain() }
            entries.mapNotNull { entry ->
                val book = bookMap[entry.bookId] ?: return@mapNotNull null
                LibraryBookItem(
                    book = book,
                    status = runCatching { ReadingStatus.valueOf(entry.status) }.getOrDefault(ReadingStatus.SAVED),
                    onShelf = entry.onShelf,
                    progressPct = entry.progressPct.coerceIn(0f, 1f),
                    mode = runCatching { ReaderMode.valueOf(entry.mode) }.getOrDefault(ReaderMode.TEXT),
                    chapterIndex = entry.chapterIndex,
                    chapterFrac = entry.chapterFrac,
                    scanPage = entry.scanPage,
                    chapterTitle = entry.chapterTitle,
                    lastOpenedAt = entry.lastOpenedAt,
                    totalSeconds = entry.totalSeconds,
                    sessionsCount = entry.sessionsCount
                )
            }
        }

    fun observeLibraryEntry(bookId: String): Flow<LibraryEntryEntity?> = libraryDao.observeEntry(bookId)

    fun observeHighlights(bookId: String): Flow<List<ReadingHighlight>> =
        annotationDao.observeHighlightsForBook(bookId).map { list -> list.map { it.toDomain() } }

    fun observeBookmarks(bookId: String): Flow<List<ReadingBookmark>> =
        annotationDao.observeBookmarksForBook(bookId).map { list -> list.map { it.toDomain() } }

    fun observeReadingStats(): Flow<ReadingStats> =
        combine(
            sessionDao.observeRecentSessions(),
            libraryDao.observeVisibleEntries(),
            annotationDao.observeAllHighlights()
        ) { sessions, entries, highlights ->
            computeReadingStats(
                sessions = sessions,
                finishedCount = entries.count { it.status == ReadingStatus.FINISHED.name },
                highlightCount = highlights.size,
                nowMs = System.currentTimeMillis()
            )
        }

    fun observeTaste(limit: Int = 8): Flow<Pair<List<TasteItem>, List<TasteItem>>> =
        sessionDao.observeAllInterests().map { rows ->
            computeDecayedTaste(rows, nowMs = System.currentTimeMillis(), limit = limit)
        }

    fun observeReadingHistory(): Flow<List<ReadingHistoryItem>> =
        combine(
            sessionDao.observeRecentSessions(),
            bookDao.observeAll()
        ) { sessions, books ->
            val map = books.associate { it.id to it.toDomain() }
            sessions.take(40).map { s ->
                val b = map[s.bookId]
                val mins = (s.seconds / 60L).coerceAtLeast(1L)
                val pct = (s.toProgress * 100f).toInt().coerceIn(0, 100)
                ReadingHistoryItem(
                    id = s.id,
                    bookId = s.bookId,
                    bookTitle = b?.title ?: "Book",
                    bookAuthor = b?.author ?: "",
                    summary = "Read for $mins min · $pct%",
                    timestampMs = s.endedAt
                )
            }
        }

    suspend fun toggleShelf(book: Book): Boolean = withContext(Dispatchers.IO) {
        catalogRepository.rememberBook(book)
        val existing = libraryDao.getEntry(book.id)
        val now = System.currentTimeMillis()
        if (existing == null) {
            libraryDao.upsert(
                LibraryEntryEntity(
                    bookId = book.id,
                    onShelf = true,
                    status = ReadingStatus.SAVED.name,
                    firstOpenedAt = now,
                    lastOpenedAt = now
                )
            )
            boostInterests(book, weight = 1.5)
            true
        } else {
            val nextOnShelf = !existing.onShelf
            val nextHidden = !nextOnShelf && existing.progressPct <= 0f
            libraryDao.upsert(
                existing.copy(
                    onShelf = nextOnShelf,
                    hidden = nextHidden,
                    lastOpenedAt = now
                )
            )
            if (nextOnShelf) boostInterests(book, weight = 1.5)
            nextOnShelf
        }
    }

    suspend fun removeFromLibrary(bookId: String): LibraryEntryEntity? = withContext(Dispatchers.IO) {
        val existing = libraryDao.getEntry(bookId) ?: return@withContext null
        libraryDao.upsert(existing.copy(onShelf = false, hidden = true))
        existing
    }

    suspend fun restoreLibraryEntry(entry: LibraryEntryEntity) = withContext(Dispatchers.IO) {
        libraryDao.upsert(entry)
    }

    suspend fun updateReadingProgress(
        book: Book,
        mode: ReaderMode,
        progressPct: Float,
        chapterIndex: Int = 0,
        chapterFrac: Float = 0f,
        scanPage: Int = 0,
        chapterTitle: String? = null
    ) = withContext(Dispatchers.IO) {
        catalogRepository.rememberBook(book)
        val existing = libraryDao.getEntry(book.id)
        val now = System.currentTimeMillis()
        val clamped = progressPct.coerceIn(0f, 1f)
        val finished = clamped >= 0.985f
        val status = if (finished) ReadingStatus.FINISHED else ReadingStatus.READING

        libraryDao.upsert(
            (existing ?: LibraryEntryEntity(bookId = book.id, firstOpenedAt = now)).copy(
                onShelf = true,
                hidden = false,
                status = status.name,
                progressPct = clamped,
                mode = mode.name,
                chapterIndex = chapterIndex,
                chapterFrac = chapterFrac,
                scanPage = scanPage,
                chapterTitle = chapterTitle,
                lastOpenedAt = now,
                finishedAt = if (finished) (existing?.finishedAt ?: now) else existing?.finishedAt
            )
        )
    }

    suspend fun recordReadingSession(
        book: Book,
        mode: ReaderMode,
        startedAtMs: Long,
        endedAtMs: Long,
        activeSeconds: Long,
        fromProgress: Float,
        toProgress: Float,
        pagesTurned: Int
    ) = withContext(Dispatchers.IO) {
        if (activeSeconds < 10L) return@withContext
        catalogRepository.rememberBook(book)
        sessionDao.insertSession(
            ReadingSessionEntity(
                id = UUID.randomUUID().toString(),
                bookId = book.id,
                mode = mode.name,
                startedAt = startedAtMs,
                endedAt = endedAtMs,
                seconds = activeSeconds,
                fromProgress = fromProgress,
                toProgress = toProgress,
                pagesTurned = pagesTurned
            )
        )
        val existing = libraryDao.getEntry(book.id)
        if (existing != null) {
            libraryDao.upsert(
                existing.copy(
                    totalSeconds = existing.totalSeconds + activeSeconds,
                    sessionsCount = existing.sessionsCount + 1,
                    lastOpenedAt = endedAtMs
                )
            )
        }
        boostInterests(book, weight = (activeSeconds / 600.0).coerceIn(0.4, 4.0))
    }

    suspend fun saveHighlight(
        book: Book,
        chapterIndex: Int,
        paragraphIndex: Int,
        selectedText: String,
        colorKey: String,
        note: String = ""
    ): ReadingHighlight = withContext(Dispatchers.IO) {
        catalogRepository.rememberBook(book)
        val entity = HighlightEntity(
            id = UUID.randomUUID().toString(),
            bookId = book.id,
            chapterIndex = chapterIndex,
            paragraphIndex = paragraphIndex,
            selectedText = selectedText.trim(),
            colorKey = colorKey,
            note = note.trim(),
            updatedAt = System.currentTimeMillis()
        )
        annotationDao.upsertHighlight(entity)
        boostInterests(book, weight = 1.0)
        entity.toDomain()
    }

    suspend fun deleteHighlight(id: String) = withContext(Dispatchers.IO) {
        annotationDao.deleteHighlight(id)
    }

    suspend fun saveBookmark(
        book: Book,
        mode: ReaderMode,
        chapterIndex: Int,
        paragraphIndex: Int,
        scanPage: Int,
        label: String
    ): ReadingBookmark = withContext(Dispatchers.IO) {
        catalogRepository.rememberBook(book)
        val entity = BookmarkEntity(
            id = UUID.randomUUID().toString(),
            bookId = book.id,
            mode = mode.name,
            chapterIndex = chapterIndex,
            paragraphIndex = paragraphIndex,
            scanPage = scanPage,
            label = label,
            updatedAt = System.currentTimeMillis()
        )
        annotationDao.upsertBookmark(entity)
        entity.toDomain()
    }

    suspend fun deleteBookmark(id: String) = withContext(Dispatchers.IO) {
        annotationDao.deleteBookmark(id)
    }

    suspend fun exportReadingDataJson(): String = withContext(Dispatchers.IO) {
        val books = bookDao.getAll().map { it.toDomain() }
        val entries = libraryDao.getAllEntries()
        val highlights = annotationDao.getAllHighlights()
        val bookmarks = annotationDao.getAllBookmarks()
        val sessions = sessionDao.getAllSessions()

        val payload = ExportPayload(
            exportedAtIso = Instant.now().toString(),
            libraryCount = entries.size,
            books = books,
            library = entries.map {
                ExportLibraryItem(
                    bookId = it.bookId,
                    status = it.status,
                    progressPct = it.progressPct,
                    chapterIndex = it.chapterIndex,
                    chapterTitle = it.chapterTitle,
                    totalSeconds = it.totalSeconds
                )
            },
            highlights = highlights.map {
                ExportHighlightItem(
                    bookId = it.bookId,
                    chapterIndex = it.chapterIndex,
                    text = it.selectedText,
                    color = it.colorKey,
                    note = it.note
                )
            },
            bookmarksCount = bookmarks.size,
            sessionsCount = sessions.size
        )
        json.encodeToString(payload)
    }

    private suspend fun boostInterests(book: Book, weight: Double) {
        val now = System.currentTimeMillis()
        val keys = buildList {
            if (book.author.isNotBlank() && !book.author.startsWith("OpenStax")) {
                add("author:${book.author}")
            }
            book.subjects.take(4).forEach { sub ->
                if (sub.length in 3..40) add("subject:$sub")
            }
            book.genre?.let { g ->
                if (g.length in 3..40) add("subject:$g")
            }
        }.distinct()

        keys.forEach { key ->
            val prev = sessionDao.getInterest(key)
            val decayed = if (prev != null) {
                val days = ((now - prev.updatedAt).coerceAtLeast(0L)) / 86_400_000.0
                prev.score * 0.5.pow(days / INTEREST_HALF_LIFE_DAYS)
            } else 0.0
            sessionDao.upsertInterest(
                InterestScoreEntity(
                    key = key,
                    score = decayed + weight,
                    updatedAt = now
                )
            )
        }
    }

    companion object {
        const val INTEREST_HALF_LIFE_DAYS = 45.0

        fun computeReadingStats(
            sessions: List<ReadingSessionEntity>,
            finishedCount: Int,
            highlightCount: Int,
            nowMs: Long,
            zoneId: ZoneId = ZoneId.systemDefault()
        ): ReadingStats {
            val weekCutoff = nowMs - 7L * 86_400_000L
            val weekSeconds = sessions
                .filter { it.endedAt >= weekCutoff }
                .sumOf { it.seconds }

            val activeDays = sessions
                .map { Instant.ofEpochMilli(it.endedAt).atZone(zoneId).toLocalDate() }
                .toSet()

            var streak = 0
            var cursor: LocalDate = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
            if (cursor !in activeDays) {
                cursor = cursor.minusDays(1)
            }
            while (cursor in activeDays) {
                streak++
                cursor = cursor.minusDays(1)
            }

            return ReadingStats(
                secondsThisWeek = weekSeconds,
                currentStreakDays = streak,
                booksFinished = finishedCount,
                totalHighlights = highlightCount
            )
        }

        fun computeDecayedTaste(
            rows: List<InterestScoreEntity>,
            nowMs: Long,
            limit: Int = 8
        ): Pair<List<TasteItem>, List<TasteItem>> {
            val scored = rows.map { row ->
                val days = ((nowMs - row.updatedAt).coerceAtLeast(0L)) / 86_400_000.0
                val score = row.score * 0.5.pow(days / INTEREST_HALF_LIFE_DAYS)
                row.key to score
            }.sortedByDescending { it.second }

            val subjects = scored
                .filter { it.first.startsWith("subject:") }
                .take(limit)
                .map { TasteItem(it.first.removePrefix("subject:"), it.second) }

            val authors = scored
                .filter { it.first.startsWith("author:") }
                .take(limit)
                .map { TasteItem(it.first.removePrefix("author:"), it.second) }

            return subjects to authors
        }
    }
}

@Serializable
private data class ExportPayload(
    val exportedAtIso: String,
    val libraryCount: Int,
    val books: List<Book>,
    val library: List<ExportLibraryItem>,
    val highlights: List<ExportHighlightItem>,
    val bookmarksCount: Int,
    val sessionsCount: Int
)

@Serializable
private data class ExportLibraryItem(
    val bookId: String,
    val status: String,
    val progressPct: Float,
    val chapterIndex: Int,
    val chapterTitle: String?,
    val totalSeconds: Long
)

@Serializable
private data class ExportHighlightItem(
    val bookId: String,
    val chapterIndex: Int,
    val text: String,
    val color: String,
    val note: String
)
