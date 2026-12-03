package com.booknest.android.data.model

import kotlinx.serialization.Serializable

enum class BookKind { BOOK, TEXTBOOK }

enum class BookAccess { PUBLIC, BORROWABLE }

enum class ReadingStatus { SAVED, READING, FINISHED, BORROWED }

enum class ReaderMode { TEXT, SCAN, PDF, LENDING }

enum class ReaderFontFace(val label: String) {
    SERIF("Literata"),
    SANS("Jakarta Sans")
}

enum class BookLanguage(
    val code: String,
    val label: String,
    val shortBadge: String,
    val olKey: String?,
    val iaQueryClause: String?,
    val metadataTokens: Set<String>
) {
    ENGLISH(
        code = "eng",
        label = "English",
        shortBadge = "EN",
        olKey = "/languages/eng",
        iaQueryClause = "language:(English OR eng)",
        metadataTokens = setOf("eng", "en", "english")
    ),
    SPANISH(
        code = "spa",
        label = "Español",
        shortBadge = "ES",
        olKey = "/languages/spa",
        iaQueryClause = "language:(Spanish OR spa)",
        metadataTokens = setOf("spa", "es", "spanish", "español", "espanol", "castilian")
    ),
    FRENCH(
        code = "fre",
        label = "Français",
        shortBadge = "FR",
        olKey = "/languages/fre",
        iaQueryClause = "language:(French OR fre OR fra)",
        metadataTokens = setOf("fre", "fra", "fr", "french", "français", "francais")
    ),
    GERMAN(
        code = "ger",
        label = "Deutsch",
        shortBadge = "DE",
        olKey = "/languages/ger",
        iaQueryClause = "language:(German OR ger OR deu)",
        metadataTokens = setOf("ger", "deu", "de", "german", "deutsch")
    ),
    HINDI(
        code = "hin",
        label = "हिन्दी",
        shortBadge = "HI",
        olKey = "/languages/hin",
        iaQueryClause = "language:(Hindi OR hin)",
        metadataTokens = setOf("hin", "hi", "hindi", "हिन्दी")
    ),
    ITALIAN(
        code = "ita",
        label = "Italiano",
        shortBadge = "IT",
        olKey = "/languages/ita",
        iaQueryClause = "language:(Italian OR ita)",
        metadataTokens = setOf("ita", "it", "italian", "italiano")
    ),
    PORTUGUESE(
        code = "por",
        label = "Português",
        shortBadge = "PT",
        olKey = "/languages/por",
        iaQueryClause = "language:(Portuguese OR por)",
        metadataTokens = setOf("por", "pt", "portuguese", "português", "portugues")
    ),
    ANY(
        code = "any",
        label = "Any Language",
        shortBadge = "All",
        olKey = null,
        iaQueryClause = null,
        metadataTokens = emptySet()
    )
}

enum class BookSourceType(
    val key: String,
    val title: String,
    val letter: String,
    val accentHex: Long,
    val description: String,
    val tags: List<String>,
    val url: String,
    val alwaysOn: Boolean = false
) {
    OPEN_LIBRARY(
        key = "openlibrary",
        title = "Open Library",
        letter = "O",
        accentHex = 0xFF3C6E9E,
        description = "The catalogue: titles, authors, covers and subjects for ~1.8 million free books.",
        tags = listOf("Catalogue", "Covers"),
        url = "https://openlibrary.org",
        alwaysOn = true
    ),
    GUTENBERG(
        key = "gutenberg",
        title = "Project Gutenberg",
        letter = "G",
        accentHex = 0xFF7A2A2A,
        description = "Proofread text for 70,000+ public-domain books rendered natively in BookNest.",
        tags = listOf("Clean text", "In-app reader"),
        url = "https://www.gutenberg.org"
    ),
    INTERNET_ARCHIVE(
        key = "archive",
        title = "Internet Archive",
        letter = "A",
        accentHex = 0xFF30343C,
        description = "Original printed edition page scans via IIIF with historical typefaces and art.",
        tags = listOf("Original pages", "In-app reader"),
        url = "https://archive.org"
    ),
    OPEN_LIBRARY_LENDING(
        key = "lending",
        title = "Open Library Lending",
        letter = "B",
        accentHex = 0xFF8A5A2B,
        description = "Free lending library of ~2.9 million modern books — borrow and read right inside BookNest.",
        tags = listOf("Borrow free", "In-app reader"),
        url = "https://openlibrary.org/borrow"
    ),
    OPENSTAX(
        key = "openstax",
        title = "OpenStax",
        letter = "X",
        accentHex = 0xFF24508A,
        description = "Peer-reviewed university textbooks from Rice University, rendered natively in BookNest.",
        tags = listOf("Textbooks", "In-app PDF"),
        url = "https://openstax.org"
    ),
    LIBRIVOX(
        key = "librivox",
        title = "LibriVox",
        letter = "L",
        accentHex = 0xFFF26B4E,
        description = "Free public-domain audiobooks read aloud by volunteers worldwide.",
        tags = listOf("Audiobooks", "In-app player"),
        url = "https://librivox.org"
    )
}

