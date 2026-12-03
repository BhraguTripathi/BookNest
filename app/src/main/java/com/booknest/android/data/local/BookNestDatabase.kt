package com.booknest.android.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookAccess
import com.booknest.android.data.model.BookKind
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.model.ReadingBookmark
import com.booknest.android.data.model.ReadingHighlight
import com.booknest.android.data.model.ReadingStatus
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val year: String?,
    val pages: Int?,
    val coverId: Long?,
    val coverArtUrl: String?,
    val toneHex: String?,
    val blurb: String?,
    val kind: String,
    val access: String,
    val subjectsCsv: String,
    val genre: String?,
    val gutId: String?,
    val scanId: String?,
    val librivoxId: String?,
    val audioRuntime: String?,
    val webUrl: String?,
    val pdfUrl: String?,
    val isCurated: Boolean
) {
    fun toDomain(): Book = Book(
        id = id,
        title = title,
        author = author,
        year = year,
        pages = pages,
        coverId = coverId,
        coverArtUrl = coverArtUrl,
        toneHex = toneHex,
        blurb = blurb,
        kind = runCatching { BookKind.valueOf(kind) }.getOrDefault(BookKind.BOOK),
        access = runCatching { BookAccess.valueOf(access) }.getOrDefault(BookAccess.PUBLIC),
        subjects = subjectsCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() },
        genre = genre,
        gutId = gutId,
        scanId = scanId,
        librivoxId = librivoxId,
        audioRuntime = audioRuntime,
        webUrl = webUrl,
        pdfUrl = pdfUrl,
        isCurated = isCurated
    )

    companion object {
        fun fromDomain(b: Book): BookEntity = BookEntity(
            id = b.id,
            title = b.title,
            author = b.author,
            year = b.year,
            pages = b.pages,
            coverId = b.coverId,
            coverArtUrl = b.coverArtUrl,
            toneHex = b.toneHex,
            blurb = b.blurb,
            kind = b.kind.name,
            access = b.access.name,
            subjectsCsv = b.subjects.joinToString("|"),
            genre = b.genre,
            gutId = b.gutId,
            scanId = b.scanId,
            librivoxId = b.librivoxId,
            audioRuntime = b.audioRuntime,
            webUrl = b.webUrl,
            pdfUrl = b.pdfUrl,
            isCurated = b.isCurated
        )
    }
}

@Entity(tableName = "library_entries")
data class LibraryEntryEntity(
    @PrimaryKey val bookId: String,
    val onShelf: Boolean = false,
    val status: String = ReadingStatus.SAVED.name,
    val progressPct: Float = 0f,
    val mode: String = ReaderMode.TEXT.name,
    val chapterIndex: Int = 0,
    val chapterFrac: Float = 0f,
    val scanPage: Int = 0,
    val chapterTitle: String? = null,
    val hidden: Boolean = false,
    val firstOpenedAt: Long = 0L,
    val lastOpenedAt: Long = 0L,
    val finishedAt: Long? = null,
    val totalSeconds: Long = 0L,
    val sessionsCount: Int = 0
)

@Entity(tableName = "highlights")
data class HighlightEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val chapterIndex: Int,
    val paragraphIndex: Int,
    val selectedText: String,
    val colorKey: String,
    val note: String,
    val updatedAt: Long
) {
    fun toDomain(): ReadingHighlight = ReadingHighlight(
        id = id,
        bookId = bookId,
        chapterIndex = chapterIndex,
        paragraphIndex = paragraphIndex,
        selectedText = selectedText,
        colorKey = colorKey,
        note = note,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val mode: String,
    val chapterIndex: Int,
    val paragraphIndex: Int,
    val scanPage: Int,
    val label: String,
    val updatedAt: Long
) {
    fun toDomain(): ReadingBookmark = ReadingBookmark(
        id = id,
        bookId = bookId,
        mode = runCatching { ReaderMode.valueOf(mode) }.getOrDefault(ReaderMode.TEXT),
        chapterIndex = chapterIndex,
        paragraphIndex = paragraphIndex,
        scanPage = scanPage,
        label = label,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "reading_sessions")
data class ReadingSessionEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val mode: String,
    val startedAt: Long,
    val endedAt: Long,
    val seconds: Long,
    val fromProgress: Float,
    val toProgress: Float,
    val pagesTurned: Int
)

@Entity(tableName = "interest_scores")
data class InterestScoreEntity(
    @PrimaryKey val key: String, // "subject:Romance" or "author:Jane Austen"
    val score: Double,
    val updatedAt: Long
)

@Entity(tableName = "local_users")
data class LocalUserEntity(
    @PrimaryKey val id: String,
    val name: String,
    val email: String,
    val salt: String,
    val passwordHash: String,
    val createdAt: Long
)

@Dao
interface BookDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(book: BookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(books: List<BookEntity>)

    @Query("SELECT * FROM books WHERE id = :bookId")
    suspend fun getById(bookId: String): BookEntity?

    @Query("SELECT * FROM books WHERE id = :bookId")
    fun observeById(bookId: String): Flow<BookEntity?>

    @Query("SELECT * FROM books")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books")
    suspend fun getAll(): List<BookEntity>
}

@Dao
interface LibraryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: LibraryEntryEntity)

    @Query("SELECT * FROM library_entries WHERE bookId = :bookId")
    suspend fun getEntry(bookId: String): LibraryEntryEntity?

    @Query("SELECT * FROM library_entries WHERE bookId = :bookId")
    fun observeEntry(bookId: String): Flow<LibraryEntryEntity?>

    @Query("SELECT * FROM library_entries WHERE hidden = 0 ORDER BY lastOpenedAt DESC")
    fun observeVisibleEntries(): Flow<List<LibraryEntryEntity>>

    @Query("SELECT * FROM library_entries")
    suspend fun getAllEntries(): List<LibraryEntryEntity>

    @Query("DELETE FROM library_entries WHERE bookId = :bookId")
    suspend fun deleteEntry(bookId: String)
}

