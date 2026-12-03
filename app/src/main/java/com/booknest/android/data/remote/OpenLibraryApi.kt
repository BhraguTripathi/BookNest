package com.booknest.android.data.remote

import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookAccess
import com.booknest.android.data.model.BookKind
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.SearchEra
import com.booknest.android.data.model.SearchFilterMode
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface OpenLibraryApi {

    @GET("search.json")
    suspend fun searchBooks(
        @Query("q") query: String,
        @Query("sort") sort: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 24,
        @Query("fields") fields: String = DEFAULT_FIELDS
    ): OpenLibrarySearchResponse

    @GET("works/{workId}.json")
    suspend fun getWorkDetail(
        @Path("workId") workId: String
    ): OpenLibraryWorkResponse

    companion object {
        const val BASE_URL = "https://openlibrary.org/"
        const val DEFAULT_FIELDS =
            "key,title,author_name,first_publish_year,cover_i,ia,ebook_access,number_of_pages_median,subject"

        fun buildSearchQuery(
            query: String = "",
            subject: String = "",
            mode: SearchFilterMode = SearchFilterMode.ALL,
            era: SearchEra = SearchEra.ANY,
            language: BookLanguage = BookLanguage.ENGLISH
        ): String {
            val parts = mutableListOf<String>()
            val q = query.trim()
            if (q.isNotEmpty()) parts += q

            val s = subject.trim()
            if (s.isNotEmpty()) {
                val formatted = if (s.startsWith("subject:", ignoreCase = true)) s else "subject:\"$s\""
                parts += formatted
            }

            when (mode) {
                SearchFilterMode.ALL -> parts += "(ebook_access:public OR ebook_access:borrowable)"
                SearchFilterMode.CLEAN -> parts += "ebook_access:public"
                SearchFilterMode.AUDIOBOOKS -> parts += "ebook_access:public"
                SearchFilterMode.BORROW -> parts += "ebook_access:borrowable"
                SearchFilterMode.TEXTBOOKS -> parts += "ebook_access:public"
            }

            era.queryFragment?.let { parts += it }

            if (language != BookLanguage.ANY) {
                parts += "language:${language.code}"
            }

            return if (parts.isEmpty()) "ebook_access:public" else parts.joinToString(" AND ")
        }

        fun buildSearchQuery(
            query: String = "",
            subject: String = "",
            mode: SearchFilterMode = SearchFilterMode.ALL,
            era: SearchEra = SearchEra.ANY,
            englishOnly: Boolean
        ): String = buildSearchQuery(
            query = query,
            subject = subject,
            mode = mode,
            era = era,
            language = if (englishOnly) BookLanguage.ENGLISH else BookLanguage.ANY
        )

        private val TITLE_STOPWORDS = setOf(
            "the", "and", "for", "with", "from", "that", "this", "into", "your",
            "about", "book", "edition", "volume", "vol"
        )

        private val NON_ENGLISH_ID_HINTS = listOf(
            "leyes", "gesetz", "poder", "guia", "edicion", "espanol", "francais",
            "deutsch", "italiano", "portugues", "russian", "turkish"
        )

        fun extractTitleTokens(title: String): List<String> =
            title.lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { tok ->
                    tok.isNotBlank() &&
                        (tok.length >= 3 || tok.all { it.isDigit() }) &&
                        tok !in TITLE_STOPWORDS
                }
                .distinct()

        fun scoreArchiveScanId(title: String, iaId: String): Int {
            val lower = iaId.lowercase().trim()
            if (lower.isBlank()) return Int.MIN_VALUE
            var score = 0
            val tokens = extractTitleTokens(title)
            val compactTitle = tokens.joinToString("")
            if (compactTitle.length >= 6) {
                val prefix = compactTitle.take(11)
                if (lower.contains(prefix)) score += 50
            }
            val matchedTokens = tokens.count { lower.contains(it) }
            score += matchedTokens * 15
            if (tokens.isNotEmpty() && matchedTokens == 0) score -= 20

            if (lower.startsWith("bwb_") || lower.startsWith("unset") || lower.startsWith("inlibrary")) {
                score -= 30
            } else if (lower.startsWith("isbn_")) {
                score -= 5
            }

            val lowerTitle = title.lowercase()
            if (NON_ENGLISH_ID_HINTS.any { hint -> lower.contains(hint) && !lowerTitle.contains(hint) }) {
                score -= 70
            }
            return score
        }

        fun selectBestArchiveScanId(title: String, iaIds: List<String>): String? {
            val candidates = iaIds
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.endsWith("gut", ignoreCase = true) }
            if (candidates.isEmpty()) return null
            return candidates.maxByOrNull { scoreArchiveScanId(title, it) }
        }
    }
}

@Serializable
data class OpenLibrarySearchResponse(
    @SerialName("numFound") val numFound: Int = 0,
    @SerialName("docs") val docs: List<OpenLibraryDocDto> = emptyList()
)

@Serializable
data class OpenLibraryDocDto(
    @SerialName("key") val key: String = "",
    @SerialName("title") val title: String = "",
    @SerialName("author_name") val authorNames: List<String> = emptyList(),
    @SerialName("first_publish_year") val firstPublishYear: Int? = null,
    @SerialName("cover_i") val coverId: Long? = null,
    @SerialName("ia") val internetArchiveIds: List<String> = emptyList(),
    @SerialName("ebook_access") val ebookAccess: String? = null,
    @SerialName("number_of_pages_median") val pagesMedian: Int? = null,
    @SerialName("subject") val subjects: List<String> = emptyList()
) {
    fun toDomain(): Book? {
        val workId = key.substringAfterLast("/").trim()
        if (workId.isEmpty() || title.isBlank()) return null

        val gutId = internetArchiveIds.firstOrNull { it.endsWith("gut", ignoreCase = true) }
        val scanId = OpenLibraryApi.selectBestArchiveScanId(title, internetArchiveIds)
        val access = if (ebookAccess.equals("borrowable", ignoreCase = true) ||
            ebookAccess.equals("printdisabled", ignoreCase = true)
        ) {
            BookAccess.BORROWABLE
        } else {
            BookAccess.PUBLIC
        }

        return Book(
            id = workId,
            title = title.trim(),
            author = authorNames.firstOrNull()?.trim()?.ifEmpty { "Unknown author" } ?: "Unknown author",
            year = firstPublishYear?.toString(),
            pages = pagesMedian,
            coverId = coverId,
            kind = BookKind.BOOK,
            access = access,
            subjects = subjects.take(8),
            genre = subjects.firstOrNull(),
            gutId = gutId,
            scanId = scanId
        )
    }
}

@Serializable
data class OpenLibraryWorkResponse(
    @SerialName("title") val title: String? = null,
    @SerialName("description") val description: JsonElement? = null,
    @SerialName("subjects") val subjects: List<String> = emptyList()
) {
    fun cleanDescription(): String? {
        val raw = when (val d = description) {
            is JsonPrimitive -> d.contentOrNull
            is JsonObject -> (d["value"] as? JsonPrimitive)?.contentOrNull
            else -> null
        } ?: return null

        return raw
            .replace(Regex("\\[([^\\]]+)\\]\\([^)]+\\)"), "$1")
            .replace(Regex("\\[\\d+\\]"), "")
            .replace(Regex("\\r\\n"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
            .takeIf { it.isNotEmpty() }
    }
}