@Serializable
data class Book(
    val id: String,
    val title: String,
    val author: String,
    val year: String? = null,
    val pages: Int? = null,
    val coverId: Long? = null,
    val coverArtUrl: String? = null,
    val toneHex: String? = null,
    val blurb: String? = null,
    val kind: BookKind = BookKind.BOOK,
    val access: BookAccess = BookAccess.PUBLIC,
    val subjects: List<String> = emptyList(),
    val genre: String? = null,
    val gutId: String? = null,
    val scanId: String? = null,
    val librivoxId: String? = null,
    val audioRuntime: String? = null,
    val webUrl: String? = null,
    val pdfUrl: String? = null,
    val isCurated: Boolean = false
) {
    fun bestCoverUrl(size: String = "M"): String? = when {
        !coverArtUrl.isNullOrBlank() -> coverArtUrl
        coverId != null && coverId > 0L -> "https://covers.openlibrary.org/b/id/$coverId-$size.jpg"
        else -> null
    }

    fun sourceBadgeLabel(): String = when {
        kind == BookKind.TEXTBOOK -> "In-App PDF"
        access == BookAccess.BORROWABLE -> "Borrow Free"
        !gutId.isNullOrBlank() -> "Gutenberg Free"
        !librivoxId.isNullOrBlank() -> "Audiobook"
        !scanId.isNullOrBlank() -> "Archive Scan"
        else -> "Open Library"
    }
}

data class AuthorSpotlight(
    val id: String,
    val shortName: String,
    val fullName: String,
    val olid: String? = null,
    val accentHex: Long = 0xFF1B1B1B
) {
    val photoUrl: String?
        get() = olid?.let { "https://covers.openlibrary.org/a/olid/$it-M.jpg" }
}

data class GenreShelf(
    val key: String,
    val label: String,
    val querySubject: String,
    val isHighlighted: Boolean = false
)

enum class SearchFilterMode(val key: String, val label: String, val description: String) {
    ALL("all", "All", "Public classics, borrowable modern books, and textbooks — all opening inside BookNest."),
    CLEAN("clean", "Clean Text", "Proofread public-domain books opening natively in BookNest."),
    TEXTBOOKS("textbooks", "Textbooks", "Peer-reviewed OpenStax university textbooks opening natively in BookNest."),
    AUDIOBOOKS("audiobooks", "Audiobooks", "Public-domain classics with free LibriVox audio recordings."),
    BORROW("borrow", "Borrow Free", "Modern books from the Internet Archive free lending library, read inside BookNest.")
}

enum class SearchEra(val key: String, val label: String, val queryFragment: String?) {
    ANY("any", "Any time", null),
    OLD("old", "Before 1800", "first_publish_year:[* TO 1799]"),
    EIGHTEENS("1800s", "1800s", "first_publish_year:[1800 TO 1899]"),
    EARLY_1900S("1900s", "1900–1949", "first_publish_year:[1900 TO 1949]"),
    MODERN("modern", "1950+", "first_publish_year:[1950 TO *]")
}

enum class SearchSort(val key: String, val label: String, val apiParam: String?) {
    RELEVANCE("relevance", "Best match", null),
    MOST_READ("readinglog", "Most read", "readinglog"),
    MOST_PRINTED("editions", "Most printed", "editions"),
    OLDEST("old", "Oldest first", "old"),
    NEWEST("new", "Newest first", "new")
}

@Serializable
data class BookParagraph(
    val index: Int,
    val text: String,
    val isSceneBreak: Boolean = false,
    val isVerse: Boolean = false,
    val isOpeningDropCap: Boolean = false
)

@Serializable
data class BookChapter(
    val index: Int,
    val label: String,
    val subtitle: String? = null,
    val paragraphs: List<BookParagraph>,
    val wordCount: Int,
    val startFraction: Float,
    val shareFraction: Float
)