@Dao
interface AnnotationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHighlight(highlight: HighlightEntity)

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun deleteHighlight(id: String)

    @Query("SELECT * FROM highlights WHERE bookId = :bookId ORDER BY chapterIndex ASC, paragraphIndex ASC")
    fun observeHighlightsForBook(bookId: String): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights")
    fun observeAllHighlights(): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights")
    suspend fun getAllHighlights(): List<HighlightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: String)

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY updatedAt DESC")
    fun observeBookmarksForBook(bookId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks")
    suspend fun getAllBookmarks(): List<BookmarkEntity>
}

@Dao
interface SessionAndInterestDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ReadingSessionEntity)

    @Query("SELECT * FROM reading_sessions ORDER BY endedAt DESC LIMIT 200")
    fun observeRecentSessions(): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions ORDER BY endedAt DESC")
    suspend fun getAllSessions(): List<ReadingSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInterest(entity: InterestScoreEntity)

    @Query("SELECT * FROM interest_scores WHERE key = :key")
    suspend fun getInterest(key: String): InterestScoreEntity?

    @Query("SELECT * FROM interest_scores")
    fun observeAllInterests(): Flow<List<InterestScoreEntity>>
}

@Dao
interface LocalUserDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: LocalUserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: LocalUserEntity)

    @Query("SELECT * FROM local_users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun findByEmail(email: String): LocalUserEntity?

    @Query("SELECT * FROM local_users WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): LocalUserEntity?

    @Query("SELECT * FROM local_users ORDER BY createdAt DESC")
    fun observeAllUsers(): Flow<List<LocalUserEntity>>

    @Query("SELECT * FROM local_users ORDER BY createdAt DESC")
    suspend fun getAllUsers(): List<LocalUserEntity>

    @Query("UPDATE local_users SET name = :newName WHERE id = :id")
    suspend fun updateName(id: String, newName: String)

    @Query("UPDATE local_users SET salt = :salt, passwordHash = :passwordHash WHERE id = :id")
    suspend fun updatePassword(id: String, salt: String, passwordHash: String)
}

@Entity(tableName = "offline_downloads")
data class OfflineDownloadEntity(
    @PrimaryKey val bookId: String,
    val hasText: Boolean = false,
    val hasPdf: Boolean = false,
    val hasAudio: Boolean = false,
    val textPath: String? = null,
    val pdfPath: String? = null,
    val audioDirPath: String? = null,
    val totalBytes: Long = 0L,
    val updatedAt: Long = 0L
)

@Dao
interface OfflineDownloadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: OfflineDownloadEntity)

    @Query("SELECT * FROM offline_downloads WHERE bookId = :bookId LIMIT 1")
    suspend fun getByBookId(bookId: String): OfflineDownloadEntity?

    @Query("SELECT * FROM offline_downloads WHERE bookId = :bookId LIMIT 1")
    fun observeByBookId(bookId: String): Flow<OfflineDownloadEntity?>

    @Query("SELECT * FROM offline_downloads ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<OfflineDownloadEntity>>

    @Query("DELETE FROM offline_downloads WHERE bookId = :bookId")
    suspend fun deleteByBookId(bookId: String)
}

@Database(
    entities = [
        BookEntity::class,
        LibraryEntryEntity::class,
        HighlightEntity::class,
        BookmarkEntity::class,
        ReadingSessionEntity::class,
        InterestScoreEntity::class,
        LocalUserEntity::class,
        OfflineDownloadEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class BookNestDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun libraryDao(): LibraryDao
    abstract fun annotationDao(): AnnotationDao
    abstract fun sessionAndInterestDao(): SessionAndInterestDao
    abstract fun localUserDao(): LocalUserDao
    abstract fun offlineDownloadDao(): OfflineDownloadDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `offline_downloads` (
                        `bookId` TEXT NOT NULL,
                        `hasText` INTEGER NOT NULL DEFAULT 0,
                        `hasPdf` INTEGER NOT NULL DEFAULT 0,
                        `hasAudio` INTEGER NOT NULL DEFAULT 0,
                        `textPath` TEXT,
                        `pdfPath` TEXT,
                        `audioDirPath` TEXT,
                        `totalBytes` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`bookId`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
