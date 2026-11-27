package com.booknest.android.data.remote

import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookAccess
import com.booknest.android.data.model.BookKind
import com.booknest.android.data.model.SearchEra
import com.booknest.android.data.model.SearchFilterMode
import com.booknest.android.data.model.SearchSort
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
            englishOnly: Boolean = true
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

            if (englishOnly) {
                parts += "language:eng"
            }

            return if (parts.isEmpty()) "ebook_access:public" else parts.joinToString(" AND ")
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
        val scanId = internetArchiveIds.firstOrNull { !it.endsWith("gut", ignoreCase = true) }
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