@Serializable
data class ParsedBookText(
    val gutenbergId: String,
    val chapters: List<BookChapter>,
    val totalWords: Int
)

data class IiifPage(
    val index: Int,
    val serviceId: String?,
    val fullUrl: String?,
    val width: Int,
    val height: Int,
    val label: String
) {
    fun imageUrlForWidth(targetWidthPx: Int): String {
        val buckets = listOf(400, 600, 800, 1000, 1300, 1600)
        val chosen = minOf(width.coerceAtLeast(400), buckets.firstOrNull { it >= targetWidthPx } ?: 1600)
        return if (!serviceId.isNullOrBlank()) {
            "${serviceId.trimEnd('/')}/full/$chosen,/0/default.jpg"
        } else {
            fullUrl.orEmpty()
        }
    }
}

data class IiifManifest(
    val identifier: String,
    val pages: List<IiifPage>
)

@Serializable
data class AudioTrack(
    val index: Int,
    val title: String,
    val url: String,
    val durationSec: Int?
)

@Serializable
data class AudioBookInfo(
    val itemIdentifier: String,
    val runtimeLabel: String?,
    val tracks: List<AudioTrack>
)

data class DictionaryMeaning(
    val partOfSpeech: String,
    val definitions: List<String>
)

data class DictionaryEntry(
    val word: String,
    val phonetic: String,
    val meanings: List<DictionaryMeaning>,
    val source: String
)

data class SourceToggles(
    val gutenberg: Boolean = true,
    val archive: Boolean = true,
    val lending: Boolean = true,
    val openstax: Boolean = true,
    val librivox: Boolean = true
) {
    fun isEnabled(type: BookSourceType): Boolean = when (type) {
        BookSourceType.OPEN_LIBRARY -> true
        BookSourceType.GUTENBERG -> gutenberg
        BookSourceType.INTERNET_ARCHIVE -> archive
        BookSourceType.OPEN_LIBRARY_LENDING -> lending
        BookSourceType.OPENSTAX -> openstax
        BookSourceType.LIBRIVOX -> librivox
    }
}

data class ReaderPreferences(
    val fontSizeSp: Int = 18,
    val tone: com.booknest.android.core.ui.theme.ReaderTone = com.booknest.android.core.ui.theme.ReaderTone.PAPER,
    val fontFace: ReaderFontFace = ReaderFontFace.SERIF,
    val scrollMode: Boolean = false,
    val language: BookLanguage = BookLanguage.ENGLISH,
    val volumeKeyPaging: Boolean = true
)

data class BookEditionOption(
    val itemId: String,
    val title: String,
    val year: String? = null,
    val languageBadge: String = "EN",
    val isBorrowable: Boolean = true,
    val isCurrent: Boolean = false
)

data class OfflineDownloadInfo(
    val bookId: String,
    val hasText: Boolean = false,
    val hasPdf: Boolean = false,
    val hasAudio: Boolean = false,
    val totalBytes: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    val isAvailableOffline: Boolean get() = hasText || hasPdf || hasAudio
}

data class ReadingStats(
    val secondsThisWeek: Long = 0L,
    val currentStreakDays: Int = 0,
    val booksFinished: Int = 0,
    val totalHighlights: Int = 0
)

data class TasteItem(
    val name: String,
    val score: Double
)

data class UserProfile(
    val id: String,
    val name: String,
    val email: String,
    val isGuest: Boolean = false
)

data class LibraryBookItem(
    val book: Book,
    val status: ReadingStatus,
    val onShelf: Boolean,
    val progressPct: Float,
    val mode: ReaderMode,
    val chapterIndex: Int,
    val chapterFrac: Float,
    val scanPage: Int,
    val chapterTitle: String?,
    val lastOpenedAt: Long,
    val totalSeconds: Long,
    val sessionsCount: Int
)

data class ReadingHighlight(
    val id: String,
    val bookId: String,
    val chapterIndex: Int,
    val paragraphIndex: Int,
    val selectedText: String,
    val colorKey: String,
    val note: String,
    val updatedAt: Long
)

data class ReadingBookmark(
    val id: String,
    val bookId: String,
    val mode: ReaderMode,
    val chapterIndex: Int,
    val paragraphIndex: Int,
    val scanPage: Int,
    val label: String,
    val updatedAt: Long
)

data class ReadingHistoryItem(
    val id: String,
    val bookId: String,
    val bookTitle: String,
    val bookAuthor: String,
    val summary: String,
    val timestampMs: Long
)
