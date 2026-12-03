package com.booknest.android.data.repository

import com.booknest.android.data.catalog.CuratedCatalog
import com.booknest.android.data.catalog.OpenStaxCatalog
import com.booknest.android.data.local.BookDao
import com.booknest.android.data.local.BookEntity
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookAccess
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.SearchEra
import com.booknest.android.data.model.SearchFilterMode
import com.booknest.android.data.model.SearchSort
import com.booknest.android.data.remote.OpenLibraryApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class SearchPageResult(
    val books: List<Book>,
    val totalCount: Int
)

@Singleton
class BookCatalogRepository @Inject constructor(
    private val openLibraryApi: OpenLibraryApi,
    private val bookDao: BookDao
) {
    private val descriptionCache = mutableMapOf<String, String>()

    suspend fun ensureCuratedSeeded() = withContext(Dispatchers.IO) {
        val all = (CuratedCatalog.classics + OpenStaxCatalog.textbooks).map { BookEntity.fromDomain(it) }
        bookDao.upsertAll(all)
    }

    suspend fun getBook(bookId: String): Book? = withContext(Dispatchers.IO) {
        bookDao.getById(bookId)?.toDomain()
            ?: CuratedCatalog.findById(bookId)?.also { rememberBook(it) }
    }

    suspend fun rememberBook(book: Book) = withContext(Dispatchers.IO) {
        val existing = bookDao.getById(book.id)?.toDomain()
        val merged = if (existing != null) {
            existing.copy(
                title = book.title.ifBlank { existing.title },
                author = book.author.ifBlank { existing.author },
                year = book.year ?: existing.year,
                pages = book.pages ?: existing.pages,
                coverId = book.coverId ?: existing.coverId,
                coverArtUrl = book.coverArtUrl ?: existing.coverArtUrl,
                toneHex = existing.toneHex ?: book.toneHex,
                blurb = existing.blurb ?: book.blurb,
                subjects = existing.subjects.ifEmpty { book.subjects },
                genre = existing.genre ?: book.genre,
                gutId = existing.gutId ?: book.gutId,
                scanId = existing.scanId ?: book.scanId,
                librivoxId = existing.librivoxId ?: book.librivoxId,
                audioRuntime = existing.audioRuntime ?: book.audioRuntime,
                webUrl = book.webUrl ?: existing.webUrl,
                pdfUrl = book.pdfUrl ?: existing.pdfUrl
            )
        } else {
            book
        }
        bookDao.upsert(BookEntity.fromDomain(merged))
    }

    /**
     * Explicitly updates resolved language-verified edition identifiers in Room,
     * replacing any previously cached stale/foreign edition ID.
     */
    suspend fun updateEditionIds(
        bookId: String,
        scanId: String? = null,
        gutId: String? = null
    ) = withContext(Dispatchers.IO) {
        val existing = bookDao.getById(bookId)?.toDomain() ?: return@withContext
        val updated = existing.copy(
            scanId = scanId ?: existing.scanId,
            gutId = gutId ?: existing.gutId
        )
        if (updated != existing) {
            bookDao.upsert(BookEntity.fromDomain(updated))
        }
    }

    suspend fun fetchWorkDescription(book: Book): String? = withContext(Dispatchers.IO) {
        if (!book.blurb.isNullOrBlank()) return@withContext book.blurb
        descriptionCache[book.id]?.let { return@withContext it }
        if (!book.id.startsWith("OL")) return@withContext null

        runCatching {
            val work = openLibraryApi.getWorkDetail(book.id)
            val desc = work.cleanDescription()
            if (!desc.isNullOrBlank()) {
                descriptionCache[book.id] = desc
                rememberBook(book.copy(blurb = desc, subjects = book.subjects.ifEmpty { work.subjects.take(8) }))
            }
            desc
        }.getOrNull()
    }

    suspend fun search(
        query: String = "",
        subject: String = "",
        author: String = "",
        mode: SearchFilterMode = SearchFilterMode.ALL,
        era: SearchEra = SearchEra.ANY,
        sort: SearchSort = SearchSort.MOST_READ,
        language: BookLanguage = BookLanguage.ENGLISH,
        includeOpenStax: Boolean = true,
        includeLending: Boolean = true,
        page: Int = 1,
        limit: Int = 24
    ): SearchPageResult = withContext(Dispatchers.IO) {
        if (mode == SearchFilterMode.TEXTBOOKS) {
            val matched = if (includeOpenStax) OpenStaxCatalog.search(query, subject) else emptyList()
            return@withContext SearchPageResult(books = matched, totalCount = matched.size)
        }

        if (mode == SearchFilterMode.AUDIOBOOKS && query.isBlank() && subject.isBlank() && author.isBlank()) {
            val audioBooks = CuratedCatalog.classics.filter { !it.librivoxId.isNullOrBlank() }
            return@withContext SearchPageResult(books = audioBooks, totalCount = audioBooks.size)
        }

        val effectiveMode = if (!includeLending && (mode == SearchFilterMode.ALL || mode == SearchFilterMode.BORROW)) {
            SearchFilterMode.CLEAN
        } else {
            mode
        }

        val combinedQuery = buildString {
            if (query.isNotBlank()) append(query.trim())
            if (author.isNotBlank()) {
                if (isNotEmpty()) append(" AND ")
                append("author:\"").append(author.trim()).append("\"")
            }
        }

        val openLibQuery = OpenLibraryApi.buildSearchQuery(
            query = combinedQuery,
            subject = subject,
            mode = effectiveMode,
            era = era,
            language = language
        )

        val response = openLibraryApi.searchBooks(
            query = openLibQuery,
            sort = sort.apiParam,
            page = page,
            limit = limit
        )

        val remoteBooks = response.docs.mapNotNull { it.toDomain() }
            .filter { includeLending || it.access == BookAccess.PUBLIC }
        // Enrich with curated metadata if ID matches
        val enriched = remoteBooks.map { remote ->
            CuratedCatalog.findById(remote.id) ?: remote
        }

        val textbookPrefix = if (page == 1 && includeOpenStax && query.isNotBlank() && mode == SearchFilterMode.ALL) {
            OpenStaxCatalog.search(query).take(4)
        } else {
            emptyList()
        }

        val merged = (textbookPrefix + enriched).distinctBy { it.id }
        merged.forEach { rememberBook(it) }

        SearchPageResult(
            books = merged,
            totalCount = response.numFound + textbookPrefix.size
        )
    }

    suspend fun booksBySubject(
        subject: String,
        limit: Int = 14,
        language: BookLanguage = BookLanguage.ENGLISH
    ): List<Book> = withContext(Dispatchers.IO) {
        runCatching {
            search(
                subject = subject,
                mode = SearchFilterMode.CLEAN,
                sort = SearchSort.MOST_READ,
                language = language,
                limit = limit
            ).books
        }.getOrElse {
            CuratedCatalog.classics.filter { b ->
                b.genre.equals(subject, ignoreCase = true) ||
                    b.subjects.any { it.contains(subject, ignoreCase = true) }
            }.ifEmpty { CuratedCatalog.classics.take(8) }
        }
    }
}
